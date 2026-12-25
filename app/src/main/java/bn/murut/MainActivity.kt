package bn.murut

import android.app.Application
import android.content.Context
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import java.time.LocalDate

private const val XP_PER_LESSON = 10
private const val XP_PER_PRACTICE = 5
private const val CARDS_PER_REVIEW = 10
private val TABS = listOf("Learn" to R.drawable.ic_learn, "Practise" to R.drawable.ic_practise, "Words" to R.drawable.ic_words)

class MainActivity : ComponentActivity() {
    private val model by viewModels<AppModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // White icons on the cloth at the top, dark ones on the light page at the bottom.
        enableEdgeToEdge(SystemBarStyle.dark(TRANSPARENT), SystemBarStyle.light(TRANSPARENT, TRANSPARENT))
        setContent { App(model) }
    }

    override fun onResume() {
        super.onResume()
        model.refreshDay()
    }
}

/** Saved progress, and what is being played: [run] or [speed]. Both are null on the home screen. */
class AppModel(app: Application) : AndroidViewModel(app) {
    private val saved = app.getSharedPreferences("progress", Context.MODE_PRIVATE)
    private val lastDay get() = saved.getLong("lastDay", 0)
    private val today get() = LocalDate.now().toEpochDay()

    var lessonsDone by mutableIntStateOf(saved.getInt("lessonsDone", 0))
        private set
    var xp by mutableIntStateOf(saved.getInt("xp", 0))
        private set
    var streak by mutableIntStateOf(currentStreak(saved.getInt("streak", 0), lastDay, today))
        private set
    var bestSpeed by mutableIntStateOf(saved.getInt("bestSpeed", 0))
        private set
    var run by mutableStateOf<LessonRun?>(null)
        private set
    var speed by mutableStateOf<SpeedRun?>(null)
        private set
    var tab by mutableIntStateOf(0)

    /** Today as the screens last saw it. The app may be left open overnight. */
    var day by mutableLongStateOf(today)
        private set

    fun refreshDay() {
        day = today
        streak = currentStreak(streak, lastDay, day)
    }

    fun start(index: Int) {
        run = LessonRun(index, COURSE[index].questions())
    }

    fun leave() {
        run = null
        speed = null
    }

    fun answer(correct: Boolean) {
        val run = run ?: return
        when (val question = run.current) {
            is Card -> save(question.word, if (correct) memory(question.word).remembered(today) else Memory())
            // A word missed in a lesson becomes a hard word, ready to review.
            is Choose -> if (!correct && !question.pictures) save(question.word, Memory())
            else -> Unit
        }
        run.answer(correct)
        if (run.current != null) return
        if (run.index != null) lessonsDone = maxOf(lessonsDone, run.index + 1)
        earn(if (run.index != null) XP_PER_LESSON else XP_PER_PRACTICE)
    }

    private fun earn(amount: Int) {
        xp += amount
        streak = nextStreak(streak, lastDay, today)
        saved.edit()
            .putInt("lessonsDone", lessonsDone)
            .putInt("xp", xp)
            .putInt("streak", streak)
            .putLong("lastDay", today)
            .apply()
    }

    // Flashcards. A word with nothing saved is new, and ready to review once its lesson is finished.

    private fun key(word: Word) = "word:${word.murut}"

    private fun memory(word: Word) =
        saved.getString(key(word), null)?.split(',')?.let { (box, due) -> Memory(box.toInt(), due.toLong()) } ?: Memory()

    private fun save(word: Word, memory: Memory) =
        saved.edit().putString(key(word), "${memory.box},${memory.due}").apply()

    fun dueWords() = dueWords(lessonsDone, today, ::memory)

    fun isHard(word: Word) = saved.contains(key(word)) && memory(word).box == 0

    /** Null until the word's lesson is finished. */
    fun strength(word: Word) = when {
        COURSE.take(lessonsDone).none { word in it.words } -> null
        isHard(word) -> "Hard"
        memory(word).box == 0 -> "New"
        memory(word).box < 3 -> "Learning"
        else -> "Strong"
    }

    fun startCards() {
        val words = dueWords().sortedByDescending(::isHard).take(CARDS_PER_REVIEW)
        if (words.isNotEmpty()) run = LessonRun(null, words.map { Card(it, toMurut = memory(it).box >= 2) })
    }

    // Speed round

    fun startSpeed() {
        speed = SpeedRun(COURSE.take(lessonsDone).filter { it.words.isNotEmpty() })
    }

    fun finishSpeed() {
        val speed = speed ?: return
        if (speed.over) return
        speed.over = true
        if (speed.score == 0) return
        bestSpeed = maxOf(bestSpeed, speed.score)
        saved.edit().putInt("bestSpeed", bestSpeed).apply()
        earn(XP_PER_PRACTICE)
    }
}

@Composable
private fun App(model: AppModel) = Look {
    val homeScroll = rememberScrollState()
    val run = model.run
    val speed = model.speed
    when {
        speed != null && speed.over -> Finished(
            model, "Time is up", if (speed.score > 0) XP_PER_PRACTICE else 0,
            "You matched ${speed.score}. Your best: ${model.bestSpeed}.",
            score = speed.score,
        )
        speed != null -> SpeedScreen(model, speed)
        run == null -> Home(model, homeScroll)
        run.current != null -> LessonScreen(model, run)
        run.index == null -> Finished(
            model, "Review complete", XP_PER_PRACTICE,
            if (run.mistakes == 0) "You remembered every word" else "Forgotten: ${run.mistakes}",
        )
        else -> Finished(
            model, "Lesson complete", XP_PER_LESSON,
            when (run.mistakes) {
                0 -> "No mistakes"
                1 -> "1 mistake"
                else -> "${run.mistakes} mistakes"
            },
            learned = COURSE[run.index],
        )
    }
}

// ---- Home ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Home(model: AppModel, scroll: ScrollState) {
    val colors = MaterialTheme.colorScheme
    BackHandler(enabled = model.tab != 0) { model.tab = 0 }
    Column(Modifier.fillMaxSize().imePadding()) {
        ClothTop {
            FlowRow(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Heading(TABS[model.tab].first, size = 28)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("${model.streak}-day streak", fontWeight = FontWeight.Bold)
                    Text("${model.xp} XP", color = Gold, fontWeight = FontWeight.Bold)
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when (model.tab) {
                0 -> LearnTab(model, scroll)
                1 -> PractiseTab(model)
                else -> WordsTab(model)
            }
        }
        // While typing, the keyboard needs the room more than the tabs do.
        if (!WindowInsets.isImeVisible) NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
            TABS.forEachIndexed { i, (name, icon) ->
                NavigationBarItem(
                    model.tab == i, { model.tab = i },
                    icon = { Icon(painterResource(icon), null) },
                    label = { Text(name, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Cloth, selectedTextColor = Cloth, indicatorColor = Gold,
                        unselectedIconColor = colors.onSurfaceVariant, unselectedTextColor = colors.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

@Composable
private fun LearnTab(model: AppModel, scroll: ScrollState) {
    val colors = MaterialTheme.colorScheme
    val done = model.lessonsDone
    val next = COURSE.getOrNull(done)
    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        Page(Modifier.background(Cloth)) { MurutBeads(done) }
        BeadTrim()
        Page(Modifier.padding(top = 8.dp, bottom = 32.dp)) {
            if (next != null) {
                val preview = next.words.joinToString { it.murut }.ifEmpty { next.sentences.take(2).joinToString(" ") { it.murut } }
                NextCard("Next lesson", next.title, murut(preview), next.picture, "Start") { model.start(done) }
            } else {
                val text = AnnotatedString("Flashcards bring each word back after a longer wait.")
                NextCard("Every lesson finished", "Keep your words", text, "🎉", "Practise") { model.tab = 1 }
            }
            Text(
                "Test version. There is no sound yet, and a Temburong speaker still has to check the words.",
                Modifier.padding(top = 16.dp),
                color = colors.onSurfaceVariant,
                fontSize = 15.sp,
            )
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Heading("Lessons")
                Text("$done of ${COURSE.size} done", color = colors.onSurfaceVariant)
            }
            COURSE.indices.forEach { LessonRow(model, it) }
            Text(
                "Word sources: Borneo Dictionary (borneodictionary.com), the Lun Bawang Bible, " +
                    "longsemadoh.wordpress.com, and the ABVD Lundayeh word list by Ricky Yakub Ganang and others " +
                    "(abvd.clld.org, CC BY 4.0, spelling changed).",
                Modifier.padding(top = 32.dp),
                color = colors.onSurfaceVariant,
                fontSize = 14.sp,
            )
        }
    }
}

/** The one thing to do next, always at the top. */
@Composable
private fun NextCard(label: String, title: String, text: AnnotatedString, picture: String, button: String, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(28.dp), Gold, Cloth) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, fontWeight = FontWeight.SemiBold)
                    Heading(title, size = 30)
                    Text(text, Modifier.padding(top = 4.dp), fontSize = 17.sp)
                }
                // With very large text the words need the whole width.
                if (LocalDensity.current.fontScale < 1.5f) Box(
                    Modifier.size(100.dp).clip(CircleShape).background(Color.White).clearAndSetSemantics {}, Alignment.Center,
                ) {
                    Emoji(picture, 52.dp)
                }
            }
            BigButton(button, onClick = onClick)
        }
    }
}

/** One lesson as a big bead on the thread. The small beads show how well its words are known. */
@Composable
private fun LessonRow(model: AppModel, index: Int) {
    val colors = MaterialTheme.colorScheme
    val lesson = COURSE[index]
    val done = index < model.lessonsDone
    val next = index == model.lessonsDone
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = done || next, role = Role.Button) { model.start(index) }
            .drawBehind {
                val x = 34.dp.toPx()
                fun thread(from: Float, to: Float, strung: Boolean) =
                    drawLine(if (strung) Cloth else colors.outlineVariant, Offset(x, from), Offset(x, to), 3.dp.toPx())
                if (index > 0) thread(0f, center.y, done || next)
                if (index < COURSE.lastIndex) thread(center.y, size.height, done)
            }
            .heightIn(min = 88.dp)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fill = if (done) Gold else if (next) colors.surface else colors.surfaceVariant
        Box(
            Modifier.size(60.dp).clip(CircleShape).background(fill).border(4.dp, if (next) Cloth else fill, CircleShape).clearAndSetSemantics {},
            Alignment.Center,
        ) { Emoji(lesson.picture, 28.dp, Modifier.alpha(if (done || next) 1f else 0.45f)) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(
                lesson.title, color = if (done || next) colors.onSurface else colors.onSurfaceVariant,
                fontSize = 19.sp, lineHeight = 1.2.em, fontWeight = FontWeight.Bold,
            )
            if (done && lesson.words.isNotEmpty()) {
                val strengths = lesson.words.map(model::strength)
                val summary = strengths.groupingBy { it }.eachCount().entries.joinToString { (name, count) -> "$count $name" }
                StrengthBeads(strengths, Modifier.semantics { contentDescription = summary })
            } else {
                Text(
                    if (lesson.words.isNotEmpty()) "${lesson.words.size} words" else "${lesson.sentences.size} sentences",
                    color = colors.onSurfaceVariant,
                )
            }
        }
        when {
            done -> Icon(painterResource(R.drawable.ic_check), "Done", tint = colors.tertiary)
            next -> Text(
                "Next",
                Modifier.clip(CircleShape).background(Gold).padding(horizontal = 14.dp, vertical = 4.dp),
                color = Cloth, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            )
            else -> Icon(painterResource(R.drawable.ic_lock), "Locked", tint = colors.outline)
        }
    }
}

// ---- Lesson ----

@Composable
private fun LessonScreen(model: AppModel, run: LessonRun) {
    BackHandler(onBack = model::leave)
    Column(Modifier.fillMaxSize()) {
        ClothTop {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CloseButton("Leave lesson", model::leave)
                BeadStrand(run.total, run.progress, Modifier.weight(1f))
            }
        }
        key(run.step) {
            when (val question = run.current) {
                is Choose -> ChooseQuestion(question, model::answer)
                is Match -> MatchQuestion(question, model::answer)
                is Build -> BuildQuestion(question, model::answer)
                is Gap -> GapQuestion(question, model::answer)
                is Card -> CardQuestion(question, model::answer)
                null -> Unit
            }
        }
    }
}

/**
 * The parts every question shares: what is asked, the answers within reach of a thumb, feedback, and the
 * Check / Continue button. It scrolls when the screen is short. [note] explains the [prompt].
 */
@Composable
private fun QuestionPage(
    title: String,
    prompt: AnnotatedString?,
    ready: Boolean,
    right: Boolean,
    rightAnswer: AnnotatedString,
    onAnswer: (Boolean) -> Unit,
    checksItself: Boolean = false,
    note: AnnotatedString? = null,
    body: @Composable ColumnScope.(checked: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var pressedCheck by rememberSaveable { mutableStateOf(false) }
    val checked = pressedCheck || (checksItself && ready)
    Column(Modifier.fillMaxSize()) {
        TallPage(Modifier.weight(1f)) {
            Spacer(Modifier.height(16.dp))
            Spacer(Modifier.weight(1f))
            if (prompt == null) {
                Heading(title, size = 34)
            } else {
                Text(title, Modifier.semantics { heading() }, color = colors.onSurfaceVariant, fontSize = 18.sp)
                Text(prompt, fontSize = 40.sp, lineHeight = 1.2.em, fontWeight = FontWeight.ExtraBold)
            }
            if (note != null) Text(note, Modifier.padding(top = 6.dp), color = colors.onSurfaceVariant, fontSize = 18.sp)
            Spacer(Modifier.weight(1f))
            Column(Modifier.padding(top = 20.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp)) { body(checked) }
        }
        val (panel, ink) = when {
            !checked -> colors.background to colors.onBackground
            right -> colors.tertiaryContainer to colors.onTertiaryContainer
            else -> colors.errorContainer to colors.onErrorContainer
        }
        Page(Modifier.background(panel, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).navigationBarsPadding().padding(vertical = 16.dp)) {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                AnimatedVisibility(checked) {
                    Column(Modifier.padding(bottom = 14.dp)) {
                        Text(
                            if (right) "Correct" else "Not quite. The answer is:",
                            color = ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                        )
                        if (!right) Text(rightAnswer, color = ink, fontSize = 20.sp)
                    }
                }
            }
            BigButton(if (checked) "Continue" else "Check", enabled = ready) {
                if (checked) onAnswer(right) else pressedCheck = true
            }
        }
    }
}

@Composable
private fun ChooseQuestion(question: Choose, onAnswer: (Boolean) -> Unit) {
    val word = question.word
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    QuestionPage(
        title = if (question.pictures) "Find the Murut word for" else "What does this mean?",
        prompt = if (question.pictures) AnnotatedString(word.english) else murut(word.murut),
        ready = picked >= 0,
        right = question.options.getOrNull(picked) == word,
        rightAnswer = if (question.pictures) murut(word.murut) else AnnotatedString(word.english),
        onAnswer = onAnswer,
    ) { checked ->
        question.options.withIndex().chunked(if (question.pictures) 2 else 1).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (i, option) ->
                    val mark = if (!checked) null else if (option == word) true else if (i == picked) false else null
                    val size = Modifier.weight(1f).fillMaxHeight().heightIn(min = if (question.pictures) 156.dp else 0.dp)
                    Option(i == picked, mark, !checked, { picked = i }, size) {
                        if (question.pictures) Picture(option)
                        OptionText(if (question.pictures) murut(option.murut) else AnnotatedString(option.english))
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchQuestion(question: Match, onAnswer: (Boolean) -> Unit) {
    // Both sides are remembered by their Murut word, so a pair is right when the two are equal.
    var matched by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var left by rememberSaveable { mutableStateOf<String?>(null) }
    var right by rememberSaveable { mutableStateOf<String?>(null) }
    var missed by rememberSaveable { mutableStateOf(false) }

    fun compare() {
        val murut = left ?: return
        if (right == null) return
        if (murut == right) matched = matched + murut else missed = true
        left = null
        right = null
    }

    QuestionPage(
        title = "Match the pairs",
        prompt = null,
        ready = matched.size == question.left.size,
        right = true,
        rightAnswer = AnnotatedString(""),
        onAnswer = onAnswer,
        checksItself = true,
    ) {
        question.left.zip(question.right).forEach { (l, r) ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val side = Modifier.weight(1f).fillMaxHeight()
                val leftDone = l.murut in matched
                Option(left == l.murut, if (leftDone) true else null, !leftDone, { missed = false; left = l.murut; compare() }, side) {
                    OptionText(murut(l.murut))
                }
                val rightDone = r.murut in matched
                Option(right == r.murut, if (rightDone) true else null, !rightDone, { missed = false; right = r.murut; compare() }, side) {
                    OptionText(AnnotatedString(r.english))
                }
            }
        }
        Text(
            if (missed) "Not a pair. Try again." else "",
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun BuildQuestion(question: Build, onAnswer: (Boolean) -> Unit) {
    val sentence = question.sentence
    val colors = MaterialTheme.colorScheme
    var picked by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    QuestionPage(
        title = "Write this in English",
        prompt = murut(sentence.murut),
        ready = picked.isNotEmpty(),
        right = picked.map { question.tiles[it] } == sentence.answer,
        rightAnswer = AnnotatedString(sentence.english),
        onAnswer = onAnswer,
        note = buildAnnotatedString {
            // Each line is "murut = english".
            sentence.hints.lines().forEachIndexed { i, line ->
                if (i > 0) append("\n")
                append(murut(line.substringBefore(" = ")))
                append(" = " + line.substringAfter(" = "))
            }
        },
    ) { checked ->
        Tiles(
            Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surfaceVariant)
                .padding(10.dp)
                .heightIn(min = 56.dp),
        ) {
            if (picked.isEmpty()) Text("Tap the words in order", Modifier.padding(8.dp), color = colors.onSurfaceVariant)
            picked.forEach { i ->
                Option(false, null, !checked, { picked = picked - i }) { OptionText(AnnotatedString(question.tiles[i])) }
            }
        }
        Tiles {
            question.tiles.forEachIndexed { i, tile ->
                val used = i in picked
                Option(false, null, !checked && !used, { picked = picked + i }, Modifier.alpha(if (used) 0.25f else 1f)) {
                    OptionText(AnnotatedString(tile))
                }
            }
        }
    }
}

@Composable
private fun GapQuestion(question: Gap, onAnswer: (Boolean) -> Unit) {
    val sentence = question.sentence
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    val (before, after) = sentence.withGap.split("____")
    val filling = question.options.getOrNull(picked)?.let { if (before.isEmpty()) it.replaceFirstChar(Char::uppercase) else it }
    QuestionPage(
        title = "Fill the gap",
        prompt = buildAnnotatedString {
            append(murut(before))
            if (filling == null) append(murut("____"))
            else withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(murut(filling)) }
            append(murut(after))
        },
        ready = picked >= 0,
        right = question.options.getOrNull(picked) == sentence.gap,
        rightAnswer = murut(sentence.murut),
        onAnswer = onAnswer,
        note = AnnotatedString(sentence.english),
    ) { checked ->
        question.options.forEachIndexed { i, option ->
            val mark = if (!checked) null else if (option == sentence.gap) true else if (i == picked) false else null
            Option(i == picked, mark, !checked, { picked = i }, Modifier.fillMaxWidth()) { OptionText(murut(option)) }
        }
    }
}

@Composable
private fun Tiles(modifier: Modifier = Modifier, tiles: @Composable () -> Unit) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { tiles() }
}

// ---- Finished ----

/** The end of a lesson or of practice. The beads are strung again, now with the new ones, or show the [score]. */
@Composable
private fun Finished(model: AppModel, title: String, xp: Int, detail: String, score: Int? = null, learned: Lesson? = null) {
    BackHandler(onBack = model::leave)
    val strung = remember { Animatable(0f) }
    LaunchedEffect(Unit) { strung.animateTo(model.lessonsDone.toFloat() / COURSE.size, tween(1200)) }
    Column(Modifier.fillMaxSize()) {
        ClothTop {
            Spacer(Modifier.height(20.dp))
            if (score == null) MurutBeads(model.lessonsDone, strung.value)
            else BeadText("$score", "$score", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp).heightIn(max = 96.dp))
        }
        Box(Modifier.weight(1f)) {
            Page(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = TRIM_HEIGHT + 8.dp, bottom = 16.dp)) {
                Heading(title, size = 34)
                Text("+$xp XP  ·  ${model.streak}-day streak", Modifier.padding(top = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 18.sp)
                if (learned != null) {
                    Spacer(Modifier.height(20.dp))
                    WordCard(learned)
                }
            }
            BeadTrim()
        }
        Page(Modifier.navigationBarsPadding().padding(vertical = 16.dp)) { BigButton("Continue", onClick = model::leave) }
    }
}
