package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class RepeatAskTest {
    @Test fun english() { assertTrue(RepeatAsk.matches("Say that again")); assertTrue(RepeatAsk.matches("repeat that, please!")); assertTrue(RepeatAsk.matches("Please repeat that")) }
    @Test fun arabic() { assertTrue(RepeatAsk.matches("كرري")); assertTrue(RepeatAsk.matches("عيدي اللي قلتيه")); assertTrue(RepeatAsk.matches("شنو قلتي؟")) }
    @Test fun otherSentencesAreNot() { assertFalse(RepeatAsk.matches("repeat after me hello")); assertFalse(RepeatAsk.matches("what is the time")); assertFalse(RepeatAsk.matches("")) }
}
