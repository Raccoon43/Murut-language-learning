package bn.murut

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

private const val SPEED_SECONDS = 60
private val REVIEW_DAYS = listOf(1, 3, 7, 14, 30)

/** How well a word is known. [box] rises each time it is remembered, and the wait until [due] gets longer. */
data class Memory(val box: Int = 0, val due: Long = 0) {
    fun remembered(today: Long): Memory {
        val next = (box + 1).coerceAtMost(REVIEW_DAYS.size)
        return Memory(next, today + REVIEW_DAYS[next - 1])
    }
}

/** Words from finished lessons that are ready to review, least known first. */
fun dueWords(lessonsDone: Int, today: Long, memory: (Word) -> Memory): List<Word> =
    COURSE.take(lessonsDone).flatMap { it.words }.filter { memory(it).due <= today }.sortedBy { memory(it).box }

/** The speed round: match as many words to pictures as possible before the time is up. */
class SpeedRun(private val lessons: List<Lesson>, private val random: Random = Random) {
    private val endsAt by lazy { SystemClock.elapsedRealtime() + SPEED_SECONDS * 1000 }
    var score by mutableIntStateOf(0)
        private set
    var question by mutableStateOf(ask(null))
        private set

    /** A picture tapped by mistake. It is shown next to the right one until [next]. */
    var mistake by mutableStateOf<Word?>(null)
        private set
    var over by mutableStateOf(false)

    fun secondsLeft() = ((endsAt - SystemClock.elapsedRealtime() + 999) / 1000).toInt().coerceAtLeast(0)

    fun answer(word: Word) {
        if (word == question.word) {
            score++
            next()
        } else {
            mistake = word
        }
    }

    fun next() {
        mistake = null
        question = ask(question.word)
    }

    private fun ask(last: Word?): Choose {
        val lesson = lessons.random(random)
        return lesson.choose((lesson.words - setOfNotNull(last)).random(random), true, random)
    }
}

// ---- Practise tab ----

@Composable
internal fun PractiseTab(model: AppModel) {
    val due = remember(model.day) { model.dueWords() }
    val hard = remember(model.day) { due.count(model::isHard) }
    val started = model.lessonsDone > 0
    Box {
        Page(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = TRIM_HEIGHT + 8.dp, bottom = 24.dp)) {
            PracticeCard(
                "Flashcards", due.size,
                when {
                    !started -> "Finish your first lesson to unlock this."
                    due.isEmpty() -> "All done for today. Each word comes back after a longer wait: 1, 3, 7, 14, then 30 days."
                    hard == 0 -> "ready to review."
                    else -> "ready to review. Hard words you missed: $hard."
                },
                Gold,
                enabled = due.isNotEmpty(),
                onStart = model::startCards,
            )
            Spacer(Modifier.height(16.dp))
            PracticeCard(
                "Speed round", SPEED_SECONDS,
                if (started) "seconds to match words to pictures. Your best: ${model.bestSpeed}."
                else "Finish your first lesson to unlock this.",
                Sea,
                enabled = started,
                onStart = model::startSpeed,
            )
        }
        BeadTrim()
    }
}

@Composable
private fun PracticeCard(title: String, number: Int, text: String, color: Color, enabled: Boolean, onStart: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(28.dp), color, Cloth) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp)) {
            Heading(title)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                BeadText("$number", "$number", Modifier.heightIn(max = 76.dp), Cloth)
                Text(text, Modifier.weight(1f), fontSize = 17.sp)
            }
            BigButton("Start", enabled = enabled, onClick = onStart)
        }
    }
}

// ---- Flashcards ----

@Composable
internal fun CardQuestion(card: Card, onAnswer: (Boolean) -> Unit) {
    val word = card.word
    val colors = MaterialTheme.colorScheme
    var shown by rememberSaveable { mutableStateOf(false) }
    // The card turns over: the front until it stands on its edge, then the back.
    val turn by animateFloatAsState(if (shown) 1f else 0f, tween(400), label = "turn")
    val back = turn > 0.5f
    Column(Modifier.fillMaxSize()) {
        Page(Modifier.weight(1f)) {
            Text(
                if (card.toMurut) "Say this in Murut" else "Do you remember this word?",
                Modifier.padding(top = 20.dp).semantics { heading() },
                color = colors.onSurfaceVariant,
                fontSize = 18.sp,
            )
            Surface(
                { shown = true },
                Modifier.fillMaxWidth().weight(1f).padding(top = 16.dp).graphicsLayer {
                    // Narrows and widens again. A 3D turn crashed the Android emulator.
                    scaleX = abs(1 - 2 * turn).coerceAtLeast(0.02f)
                },
                enabled = !shown,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(2.dp, colors.outlineVariant),
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                    Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    Alignment.CenterHorizontally,
                ) {
                    CardText(if (card.toMurut) AnnotatedString(word.english) else murut(word.murut))
                    if (back) {
                        Picture(word, 104.dp)
                        CardText(if (card.toMurut) murut(word.murut) else AnnotatedString(word.english))
                    }
                }
            }
        }
        Page(Modifier.navigationBarsPadding().padding(vertical = 16.dp)) {
            if (shown) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        { onAnswer(false) },
                        Modifier.weight(1f).heightIn(min = 56.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                        border = BorderStroke(2.dp, colors.primary),
                    ) { Text("Forgot", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                    BigButton("Got it", Modifier.weight(1f)) { onAnswer(true) }
                }
            } else {
                BigButton("Show answer") { shown = true }
            }
        }
    }
}

@Composable
private fun CardText(text: AnnotatedString) =
    Text(text, fontSize = 42.sp, lineHeight = 1.2.em, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)

// ---- Speed round ----

@Composable
internal fun SpeedScreen(model: AppModel, run: SpeedRun) {
    BackHandler(onBack = model::leave)
    var secondsLeft by remember { mutableIntStateOf(run.secondsLeft()) }
    LaunchedEffect(run) {
        while (secondsLeft > 0) {
            delay(200)
            secondsLeft = run.secondsLeft()
        }
        model.finishSpeed()
    }
    LaunchedEffect(run.mistake) {
        if (run.mistake != null) {
            delay(900)
            run.next()
        }
    }
    Column(Modifier.fillMaxSize()) {
        ClothTop {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CloseButton("Leave speed round", model::leave)
                BeadText("$secondsLeft", "$secondsLeft seconds left", Modifier.height(56.dp))
                Spacer(Modifier.weight(1f))
                Text("Score ${run.score}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        TallPage(Modifier.weight(1f).navigationBarsPadding()) {
            Spacer(Modifier.weight(1f))
            Row(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp)) { CardText(murut(run.question.word.murut)) }
            Spacer(Modifier.weight(1f))
            run.question.options.chunked(2).forEach { row ->
                Row(Modifier.padding(bottom = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { word ->
                        val mark = when {
                            run.mistake == null -> null
                            word == run.question.word -> true
                            word == run.mistake -> false
                            else -> null
                        }
                        Option(
                            false, mark, run.mistake == null, { run.answer(word) },
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 160.dp),
                        ) { Picture(word, 80.dp) }
                    }
                }
            }
        }
    }
}
