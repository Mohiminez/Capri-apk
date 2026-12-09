package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialogueStyleTest {
    @Test fun variedRepliesGiveNoNote() {
        val r = listOf("Sure, opening it now.", "Heh, that was close.", "Battery is at 40 percent.", "Try the left door.", "Done, anything else?")
        assertEquals("", DialogueStyle.note(r))
    }
    @Test fun repeatedOpeningIsFlagged() {
        val r = listOf("Heh, nice one.", "Heh, I see it.", "Heh, sure thing.", "Okay then.", "Heh, again?")
        assertTrue(DialogueStyle.analyse(r).repeatedOpening)
        assertTrue(DialogueStyle.note(r).contains("began the same way"))
    }
    @Test fun repeatedSentenceIsFlaggedAndNotQuoted() {
        val r = listOf("Nothing escapes me. Go on.", "Wow. Nothing escapes me!", "Fine, nothing escapes me.", "Ok.")
        val n = DialogueStyle.note(r)
        assertTrue(n.contains("reused whole sentences"))
        assertFalse(n.lowercase().contains("nothing escapes"))
    }
    @Test fun tooFewRepliesIsIgnoredAndTagsAreStripped() {
        assertEquals("", DialogueStyle.note(listOf("Heh, a.", "Heh, b.")))
        val r = List(4) { "[[open:YouTube]] Okay, done $it" }
        assertTrue(DialogueStyle.analyse(r).repeatedOpening)
    }
    @Test fun arabicOpenings() {
        val r = List(5) { "يلا حبيبي شوف $it" }
        assertTrue(DialogueStyle.analyse(r).repeatedOpening)
    }
}
