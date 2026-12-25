package bn.murut

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
    var search by rememberSaveable { mutableStateOf("") }
    val found = searchCourse(search)
    // Includes the keyboard, so the last word can be scrolled above it.
    val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            search,
            { search = it },
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp),
            label = { Text("Search Murut or English") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp + bottom),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (search.isBlank()) item { ReadingGuide() }
            if (found.isEmpty()) item { Text("Nothing found for “$search”.", Modifier.padding(top = 16.dp)) }
            found.forEach { lesson ->
                item {
                    Text(
                        lesson.title,
                        Modifier.padding(top = 16.dp).semantics { heading() },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                items(lesson.words) { WordRow(it, model.strength(it)) }
                items(lesson.sentences) { SentenceRow(it) }
            }
        }
    }
}

@Composable
private fun ReadingGuide() {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(4.dp)) {
            Text("How to read Murut", Modifier.semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            listOf(
                "'" to "a short stop in the throat, like the middle of “uh-oh”",
                "c" to "like “ch” in “chin”",
                "ng" to "like “ng” in “sing”, even at the start of a word",
                "e" to "like the “a” in “about”",
                "é" to "like the “é” in “café”",
            ).forEach { (letter, sound) ->
                Row(Modifier.semantics(mergeDescendants = true) {}) {
                    Text(letter, Modifier.width(36.dp), fontWeight = FontWeight.ExtraBold)
                    Text(sound)
                }
            }
            Text("From C. J. Mortensen’s 2021 study. Temburong speech may differ.", Modifier.padding(top = 4.dp), fontSize = 13.sp)
        }
    }
}

@Composable
private fun WordRow(word: Word, strength: String?) {
    Surface(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Picture(word, 30)
            Column(Modifier.weight(1f)) {
                Text(word.murut, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(word.english, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (strength != null) Text(strength, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun SentenceRow(sentence: Sentence) {
    Surface(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(sentence.murut, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(sentence.english, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
