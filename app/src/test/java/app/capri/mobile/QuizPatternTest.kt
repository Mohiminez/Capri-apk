package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class QuizPatternTest {
    @Test fun aCountAtTheEndIsStillReadWithoutTheOldBoundary() {
        val a = Quiz.request("quiz me on space, 7 questions")!!
        assertEquals("space" to 7, a.topic to a.count)
        val b = Quiz.request("اختبرني في الفضاء ٣ أسئلة")!!
        assertEquals("الفضاء" to 3, b.topic to b.count)
    }
}
