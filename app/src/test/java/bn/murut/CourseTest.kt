package bn.murut

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CourseTest {
    /** Questions are shuffled, so check many shuffles of every lesson. */
    private fun everyQuestion() = COURSE.flatMap { lesson -> (1..200).flatMap { lesson.questions(Random(it)) } }

    @Test
    fun choicesHaveFourDifferentOptionsAndOneRightAnswer() {
        val questions = everyQuestion().filterIsInstance<Choose>()
        assertTrue(questions.isNotEmpty())
        questions.forEach { q ->
            assertEquals(4, q.options.map { it.murut }.toSet().size)
            assertEquals(4, q.options.map { it.english }.toSet().size)
            assertEquals(4, q.options.map { it.picture }.toSet().size)
            assertEquals(1, q.options.count { it == q.word })
        }
    }

    @Test
    fun noWordIsTaughtTwice() {
        val words = COURSE.flatMap { it.words }
        assertEquals(words.size, words.map { it.murut }.toSet().size)
        assertEquals(words.size, words.map { it.english }.toSet().size)
    }

    @Test
    fun matchShowsTheSameWordsOnBothSides() {
        val questions = everyQuestion().filterIsInstance<Match>()
        assertTrue(questions.isNotEmpty())
        questions.forEach { assertEquals(it.left.toSet(), it.right.toSet()) }
    }

    @Test
    fun tilesCanBuildTheSentence() {
        val questions = everyQuestion().filterIsInstance<Build>()
        assertTrue(questions.isNotEmpty())
        questions.forEach { q ->
            assertTrue(q.sentence.murut, q.tiles.containsAll(q.sentence.answer))
            // "you" and "You" side by side would mark a correct sentence wrong.
            assertEquals("repeated tile in ${q.sentence.murut}", q.tiles.size, q.tiles.map { it.lowercase() }.toSet().size)
        }
    }

    @Test
    fun gapHasOneRightOption() {
        COURSE.flatMap { it.sentences }.forEach {
            assertEquals(it.murut, 1, Regex(Regex.escape(it.gap), RegexOption.IGNORE_CASE).findAll(it.murut).count())
        }
        val questions = everyQuestion().filterIsInstance<Gap>()
        assertTrue(questions.isNotEmpty())
        questions.forEach { q ->
            assertEquals(4, q.options.map { it.lowercase() }.toSet().size)
            assertEquals(1, q.options.count { it == q.sentence.gap })
            assertTrue(q.sentence.withGap, "____" in q.sentence.withGap)
        }
    }

    @Test
    fun rememberedWordsWaitLongerEachTime() {
        var memory = Memory()
        val waits = (1..6).map { memory = memory.remembered(100); memory.due - 100 }
        assertEquals(listOf(1L, 3L, 7L, 14L, 30L, 30L), waits)
    }

    @Test
    fun onlyDueWordsFromFinishedLessonsAreReviewed() {
        assertEquals(emptyList<Word>(), dueWords(0, 100) { Memory() })
        // Progress saved before flashcards existed has no memory, so every finished word is ready.
        assertEquals(COURSE[0].words + COURSE[1].words, dueWords(2, 100) { Memory() })

        val (known, tomorrow, hard) = COURSE[0].words
        val due = dueWords(1, 100) {
            when (it) {
                known -> Memory(3, 100)
                tomorrow -> Memory(1, 101)
                hard -> Memory()
                else -> Memory(1, 99)
            }
        }
        assertEquals(hard, due.first())
        assertEquals(known, due.last())
        assertTrue(tomorrow !in due)
    }

    @Test
    fun speedRoundScoresOnlyRightAnswers() {
        val run = SpeedRun(listOf(COURSE[0], COURSE[1]), Random(1))
        repeat(50) {
            val asked = run.question
            assertTrue(asked.word in asked.options)
            run.answer(asked.options.first { it != asked.word })
            assertEquals(it, run.score)
            assertEquals("a mistake stays on screen", asked, run.question)
            run.next()
            assertTrue("the same word twice in a row", run.question.word != asked.word)
            run.answer(run.question.word)
            assertEquals(it + 1, run.score)
        }
    }

    @Test
    fun searchForgivesAccentsAndApostrophes() {
        fun words(search: String) = searchCourse(search).flatMap { it.words }.map { it.murut }
        assertEquals(listOf("ruma'"), words("ruma"))
        assertEquals(listOf("ruma'"), words(" Ruma’ "))
        assertEquals(listOf("ruma'"), words("house"))
        assertTrue("idé" in words("ide"))
        assertTrue(searchCourse("ngadanmu").single().sentences.single().english == "What is your name?")
        assertEquals(COURSE.size, searchCourse("").size)
        assertTrue(searchCourse("zzz").isEmpty())
    }

    @Test
    fun wrongAnswerComesBackUntilItIsRight() {
        val questions = COURSE[0].questions(Random(1))
        val run = LessonRun(0, questions)
        run.answer(false)
        assertEquals(0f, run.progress)
        questions.drop(1).forEach { assertEquals(it, run.current); run.answer(true) }

        assertEquals(questions[0], run.current)
        run.answer(false)
        assertEquals("the last question can also come back", questions[0], run.current)
        run.answer(true)

        assertNull(run.current)
        assertEquals(1f, run.progress)
        assertEquals(2, run.mistakes)
        assertEquals(questions.size + 2, run.step)
    }

    @Test
    fun streakGrowsOncePerDayAndRestartsAfterAMissedDay() {
        assertEquals(1, nextStreak(0, 0, 20_000))
        assertEquals(4, nextStreak(3, 19_999, 20_000))
        assertEquals(3, nextStreak(3, 20_000, 20_000))
        assertEquals(1, nextStreak(3, 19_998, 20_000))
        assertEquals(3, currentStreak(3, 19_999, 20_000))
        assertEquals(0, currentStreak(3, 19_998, 20_000))
    }

    @Test
    fun everyBeadLetterCanBeStrung() {
        val shapes = "0123456789MURT".map { beadPlaces("$it") }
        assertEquals("two letters look the same", shapes.size, shapes.toSet().size)
        shapes.forEach { places ->
            assertEquals(0, places.minOf { (_, y) -> y })
            assertEquals(6, places.maxOf { (_, y) -> y })
        }
        // Letters stand side by side, 6 columns apart.
        assertEquals(beadPlaces("1").map { (x, y) -> x + 6 to y }, beadPlaces("71").drop(beadPlaces("7").size))
        // Number words are drawn in beads too.
        COURSE.flatMap { it.words }.map { it.picture }.filter { it[0].isDigit() }.forEach { beadPlaces(it) }
    }
}
