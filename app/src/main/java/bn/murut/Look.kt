package bn.murut

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import kotlin.math.abs
import kotlin.math.roundToInt

// The look: black cloth across the top of every screen, coloured beads for progress, and a typeface for each language.

internal val Cloth = Color(0xFF17141C)
internal val Gold = Color(0xFFFFBE2E)
internal val Sea = Color(0xFF8FDDD4)
private val SeaBead = Color(0xFF17A398)
private val RedBead = Color(0xFFE8452F)
private val Unstrung = Color(0xFF696376)
internal val TRIM_HEIGHT = 52.dp

// shortcut: light colours only, add a dark scheme when the look is agreed.
private val AppColors = lightColorScheme(
    primary = Cloth, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFF0C7), onPrimaryContainer = Cloth,
    tertiary = Color(0xFF0B7355), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3F2E6), onTertiaryContainer = Color(0xFF084D39),
    error = Color(0xFFB92A1B), onError = Color.White,
    errorContainer = Color(0xFFFFE2DC), onErrorContainer = Color(0xFF7A1A10),
    background = Color(0xFFF5F4F8), onBackground = Cloth,
    surface = Color.White, onSurface = Cloth,
    surfaceVariant = Color(0xFFE4E1EA), onSurfaceVariant = Color(0xFF5D5868),
    outline = Color(0xFF8A8594), outlineVariant = Color(0xFFCFCAD9),
)

private val YoungSerif = FontFamily(Font(R.font.young_serif))

@OptIn(ExperimentalTextApi::class)
private val Hanken = FontFamily(
    listOf(400, 600, 700, 800).map {
        Font(R.font.hanken_grotesk, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)

private fun TextStyle.inHanken() = copy(fontFamily = Hanken, letterSpacing = 0.sp, lineHeight = 1.35.em)

// Every style that a text, button, tab or field in the app takes its font from.
private val AppType = Typography().run {
    copy(
        bodyLarge = bodyLarge.inHanken(), bodySmall = bodySmall.inHanken(),
        labelLarge = labelLarge.inHanken(), labelMedium = labelMedium.inHanken(),
    )
}

/** Marks Murut text. It has its own typeface everywhere, so the two languages are easy to tell apart. */
internal fun murut(text: String) = AnnotatedString(text, SpanStyle(fontFamily = YoungSerif, fontWeight = FontWeight.Normal))

@Composable
internal fun Look(content: @Composable () -> Unit) = MaterialTheme(AppColors, typography = AppType) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
}

// ---- Pages ----

/** A column that stays readable on wide screens and clear of a camera cut-out. [modifier] still covers the full width. */
@Composable
internal fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        .wrapContentWidth()
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    content = content,
)

/** A page that scrolls when it has to and otherwise fills the height, so that weights work in it. */
@Composable
internal fun TallPage(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) = BoxWithConstraints(modifier) {
    val height = maxHeight
    Page(Modifier.verticalScroll(rememberScrollState()).heightIn(min = height), content)
}

/** The cloth at the top of every screen. It is also what the white status bar icons are drawn on. */
@Composable
internal fun ClothTop(content: @Composable ColumnScope.() -> Unit) = CompositionLocalProvider(LocalContentColor provides Color.White) {
    Page(Modifier.background(Cloth).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)), content)
}

@Composable
internal fun Heading(text: String, modifier: Modifier = Modifier, size: Int = 24) = Text(
    text, modifier.semantics { heading() }, fontSize = size.sp, lineHeight = 1.15.em, fontWeight = FontWeight.ExtraBold,
)

// ---- Beads ----

/** Letters and digits as rows of beads, 5 wide and 7 tall. Only what the app shows in beads. */
private val LETTERS = mapOf(
    'M' to "X...X XX.XX X.X.X X.X.X X...X X...X X...X",
    'U' to "X...X X...X X...X X...X X...X X...X .XXX.",
    'R' to "XXXX. X...X X...X XXXX. X.X.. X..X. X...X",
    'T' to "XXXXX ..X.. ..X.. ..X.. ..X.. ..X.. ..X..",
    '0' to ".XXX. X...X X...X X...X X...X X...X .XXX.",
    '1' to "..X.. .XX.. ..X.. ..X.. ..X.. ..X.. .XXX.",
    '2' to ".XXX. X...X ....X ...X. ..X.. .X... XXXXX",
    '3' to "XXXXX ...X. ..X.. ...X. ....X X...X .XXX.",
    '4' to "...X. ..XX. .X.X. X..X. XXXXX ...X. ...X.",
    '5' to "XXXXX X.... XXXX. ....X ....X X...X .XXX.",
    '6' to "..XX. .X... X.... XXXX. X...X X...X .XXX.",
    '7' to "XXXXX ....X ...X. ..X.. .X... .X... .X...",
    '8' to ".XXX. X...X X...X .XXX. X...X X...X .XXX.",
    '9' to ".XXX. X...X X...X .XXXX ....X ...X. .XX..",
)

/** The column and row of every bead in [text], in the order they are strung: left to right. */
internal fun beadPlaces(text: String): List<Pair<Int, Int>> = text.flatMapIndexed { i, letter ->
    val rows = LETTERS.getValue(letter).split(' ')
    (0..4).flatMap { x -> rows.indices.filter { rows[it][x] == 'X' }.map { y -> i * 6 + x to y } }
}

private fun DrawScope.bead(x: Float, y: Float, size: Float, color: Color) {
    drawRoundRect(color, Offset(x - size / 2, y - size / 2), Size(size, size), CornerRadius(size * 0.42f))
    drawCircle(Color.White.copy(alpha = if (color == Unstrung) 0.18f else 0.5f), size * 0.12f, Offset(x - size * 0.17f, y - size * 0.2f))
}

/** [text] in beads. The first part of it, [strung] from 0 to 1, is coloured. */
@Composable
internal fun BeadText(text: String, description: String, modifier: Modifier, color: Color = Gold, strung: Float = 1f) {
    val places = remember(text) { beadPlaces(text) }
    Canvas(modifier.aspectRatio((text.length * 6 - 1) / 7f), description) {
        val step = size.height / 7
        places.forEachIndexed { i, (x, y) ->
            bead((x + 0.5f) * step, (y + 0.5f) * step, step * 0.9f, if (i < strung * places.size) color else Unstrung)
        }
    }
}

/** The word MURUT, which fills with gold as lessons are finished. */
@Composable
internal fun ColumnScope.MurutBeads(lessonsDone: Int, strung: Float = lessonsDone.toFloat() / COURSE.size) = BeadText(
    "MURUT", "Murut. $lessonsDone of ${COURSE.size} lessons done",
    Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp, bottom = 16.dp).widthIn(max = 420.dp).fillMaxWidth(),
    strung = strung,
)

private val POINT = listOf(RedBead, Gold, Color.White, SeaBead)

/** The beaded edge that hangs from the cloth. It is a plain pattern of our own, not a traditional Murut one. */
@Composable
internal fun BeadTrim() = Canvas(Modifier.fillMaxWidth().height(TRIM_HEIGHT)) {
    val points = (size.width / 70.dp.toPx()).roundToInt().coerceAtLeast(1)
    val step = size.width / (points * 7)
    drawRect(Cloth, size = Size(size.width, step * 1.5f))
    repeat(points * 7) { i ->
        val x = (i + 0.5f) * step
        bead(x, step / 2, step * 0.9f, SeaBead)
        val depth = 3 - abs(i % 7 - 3)
        for (row in 0..depth) bead(x, (row + 1.5f) * step, step * 0.9f, POINT[depth - row])
    }
}

/** Progress as beads on a thread, one for each question. The next one to string is white. */
@Composable
internal fun BeadStrand(total: Int, progress: Float, modifier: Modifier = Modifier) {
    val strung by animateFloatAsState(progress * total, label = "strung")
    Canvas(modifier.height(24.dp).progressSemantics(progress)) {
        val step = size.width / total
        drawLine(Unstrung, Offset(step / 2, center.y), Offset(size.width - step / 2, center.y), 2.dp.toPx())
        repeat(total) { i ->
            val passed = strung - i
            val near = (1 - abs(passed)).coerceAtLeast(0f)
            val color = if (passed > 0) lerp(Color.White, Gold, passed.coerceAtMost(1f)) else lerp(Unstrung, Color.White, near)
            bead((i + 0.5f) * step, center.y, minOf((15 + 6 * near).dp.toPx(), step * 0.95f), color)
        }
    }
}

/** One bead for each word, coloured by [AppModel.strength]. */
@Composable
internal fun StrengthBeads(strengths: List<String?>, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    val step = 18.dp
    Canvas(modifier.size(step * strengths.size, 14.dp)) {
        strengths.forEachIndexed { i, strength ->
            val color = when (strength) {
                "Hard" -> RedBead
                "Learning" -> Gold
                "Strong" -> SeaBead
                else -> Color.White
            }
            val line = 1.5.dp.toPx()
            val place = Offset(i * step.toPx() + line / 2, line / 2)
            val bead = Size(size.height - line, size.height - line)
            drawRoundRect(color, place, bead, CornerRadius(bead.width * 0.42f))
            drawRoundRect(outline, place, bead, CornerRadius(bead.width * 0.42f), Stroke(line))
        }
    }
}

// ---- Shared parts ----

/** The size does not follow the phone's font size, or a big font would leave no room for the words. */
@Composable
internal fun Emoji(text: String, size: Dp, modifier: Modifier = Modifier) =
    Text(text, modifier, fontSize = with(LocalDensity.current) { size.toSp() }, lineHeight = 1.25.em)

@Composable
internal fun Picture(word: Word, size: Dp = 64.dp) {
    val shape = RoundedCornerShape(size / 3)
    when {
        word.picture.startsWith("#") -> Box(
            Modifier
                .padding(size / 10)
                .size(size)
                .clip(shape)
                .background(Color(word.picture.toColorInt()))
                .border(2.dp, MaterialTheme.colorScheme.outline, shape)
                .semantics { contentDescription = word.english },
        )
        word.picture[0].isDigit() -> BeadText(word.picture, word.picture, Modifier.padding(size / 10).heightIn(max = size), Cloth)
        else -> Emoji(word.picture, size)
    }
}

/** A tappable card. [mark] turns it green with a tick (true) or red with a cross (false) once the answer is known. */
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
        else -> colors.surface to colors.outlineVariant
    }
    Box(modifier, propagateMinConstraints = true) {
        Surface(
            selected, onClick,
            Modifier.semantics { if (mark != null) stateDescription = if (mark) "Right answer" else "Wrong answer" },
            enabled, RoundedCornerShape(20.dp), fill,
            border = BorderStroke(if (selected || mark != null) 3.dp else 2.dp, edge),
        ) {
            Column(
                Modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
        if (mark != null) Box(Modifier.matchParentSize()) {
            Icon(
                painterResource(if (mark) R.drawable.ic_check else R.drawable.ic_close), null,
                Modifier.align(Alignment.TopEnd).offset(8.dp, (-8).dp).size(28.dp).clip(CircleShape).background(edge).padding(6.dp),
                Color.White,
            )
        }
    }
}

@Composable
internal fun OptionText(text: AnnotatedString) = Text(text, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

@Composable
internal fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) = Button(
    onClick, modifier.fillMaxWidth().heightIn(min = 56.dp), enabled, RoundedCornerShape(18.dp),
) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }

/** Sits on the cloth. */
@Composable
internal fun CloseButton(label: String, onClick: () -> Unit) = IconButton(onClick, Modifier.offset((-12).dp)) {
    Icon(painterResource(R.drawable.ic_close), label)
}
