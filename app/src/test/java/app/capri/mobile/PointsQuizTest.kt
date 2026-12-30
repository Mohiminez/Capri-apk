package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PointsQuizTest {
    private fun many(s: Points.State, id: String, n: Int, day: String = "d1"): Points.State { var x = s; repeat(n) { x = Points.event(x, id, day) }; return x }

    @Test fun missionsPayInStepsUpToTheDailyCap() {
        val nine = many(Points.State(), "chat", 9)
        assertEquals(10, nine.lifetime)                       // the one-time prize only
        assertEquals(15, Points.event(nine, "chat", "d1").lifetime)
        val full = many(Points.State(), "chat", 200)
        assertEquals(40, full.lifetime)
        assertEquals(70, many(full, "chat", 200, "d2").lifetime)
    }

    @Test fun oncePrizesAndTheCapOnUnevenPayouts() {
        val s = many(Points.State(), "pats", 100)
        assertEquals(15, s.lifetime)
        assertEquals(19, Points.event(Points.State(), "win", "d1").let { many(it, "win", 5) }.lifetime)
        assertEquals(10, many(Points.State(), "johnny", 3).lifetime)
    }

    @Test fun goldCostsPointsButNotTheTitle() {
        val rich = Points.State(lifetime = 160)
        val bought = Points.buyGold(rich)
        assertEquals(10, bought.balance); assertEquals("NETRUNNER", bought.title); assertTrue(bought.gold)
        assertEquals(bought, Points.buyGold(bought))
        assertEquals(Points.State(lifetime = 149), Points.buyGold(Points.State(lifetime = 149)))
        assertEquals("LEGEND", Points.State(lifetime = 1500).title)
    }

    @Test fun thePointsStringComesBack() {
        val s = many(many(Points.State(), "chat", 13), "game", 1)
        assertEquals(s, Points.read(Points.write(s)))
        assertEquals(Points.State(), Points.read("garbage"))
    }

    @Test fun quizRequests() {
        val r = Quiz.request("Quiz me on space, 7 questions.")!!
        assertEquals("space", r.topic); assertEquals(7, r.count)
        val a = Quiz.request("اختبرني في التاريخ، ٣ أسئلة")!!
        assertEquals("التاريخ", a.topic); assertEquals(3, a.count)
        assertEquals(5, Quiz.request("capri, test me on 1984")!!.count)
        assertEquals("1984", Quiz.request("capri, test me on 1984")!!.topic)
        assertEquals(15, Quiz.request("quiz me on cats 99 questions")!!.count)
        for (no in listOf("test the microphone", "what is a quiz", "quiz me", "اختبار السرعة بطيء")) assertNull(no, Quiz.request(no))
    }

    private val json = "Sure! [{\"q\":\"2+2?\",\"o\":[\"3\",\"4\",\"5\",\"6\"],\"a\":1,\"w\":\"Sums.\"},{\"q\":\"bad\",\"o\":[\"x\"],\"a\":0},{\"q\":\"Sky?\",\"o\":[\"Blue\",\"Red\",\"Green\",\"Pink\"],\"a\":0}] done"

    @Test fun badQuestionsAreLeftOut() {
        assertEquals(2, Quiz.parse(json).size)
        for (bad in listOf("", "no", "[", "[1,2]", "[{]")) assertTrue(Quiz.parse(bad).isEmpty())
    }

    @Test fun answersByLetterNumberArabicOrWords() {
        val o = listOf("3", "4", "5", "6")
        assertEquals(1, Quiz.choice("4", o))      // the option's words win over its number
        assertEquals(1, Quiz.choice("B.", o)); assertEquals(1, Quiz.choice("ب", o)); assertEquals(0, Quiz.choice("١", o))
        assertEquals(1, Quiz.choice("2", listOf("a1", "b1", "c1", "d1")))
        assertNull(Quiz.choice("what time is it", o))
    }

    @Test fun aWholeQuiz() {
        val s = Quiz.Session(Quiz.parse(json), false)
        assertNull(s.answer("hmm what"))
        assertTrue(s.answer("b")!!.startsWith("Right."))
        val last = s.answer("pink")!!
        assertTrue(last.contains("A) Blue") && last.contains("Score: 1 of 2."))
        assertTrue(s.over); assertNull(s.answer("a"))
    }

    @Test fun stoppingAQuiz() {
        val s = Quiz.Session(Quiz.parse(json), false)
        assertNotNull(s.answer("stop")); assertTrue(s.over)
    }
}
