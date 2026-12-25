package bn.murut

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Drops accents and punctuation, so that a search for "ruma" finds ruma' and "ide" finds idé. */
fun plain(text: String) = text.lowercase().replace('é', 'e').filter { it.isLetterOrDigit() || it == ' ' }

/** Every lesson with only the words and sentences that match [search] in either language. */
fun searchCourse(search: String): List<Lesson> {
    val wanted = plain(search).trim()
    fun matches(murut: String, english: String) = wanted in plain(murut) || wanted in plain(english)
    return COURSE.map { lesson ->
        Lesson(
            lesson.title,
            lesson.picture,
            lesson.words.filter { matches(it.murut, it.english) },
            lesson.sentences.filter { matches(it.murut, it.english) },
        )
    }.filter { it.words.isNotEmpty() || it.sentences.isNotEmpty() }
}

@Composable
internal fun WordsTab(model: AppModel) {
    val colors = MaterialTheme.colorScheme
    var search by rememberSaveable { mutableStateOf("") }
    val found = searchCourse(search)
    Column(Modifier.fillMaxSize()) {
        Page(Modifier.background(Cloth)) {
            TextField(
                search,
                { search = it },
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                label = { Text("Search Murut or English") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        }
        Box(Modifier.weight(1f)) {
            Page(Modifier.fillMaxHeight()) {
                LazyColumn(contentPadding = PaddingValues(top = TRIM_HEIGHT + 4.dp, bottom = 24.dp)) {
                    if (search.isBlank()) item { ReadingGuide() }
                    if (found.isEmpty()) item { Text("Nothing found for “$search”.", Modifier.padding(top = 8.dp)) }
                    items(found) { lesson ->
                        Heading(lesson.title, Modifier.padding(start = 4.dp, top = 24.dp, bottom = 10.dp), size = 20)
                        WordCard(lesson, model::strength)
                    }
                }
            }
            BeadTrim()
        }
    }
}

@Composable
private fun ReadingGuide() {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(
        { open = !open },
        Modifier.fillMaxWidth().semantics { stateDescription = if (open) "Open" else "Closed" },
        shape = RoundedCornerShape(24.dp), color = Sea, contentColor = Cloth,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("How to read Murut", Modifier.weight(1f), size = 20)
                Icon(painterResource(R.drawable.ic_expand), null, Modifier.rotate(if (open) 180f else 0f))
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "'" to "a short stop in the throat, like the middle of “uh-oh”",
                        "c" to "like “ch” in “chin”",
                        "ng" to "like “ng” in “sing”, even at the start of a word",
                        "e" to "like the “a” in “about”",
                        "é" to "like the “é” in “café”",
                    ).forEach { (letter, sound) ->
                        Row(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(murut(letter), Modifier.width(40.dp).alignByBaseline(), fontSize = 20.sp)
                            Text(sound, Modifier.weight(1f).alignByBaseline())
                        }
                    }
                    Text("From C. J. Mortensen’s 2021 study. Temburong speech may differ.", Modifier.padding(top = 4.dp), fontSize = 14.sp)
                }
            }
        }
    }
}

/** Everything a lesson teaches, on one card. */
@Composable
internal fun WordCard(lesson: Lesson, strength: (Word) -> String? = { null }) {
    val line = MaterialTheme.colorScheme.surfaceVariant
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            lesson.words.forEachIndexed { i, word ->
                if (i > 0) HorizontalDivider(color = line)
                WordRow(word, strength(word))
            }
            lesson.sentences.forEachIndexed { i, sentence ->
                if (i > 0) HorizontalDivider(color = line)
                SentenceRow(sentence)
            }
        }
    }
}

@Composable
private fun WordRow(word: Word, strength: String?) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.width(52.dp), Alignment.Center) { Picture(word, 28.dp) }
        Column(Modifier.weight(1f)) {
            Text(murut(word.murut), fontSize = 20.sp)
            Text(word.english, color = quiet)
        }
        if (strength != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(strength, color = quiet, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            StrengthBeads(listOf(strength))
        }
    }
}

@Composable
private fun SentenceRow(sentence: Sentence) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp)) {
        Text(murut(sentence.murut), fontSize = 20.sp)
        Text(sentence.english, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
