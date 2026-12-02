package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class LensTest {
    @Test fun scripts() {
        assertEquals(Lens.Script.LATIN, Lens.script("Hello there, Mira"))
        assertEquals(Lens.Script.KANA, Lens.script("こんにちは、ミラ"))
        assertEquals(Lens.Script.KANA, Lens.script("今日は雨ですね"))            // kana mixed with kanji is Japanese
        assertEquals(Lens.Script.HAN, Lens.script("你好,你在哪里"))
        assertEquals(Lens.Script.HANGUL, Lens.script("안녕하세요"))
        assertEquals(Lens.Script.CYRILLIC, Lens.script("Привет, друг"))
        assertEquals(Lens.Script.ARABIC, Lens.script("وين كنت؟"))
        assertEquals(Lens.Script.OTHER, Lens.script("1234 !!"))
    }
    @Test fun tags() {
        assertEquals("ar", Lens.tag("Arabic")); assertEquals("ja", Lens.tag("japanese")); assertNull(Lens.tag("Kurdish")); assertNull(Lens.tag(""))
        assertEquals("ja", Lens.tagFor(Lens.Script.KANA)); assertNull(Lens.tagFor(Lens.Script.LATIN))
    }
    @Test fun readerOrder() {
        assertEquals(listOf(1), Lens.readers("Japanese", 0)); assertEquals(listOf(2), Lens.readers("Korean", 0)); assertEquals(listOf(0), Lens.readers("French", 2))
        assertEquals(listOf(2, 0, 1, 3), Lens.readers("", 2)); assertEquals(listOf(0, 1, 2, 3), Lens.readers("", 0))
    }
    @Test fun enoughAndOrder() {
        assertFalse(Lens.enough(listOf(Lens.Block("O", 0, 0, 5, 5)))); assertTrue(Lens.enough(listOf(Lens.Block("Hello there", 0, 0, 5, 5))))
        val o = Lens.order(listOf(Lens.Block("c", 0, 200, 50, 240), Lens.Block("b", 300, 12, 360, 52), Lens.Block("a", 10, 10, 60, 50)))
        assertEquals(listOf("a", "b", "c"), o.map { it.text })
    }
    @Test fun alreadyTarget() {
        assertTrue(Lens.alreadyTarget("وين كنت؟", "ar")); assertFalse(Lens.alreadyTarget("Where were you?", "ar"))
        assertTrue(Lens.alreadyTarget("こんにちは", "ja")); assertTrue(Lens.alreadyTarget("你好吗", "zh")); assertFalse(Lens.alreadyTarget("Hello", "en"))
    }
    @Test fun worth() {
        assertFalse(Lens.worth("12:30")); assertFalse(Lens.worth("OK")); assertFalse(Lens.worth("PLAY")); assertTrue(Lens.worth("Where were you?")); assertTrue(Lens.worth("今日は雨"))
    }
    @Test fun fit() {
        assertTrue(Lens.fitPx("Hi", 400, 100, 12, 40) == 40)
        val big = Lens.fitPx("A long line of dialogue that has to wrap over several lines inside a small box", 200, 60, 12, 40)
        assertTrue(big in 12..24)
        assertEquals(12, Lens.fitPx("x".repeat(500), 100, 30, 12, 40))
    }
    @Test fun scaledAndSame() {
        val b = Lens.Block("a", 10, 20, 30, 40).scaled(2f); assertEquals(20, b.l); assertEquals(80, b.b)
        assertTrue(Lens.same(listOf("a", "b"), listOf("a", "b"))); assertFalse(Lens.same(listOf("a"), listOf("a", "b")))
    }

    @Test fun sourceNeverGuessedFromShortLines() {
        assertEquals("en", Lens.pickSource("Mira: hi there", "id", "en"))                    // short: keep English
        val long = "Where were you last night? I waited at the old station for hours and nobody came."
        assertEquals("fr", Lens.pickSource(long, "fr", "en")); assertEquals("en", Lens.pickSource(long, "xx", "en")); assertEquals("en", Lens.pickSource(long, null, "en"))
        assertEquals("ja", Lens.pickSource("こんにちは", "en", "en"))
    }
    @Test fun arabicPolish() {
        assertEquals("وين كنت؟", ArabicFix.polish("وين كنت ?")); assertEquals("أهلا، كيف حالك؟", ArabicFix.polish("أهلا , كيف حالك ?"))
        assertEquals("Hello, world?", ArabicFix.polish("Hello, world?"))
        assertEquals("مرحبا بك", ArabicFix.polish("مرحبا   بك"))
        assertTrue(ArabicFix.isArabic("هلا")); assertFalse(ArabicFix.isArabic("hello"))
    }
    @Test fun promptStyles() {
        assertTrue(Translate.prompt("Hello there friend", "Arabic", false, dialect = 1).contains("Iraqi"))
        assertTrue(Translate.prompt("Hello there friend", "Arabic", false, dialect = 0).contains("Modern Standard"))
        assertTrue(Translate.prompt("Hello there friend", "French", false).contains("natural spoken French"))
    }
}
