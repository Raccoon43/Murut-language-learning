package bn.murut

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

/** [picture] is an emoji, a numeral, or a #RRGGBB colour. Keep emoji to Unicode 10 or older so Android 8 can draw them. */
class Word(val murut: String, val english: String, val picture: String)

/** [gap] is the part left out in "Fill the gap". [hints] explains words a new learner has not met yet. */
class Sentence(val murut: String, val english: String, val gap: String, val hints: String) {
    val answer get() = english.trimEnd('.', '?').split(' ')
    val withGap get() = murut.replace(gap, "____", ignoreCase = true)
}

class Lesson(
    val title: String,
    val picture: String,
    val words: List<Word> = emptyList(),
    val sentences: List<Sentence> = emptyList(),
)

// Spelling follows the published Lun Bawang Bible, except waluh and liwa', where the dictionaries agree
// on another form. Every sentence is copied from a source: do not compose new ones without a speaker.
// No word here has been checked by a Temburong speaker yet.
// Add new lessons at the end: saved progress counts lessons by position.
val COURSE = listOf(
    Lesson("Greetings", "👋", listOf(
        Word("do' pekak", "good morning", "🌅"),
        Word("do' mepapu", "welcome", "🤗"),
        Word("anun bala?", "how are you?", "🙂"),
        Word("mo", "yes", "👍"),
        Word("nam", "no", "👎"),
    )),
    Lesson("Family", "🏠", listOf(
        Word("tinan", "mother", "👩"),
        Word("taman", "father", "👨"),
        Word("anak", "child", "🧒"),
        Word("rurum", "friend", "🤝"),
        Word("ruma'", "house", "🏠"),
    )),
    Lesson("Numbers", "🔢", listOf(
        Word("aceh", "one", "1"),
        Word("dueh", "two", "2"),
        Word("teluh", "three", "3"),
        Word("apat", "four", "4"),
        Word("limeh", "five", "5"),
    )),
    Lesson("Food", "🍚", listOf(
        Word("nuba'", "rice", "🍚"),
        Word("terur", "egg", "🥚"),
        Word("bua'", "fruit", "🍎"),
        Word("abpa'", "water", "💧"),
        Word("kuman", "eat", "🍽️"),
    )),
    Lesson("Animals", "🐃", listOf(
        Word("uko'", "dog", "🐕"),
        Word("lawid", "fish", "🐟"),
        Word("lal", "chicken", "🐓"),
        Word("suit", "bird", "🐦"),
        Word("kerubau", "buffalo", "🐃"),
    )),
    Lesson("First sentences", "💬", sentences = listOf(
        Sentence("Idé ngadanmu?", "What is your name?", "ngadanmu", "idé = who (Murut asks “who” for names)\nngadanmu = your name"),
        Sentence("Ngadanku Balang.", "My name is Balang.", "ngadanku", "ngadanku = my name\nBalang = a person's name"),
        Sentence("Amé' iapeh iko?", "Where are you going?", "iapeh", "amé' = go\niapeh = where\niko = you"),
        Sentence("Ui mawang niat.", "I am happy.", "mawang niat", "ui = I\nmawang niat = happy"),
        Sentence("Ui mawa namu.", "I love you.", "mawa", "ui = I\nmawa = love\nnamu = you"),
        Sentence("Iko metaga.", "You are beautiful.", "metaga", "iko = you\nmetaga = beautiful"),
    )),
    Lesson("Numbers 6 to 10", "🔟", listOf(
        Word("anem", "six", "6"),
        Word("tudu'", "seven", "7"),
        Word("waluh", "eight", "8"),
        Word("liwa'", "nine", "9"),
        Word("pulu'", "ten", "10"),
    )),
    Lesson("Body", "✋", listOf(
        Word("mateh", "eye", "👀"),
        Word("lalid", "ear", "👂"),
        Word("icung", "nose", "👃"),
        Word("tang", "mouth", "👄"),
        Word("ticu'", "hand", "✋"),
    )),
    Lesson("Nature", "🌳", listOf(
        Word("mateh aco", "sun", "☀️"),
        Word("bulan", "moon", "🌙"),
        Word("udan", "rain", "🌧️"),
        Word("apui", "fire", "🔥"),
        Word("kayuh", "tree", "🌳"),
    )),
    Lesson("Colours", "🎨", listOf(
        Word("mesia'", "red", "#D32F2F"),
        Word("mitem", "black", "#212121"),
        Word("mebuda'", "white", "#FFFFFF"),
        Word("mebirar", "yellow", "#FDD835"),
        Word("bata' langit", "blue", "#1E88E5"),
    )),
    Lesson("Actions", "🏃", listOf(
        Word("rudap", "sleep", "😴"),
        Word("ngirup", "drink", "🥤"),
        Word("nalan", "walk", "🚶"),
        Word("upun", "run", "🏃"),
        Word("maca'", "read", "📖"),
    )),
    Lesson("Sky and land", "⛰️", listOf(
        Word("gituen", "star", "⭐"),
        Word("laput", "cloud", "☁️"),
        Word("bui", "wind", "💨"),
        Word("busak", "flower", "🌺"),
        Word("pegkung", "mountain", "⛰️"),
    )),
    Lesson("Describing", "🐘", listOf(
        Word("rayeh", "big", "🐘"),
        Word("isuut", "small", "🐜"),
        Word("melau'", "hot", "♨️"),
        Word("meteneb", "cold", "❄️"),
        Word("medita'", "tall", "🦒"),
    )),
    Lesson("Question words", "❓", listOf(
        Word("anun", "what", "❓"),
        Word("idé", "who", "👤"),
        Word("iapeh", "where", "📍"),
        Word("idan", "when", "🕐"),
        Word("ngudeh", "why", "🤔"),
    )),
    Lesson("More sentences", "💬", sentences = listOf(
        Sentence("Anun ineh?", "What is that?", "anun", "anun = what\nineh = that"),
        Sentence("Ui pian kuman.", "I want to eat.", "kuman", "ui = I\npian = want\nkuman = eat"),
        Sentence("Ui meparing.", "I am thirsty.", "meparing", "ui = I\nmeparing = thirsty"),
        Sentence("Iko mileh.", "You are clever.", "mileh", "iko = you\nmileh = clever"),
        Sentence("Ui na kali'.", "I don't know.", "kali'", "ui = I\nna = not\nkali' = know"),
        Sentence("Maya' negku.", "Follow me.", "maya'", "maya' = follow\nnegku = me"),
        Sentence("Ngudeh iko nangi'?", "Why are you crying?", "ngudeh", "ngudeh = why\niko = you\nnangi' = cry"),
        Sentence("Aleg nangi'.", "Don't cry.", "aleg", "aleg = don't\nnangi' = cry"),
    )),
)

sealed interface Question

/** Pick [word] out of [options]. With [pictures] the word is being taught; without, it is recalled. */
class Choose(val word: Word, val options: List<Word>, val pictures: Boolean) : Question
class Match(val left: List<Word>, val right: List<Word>) : Question
class Build(val sentence: Sentence, val tiles: List<String>) : Question

/** Pick the part that is missing from [sentence]. */
class Gap(val sentence: Sentence, val options: List<String>) : Question

/** A flashcard. The learner says whether they remembered it. [toMurut] asks for the Murut word. */
class Card(val word: Word, val toMurut: Boolean) : Question

fun Lesson.choose(word: Word, pictures: Boolean, random: Random) =
    Choose(word, ((words - word).shuffled(random).take(3) + word).shuffled(random), pictures)

fun Lesson.questions(random: Random = Random): List<Question> {
    // Teach a word, then recall the one before it, and finish by matching them all.
    val aboutWords = words.flatMapIndexed { i, word ->
        listOfNotNull(choose(word, true, random), words.getOrNull(i - 1)?.let { choose(it, false, random) })
    }
    val wordsEnd = if (words.isEmpty()) emptyList() else
        listOf(choose(words.last(), false, random), Match(words.shuffled(random), words.shuffled(random)))

    // Capitals are ignored here, or "you" and "You" could both appear and a correct answer be marked wrong.
    val allTiles = sentences.flatMap { it.answer }.distinctBy { it.lowercase() }
    val aboutSentences = sentences.map { sentence ->
        val extras = allTiles.filter { tile -> sentence.answer.none { it.equals(tile, ignoreCase = true) } }
        Build(sentence, (sentence.answer + extras.shuffled(random).take(3)).shuffled(random))
    }
    val gaps = sentences.map { sentence ->
        val others = (sentences - sentence).map { it.gap }
        Gap(sentence, (others.shuffled(random).take(3) + sentence.gap).shuffled(random))
    }
    return aboutWords + wordsEnd + aboutSentences + gaps.shuffled(random).take(4)
}

/** A lesson being played, or practice when [index] is null. A question answered wrongly comes back at the end. */
class LessonRun(val index: Int?, questions: List<Question>) {
    private val queue = mutableStateListOf<Question>().apply { addAll(questions) }
    val total = questions.size
    val current get() = queue.firstOrNull()
    val progress get() = 1f - queue.size.toFloat() / total
    var mistakes by mutableIntStateOf(0)
        private set

    /** Counts answers, so the screen can tell a repeated question from the same one. */
    var step by mutableIntStateOf(0)
        private set

    fun answer(correct: Boolean) {
        val question = queue.removeAt(0)
        if (!correct) {
            mistakes++
            queue.add(question)
        }
        step++
    }
}

/** Days are counted since 1970. */
fun nextStreak(streak: Int, lastDay: Long, today: Long) = when (lastDay) {
    today -> streak
    today - 1 -> streak + 1
    else -> 1
}

fun currentStreak(streak: Int, lastDay: Long, today: Long) = if (lastDay >= today - 1) streak else 0
