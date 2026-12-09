package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ArabicDialectTest {
    @Test fun defaultKeepsTheOriginalWording() {
        assertTrue(ArabicDialect.line(0).contains("natural, warm, playful Arabic with a light Gulf flavour, as a girl would speak (feminine forms for yourself), in short sentences."))
        assertTrue(ArabicDialect.line(0).contains("Never translate tags."))
    }
    @Test fun iraqiNamesIraqi() = assertTrue(ArabicDialect.line(1).contains("Iraqi"))
    @Test fun outOfRangeIsSafe() { assertEquals(ArabicDialect.line(0), ArabicDialect.line(-4)); assertEquals(ArabicDialect.line(5), ArabicDialect.line(99)) }
    @Test fun everyOptionHasBothLabelsAndAFlavour() = ArabicDialect.options.forEach { assertTrue(it.en.isNotBlank() && it.ar.isNotBlank() && it.flavour.isNotBlank()) }
    @Test fun speakableLineMentionsAddresses() = assertTrue(ArabicDialect.SPEAKABLE.contains("web addresses"))
}

class ArabicDialectMaleTest {
    @Test fun maleCharactersSpeakMasculine() {
        assertTrue(ArabicDialect.line(1, male = true).contains("masculine forms for yourself"))
        assertFalse(ArabicDialect.line(1, male = true).contains("feminine"))
    }
    @Test fun defaultStaysFeminine() = assertTrue(ArabicDialect.line(0).contains("feminine forms for yourself"))
}
