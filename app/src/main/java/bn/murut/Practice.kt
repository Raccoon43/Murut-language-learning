package bn.murut

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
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
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PracticeCard(
            "Flashcards",
            when {
                !started -> "Finish your first lesson to unlock this."
                due.isEmpty() -> "All done for today. Each word comes back after a longer wait: 1, 3, 7, 14, then 30 days."
                hard == 0 -> "Ready to review: ${due.size}."
                else -> "Ready to review: ${due.size}. Hard words you missed: $hard."
            },
            enabled = due.isNotEmpty(),
            onStart = model::startCards,
        )
        PracticeCard(
            "Speed round",
            if (started) "Match words to pictures for $SPEED_SECONDS seconds. Your best: ${model.bestSpeed}."
            else "Finish your first lesson to unlock this.",
            enabled = started,
            onStart = model::startSpeed,
        )
    }
}

@Composable
private fun PracticeCard(title: String, text: String, enabled: Boolean, onStart: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(20.dp)) {
            Text(title, Modifier.semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(text, Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            BigButton("Start", enabled = enabled, onClick = onStart)
        }
    }
}

// ---- Flashcards ----

@Composable
internal fun CardQuestion(card: Card, onAnswer: (Boolean) -> Unit) {
    val word = card.word
    var shown by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (card.toMurut) "Say this in Murut" else "Do you remember this word?",
                Modifier.semantics { heading() },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 18.sp,
            )
            CardText(if (card.toMurut) word.english else word.murut)
            if (shown) {
                Picture(word, 96)
                CardText(if (card.toMurut) word.murut else word.english)
            }
        }
        if (shown) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    { onAnswer(false) },
                    Modifier.weight(1f).padding(top = 12.dp).heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Forgot", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                BigButton("Got it", Modifier.weight(1f)) { onAnswer(true) }
            }
        } else {
            BigButton("Show answer") { shown = true }
        }
    }
}

@Composable
private fun CardText(text: String) =
    Text(text, fontSize = 38.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)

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
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 8.dp, end = 24.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CloseButton("Leave speed round", model::leave)
            Text("$secondsLeft s", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Text("Score ${run.score}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            CardText(run.question.word.murut)
            run.question.options.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { word ->
                        val mark = when {
                            run.mistake == null -> null
                            word == run.question.word -> true
                            word == run.mistake -> false
                            else -> null
                        }
                        Option(false, mark, run.mistake == null, { run.answer(word) }, Modifier.weight(1f).heightIn(min = 148.dp)) {
                            Picture(word)
                        }
                    }
                }
            }
        }
    }
}
