package app.capri.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceFollowUpTest {
    @Test fun closingPhrasesEndIt() {
        for (s in listOf("thanks", "Thank you!", "Capri, thanks", "that's all", "bye.", "شكراً", "يا كابري شكرا", "مشكور", "خلاص", "مع السلامة", "Merci", "спасибо"))
            assertTrue(s, VoiceFollowUp.ends(s))
    }
    @Test fun normalSpeechDoesNot() {
        for (s in listOf("thanks for the weather, what about tomorrow", "play some music", "شكرا بس وين المطعم", "", "   "))
            assertFalse(s, VoiceFollowUp.ends(s))
    }
    @Test fun reopensAfterQuestionsOnlyByDefault() {
        assertTrue(VoiceFollowUp.reopens("Want me to open it?", false))
        assertTrue(VoiceFollowUp.reopens("تبيني أفتحه؟", false))
        assertFalse(VoiceFollowUp.reopens("Done, it's open.", false))
        assertTrue(VoiceFollowUp.reopens("Done, it's open.", true))
        assertFalse(VoiceFollowUp.reopens("", true))
    }
}
