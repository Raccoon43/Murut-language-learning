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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.lifecycle.AndroidViewModel
import java.time.LocalDate

private const val XP_PER_LESSON = 10
private const val XP_PER_PRACTICE = 5
private const val CARDS_PER_REVIEW = 10
private val TABS = listOf("Learn", "Practise", "Words")

class MainActivity : ComponentActivity() {
    private val model by viewModels<AppModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkIcons = SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        enableEdgeToEdge(darkIcons, darkIcons)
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

    /** The [lessonsDone] that the path last scrolled to, so practising an old lesson does not move it. */
    var homeShownAt = -1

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

// shortcut: light colours only, add a dark scheme when the look is agreed.
private val AppColors = lightColorScheme(
    primary = Color(0xFF0F5C5C), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFEAE6), onPrimaryContainer = Color(0xFF0A3B3B),
    secondary = Color(0xFFF2B233), onSecondary = Color(0xFF2E2200),
    tertiary = Color(0xFF1B7F3B), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9F3E0), onTertiaryContainer = Color(0xFF0E4A21),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFBE3DF), onErrorContainer = Color(0xFF7A1A12),
    background = Color(0xFFF3F7F5), onBackground = Color(0xFF16302F),
    surface = Color.White, onSurface = Color(0xFF16302F),
    surfaceVariant = Color(0xFFDDE6E3), onSurfaceVariant = Color(0xFF465B58),
    outline = Color(0xFF7D918C),
)

@Composable
private fun App(model: AppModel) {
    MaterialTheme(AppColors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val homeScroll = rememberScrollState()
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 560.dp)) {
                    val run = model.run
                    val speed = model.speed
                    when {
                        speed != null && speed.over -> Finished(
                            model, "Time is up", if (speed.score > 0) XP_PER_PRACTICE else 0,
                            "You matched ${speed.score}. Your best: ${model.bestSpeed}.",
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
                        )
                    }
                }
            }
        }
    }
}

// ---- Home ----

@Composable
private fun Home(model: AppModel, scroll: ScrollState) {
    BackHandler(enabled = model.tab != 0) { model.tab = 0 }
    Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Heading("Learn Murut", Modifier.padding(top = 12.dp))
        Text("${model.streak}-day streak  ·  ${model.xp} XP", Modifier.padding(top = 4.dp), fontWeight = FontWeight.Bold)
        PrimaryTabRow(model.tab, containerColor = MaterialTheme.colorScheme.background) {
            TABS.forEachIndexed { i, name ->
                Tab(model.tab == i, { model.tab = i }, text = { Text(name, fontSize = 16.sp, fontWeight = FontWeight.Bold) })
            }
        }
        when (model.tab) {
            0 -> LearnTab(model, scroll)
            1 -> PractiseTab(model)
            else -> WordsTab(model)
        }
    }
}

@Composable
private fun LearnTab(model: AppModel, scroll: ScrollState) {
    val colors = MaterialTheme.colorScheme
    // Show the next lesson after opening the app or finishing one, with some of the path around it.
    val nextLesson = remember { BringIntoViewRequester() }
    val nextLessonArea = with(LocalDensity.current) { Rect(0f, -160.dp.toPx(), 1f, 330.dp.toPx()) }
    LaunchedEffect(Unit) {
        if (model.homeShownAt != model.lessonsDone) {
            model.homeShownAt = model.lessonsDone
            nextLesson.bringIntoView(nextLessonArea)
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Test version. There is no sound yet, and a Temburong speaker still has to check the words.",
            Modifier
                .padding(bottom = 24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primaryContainer)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            color = colors.onPrimaryContainer,
        )
        COURSE.forEachIndexed { i, lesson ->
            if (i > 0) Beads(Modifier.offset(x = (pathOffset(i - 1) + pathOffset(i)) / 2))
            val isNext = i == model.lessonsDone.coerceAtMost(COURSE.lastIndex)
            val place = Modifier.offset(x = pathOffset(i))
            LessonNode(lesson, i, model.lessonsDone, if (isNext) place.bringIntoViewRequester(nextLesson) else place) {
                model.start(i)
            }
        }
        Text(
            "Word sources: Borneo Dictionary (borneodictionary.com), the Lun Bawang Bible, " +
                "longsemadoh.wordpress.com, and the ABVD Lundayeh word list by Ricky Yakub Ganang and others " +
                "(abvd.clld.org, CC BY 4.0, spelling changed).",
            Modifier.padding(top = 40.dp),
            color = colors.onSurfaceVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private fun pathOffset(index: Int): Dp = when (index % 4) {
    1 -> 48.dp
    3 -> (-48).dp
    else -> 0.dp
}

@Composable
private fun LessonNode(lesson: Lesson, index: Int, lessonsDone: Int, modifier: Modifier, onStart: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val open = index <= lessonsDone
    val (fill, status) = when {
        index < lessonsDone -> colors.secondary to "Done. Tap to practise"
        open -> colors.primary to "Tap to start"
        else -> colors.surfaceVariant to "Locked"
    }
    Column(
        modifier
            .width(184.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = open, role = Role.Button, onClick = onStart)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Diamond(72.dp, fill) { Text(lesson.picture, Modifier.alpha(if (open) 1f else 0.45f), fontSize = 32.sp) }
        Text(lesson.title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, textAlign = TextAlign.Center)
        Text(status, color = colors.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/** A bead-shaped square standing on its corner. */
@Composable
private fun Diamond(side: Dp, fill: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    Box(modifier.size(side * 1.42f).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Box(Modifier.size(side).rotate(45f).clip(RoundedCornerShape(side / 5)).background(fill))
        content()
    }
}

@Composable
private fun Beads(modifier: Modifier) {
    Column(modifier.padding(vertical = 4.dp)) {
        repeat(3) { Diamond(8.dp, MaterialTheme.colorScheme.outline) }
    }
}

// ---- Lesson ----

@Composable
private fun LessonScreen(model: AppModel, run: LessonRun) {
    BackHandler(onBack = model::leave)
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(run.progress, label = "progress")
    val topAndSides = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize().windowInsetsPadding(topAndSides)) {
        Row(Modifier.padding(start = 8.dp, end = 24.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CloseButton("Leave lesson", model::leave)
            LinearProgressIndicator(
                progress = { progress },
                Modifier.weight(1f).height(12.dp),
                color = colors.secondary,
                trackColor = colors.surfaceVariant,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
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

/** The parts every question shares: title, scrolling body, feedback, and the Check / Continue button. */
@Composable
private fun QuestionPage(
    title: String,
    prompt: String?,
    ready: Boolean,
    right: Boolean,
    rightAnswer: String,
    onAnswer: (Boolean) -> Unit,
    checksItself: Boolean = false,
    body: @Composable ColumnScope.(checked: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var pressedCheck by rememberSaveable { mutableStateOf(false) }
    val checked = pressedCheck || (checksItself && ready)
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, Modifier.semantics { heading() }, color = colors.onSurfaceVariant, fontSize = 18.sp)
            if (prompt != null) Text(prompt, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold)
            body(checked)
        }
        val (panel, ink) = when {
            !checked -> colors.background to colors.onBackground
            right -> colors.tertiaryContainer to colors.onTertiaryContainer
            else -> colors.errorContainer to colors.onErrorContainer
        }
        Column(Modifier.fillMaxWidth().background(panel).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                if (checked) {
                    Text(
                        if (right) "Correct" else "Not quite. The answer is:",
                        color = ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                    )
                    if (!right) Text(rightAnswer, color = ink, fontSize = 20.sp)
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
        prompt = if (question.pictures) word.english else word.murut,
        ready = picked >= 0,
        right = question.options.getOrNull(picked) == word,
        rightAnswer = if (question.pictures) word.murut else word.english,
        onAnswer = onAnswer,
    ) { checked ->
        question.options.withIndex().chunked(if (question.pictures) 2 else 1).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (i, option) ->
                    val mark = if (!checked) null else if (option == word) true else if (i == picked) false else null
                    val size = Modifier.weight(1f).fillMaxHeight().heightIn(min = if (question.pictures) 148.dp else 0.dp)
                    Option(i == picked, mark, !checked, { picked = i }, size) {
                        if (question.pictures) Picture(option)
                        OptionText(if (question.pictures) option.murut else option.english)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Picture(word: Word, size: Int = 60) {
    if (word.picture.startsWith("#")) {
        Box(
            Modifier
                .padding((size / 5).dp)
                .size((size * 4 / 5).dp)
                .rotate(45f)
                .clip(RoundedCornerShape((size / 6).dp))
                .background(Color(word.picture.toColorInt()))
                .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape((size / 6).dp))
                .semantics { contentDescription = word.english },
        )
    } else {
        Text(word.picture, fontSize = size.sp, lineHeight = (size * 1.27f).sp)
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
        rightAnswer = "",
        onAnswer = onAnswer,
        checksItself = true,
    ) {
        question.left.zip(question.right).forEach { (l, r) ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val side = Modifier.weight(1f).fillMaxHeight()
                val leftDone = l.murut in matched
                Option(left == l.murut, if (leftDone) true else null, !leftDone, { missed = false; left = l.murut; compare() }, side) {
                    OptionText(l.murut)
                }
                val rightDone = r.murut in matched
                Option(right == r.murut, if (rightDone) true else null, !rightDone, { missed = false; right = r.murut; compare() }, side) {
                    OptionText(r.english)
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
    var picked by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    QuestionPage(
        title = "Write this in English",
        prompt = sentence.murut,
        ready = picked.isNotEmpty(),
        right = picked.map { question.tiles[it] } == sentence.answer,
        rightAnswer = sentence.english,
        onAnswer = onAnswer,
    ) { checked ->
        Text(sentence.hints, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp, lineHeight = 24.sp)
        Tiles(Modifier.heightIn(min = 116.dp)) {
            picked.forEach { i ->
                Option(false, null, !checked, { picked = picked - i }) { OptionText(question.tiles[i]) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Tiles {
            question.tiles.forEachIndexed { i, tile ->
                val used = i in picked
                Option(false, null, !checked && !used, { picked = picked + i }, Modifier.alpha(if (used) 0.25f else 1f)) {
                    OptionText(tile)
                }
            }
        }
    }
}

@Composable
private fun GapQuestion(question: Gap, onAnswer: (Boolean) -> Unit) {
    val sentence = question.sentence
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    QuestionPage(
        title = "Fill the gap",
        prompt = sentence.withGap,
        ready = picked >= 0,
        right = question.options.getOrNull(picked) == sentence.gap,
        rightAnswer = sentence.murut,
        onAnswer = onAnswer,
    ) { checked ->
        Text(sentence.english, fontSize = 20.sp)
        question.options.forEachIndexed { i, option ->
            val mark = if (!checked) null else if (option == sentence.gap) true else if (i == picked) false else null
            Option(i == picked, mark, !checked, { picked = i }, Modifier.fillMaxWidth()) { OptionText(option) }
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

/** A tappable card. [mark] turns it green (true) or red (false) once the answer is known. */
@Composable
internal fun Option(
    selected: Boolean,
    mark: Boolean?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val (fill, edge) = when {
        mark == true -> colors.tertiaryContainer to colors.tertiary
        mark == false -> colors.errorContainer to colors.error
        selected -> colors.primaryContainer to colors.primary
        else -> colors.surface to colors.outline
    }
    Surface(selected, onClick, modifier, enabled, RoundedCornerShape(16.dp), fill, border = BorderStroke(2.dp, edge)) {
        Column(
            Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
private fun OptionText(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)

// ---- Finished ----

@Composable
private fun Finished(model: AppModel, title: String, xp: Int, detail: String) {
    BackHandler(onBack = model::leave)
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Diamond(120.dp, MaterialTheme.colorScheme.secondary) { Text("🎉", fontSize = 56.sp) }
        Heading(title)
        Text("+$xp XP  ·  ${model.streak}-day streak", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(detail, fontSize = 18.sp)
        BigButton("Continue", onClick = model::leave)
    }
}

// ---- Shared ----

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.semantics { heading() }, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
)

@Composable
internal fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick,
        modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 56.dp),
        enabled,
        RoundedCornerShape(16.dp),
    ) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
internal fun CloseButton(label: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = label }) {
        Text("✕", Modifier.clearAndSetSemantics {}, fontSize = 22.sp)
    }
}
