package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class GlossaryTest {
    private val g = Glossary.parse("Mira = ميرا\nShadow Blade -> نصل الظل\nmana: المانا\nbad line\n= nothing\nmira = duplicate")
    @Test fun parse() { assertEquals(3, g.size); assertEquals("نصل الظل", g[1].to); assertEquals("المانا", g[2].to) }
    @Test fun promptOnlyWhatAppears() {
        assertEquals("Mira = ميرا", Glossary.forPrompt(g, "Mira smiled."))
        assertEquals("", Glossary.forPrompt(g, "Nobody here."))
        assertEquals("", Glossary.forPrompt(g, "Miranda smiled."))          // whole words only
    }
    @Test fun splitAndJoin() {
        val pieces = Glossary.split("Mira lifted the Shadow Blade slowly.", g)
        assertEquals(listOf("Mira", " lifted the ", "Shadow Blade", " slowly."), pieces.map { it.text.let { t -> if (pieces.first { p -> p.text == t }.fixed) (g.first { e -> e.to == t }.term) else t } })
        val out = Glossary.join(pieces) { "[" + it + "]" }
        assertEquals("ميرا [lifted the] نصل الظل [slowly.]", out)
    }
    @Test fun noTermsMeansOnePiece() { val p = Glossary.split("Hello there", g); assertEquals(1, p.size); assertFalse(p[0].fixed) }
    @Test fun failureFailsTheLine() { assertNull(Glossary.join(Glossary.split("Mira said hi", g)) { null }) }
    @Test fun logKeepsLastAndSkipsRepeats() {
        var s = ""; s = TranslateLog.add(s, "a\nb"); s = TranslateLog.add(s, "b\nc")
        assertEquals(listOf("a", "b", "c"), TranslateLog.last(s, 10)); assertEquals(listOf("c"), TranslateLog.last(s, 1))
        for (i in 1..200) s = TranslateLog.add(s, "line $i"); assertEquals(TranslateLog.MAX, s.split("\n").size)
    }
    @Test fun polishPromptHasEverything() {
        val p = Translate.polishPrompt("Hi Mira", "مرحبا ميرا", "Arabic", 1, "- Mira: x", "Mira", "Mira = ميرا")
        assertTrue(p.contains("Hi Mira") && p.contains("مرحبا ميرا") && p.contains("Iraqi") && p.contains("Mira = ميرا") && p.contains("repeat it unchanged"))
    }
    @Test fun historyReplaceLast() { val h = Translate.History(3); h.add("a"); h.add("b"); assertEquals(listOf("a", "c"), h.replaceLast("c")) }
}
