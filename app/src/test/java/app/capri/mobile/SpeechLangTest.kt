package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class SpeechLangTest {
    @Test fun emptyFollowsTheApp() = assertEquals("ar-IQ", SpeechLang.resolve("", "ar-IQ"))
    @Test fun savedChoiceWins() = assertEquals("en-GB", SpeechLang.resolve("en-GB", "ar-IQ"))
    @Test fun unknownSavedTagFallsBack() = assertEquals("ar", SpeechLang.resolve("xx-YY", "ar"))
    @Test fun indexRoundTrip() {
        for (i in SpeechLang.options.indices) assertEquals(i, SpeechLang.indexOf(SpeechLang.tagAt(i)))
        assertEquals(0, SpeechLang.indexOf("nope")); assertEquals("", SpeechLang.tagAt(999))
    }
    @Test fun tagsAreUnique() = assertEquals(SpeechLang.options.size, SpeechLang.options.map { it.tag }.toSet().size)
    @Test fun everyOptionHasBothLabels() = SpeechLang.options.forEach { assertTrue(it.en.isNotBlank() && it.ar.isNotBlank()) }
}

class SpeechLangWhisperTest {
    @Test fun savedChoiceGivesTwoLetterCode() { org.junit.Assert.assertEquals("ar", SpeechLang.whisperCode("ar-IQ", "en")); org.junit.Assert.assertEquals("fr", SpeechLang.whisperCode("fr-FR", "")) }
    @Test fun emptyFollowsTheApp() = org.junit.Assert.assertEquals("en", SpeechLang.whisperCode("", "en"))
    @Test fun unknownTagFollowsTheApp() = org.junit.Assert.assertEquals("ar", SpeechLang.whisperCode("zz-ZZ", "ar"))
}
