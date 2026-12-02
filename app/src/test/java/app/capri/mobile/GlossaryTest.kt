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

class TranslateToolsTest {
    @Test fun fuzzyIgnoresOcrJitter() {
        assertTrue(Fuzzy.dice("Where were you last night", "Where were you last nigth") > 0.88)
        assertTrue(Fuzzy.dice("Where were you", "Open the door") < 0.4)
        assertEquals("where were you", Fuzzy.find(listOf("hello there", "where were you"), "where were yau"))
        assertNull(Fuzzy.find(listOf("hello there"), "completely different text"))
    }
    @Test fun settleWaitsForTypewriter() {
        val s = Settle()
        assertFalse(s.stable("Mira: Whe")); assertFalse(s.stable("Mira: Where we")); assertFalse(s.stable("Mira: Where were you?"))
        assertTrue(s.stable("Mira: Where were you?")); assertEquals(1, s.unchanged); assertTrue(s.stable("Mira: Where were you?")); assertEquals(2, s.unchanged)
        assertFalse(s.stable("")); assertFalse(s.stable("x y z"))
    }
    @Test fun ignorePhrases() {
        val p = Ignore.parse("TAP TO CONTINUE\n\nx\nauto")
        assertEquals(listOf("tap to continue", "auto"), p)
        assertTrue(Ignore.skip("Tap to continue...", p)); assertFalse(Ignore.skip("Where were you", p)); assertFalse(Ignore.skip("anything", emptyList()))
    }
    @Test fun perAppMap() {
        var m = ""; m = AppMap.put(m, "a.b", 2); m = AppMap.put(m, "c.d", 1); m = AppMap.put(m, "a.b", 4)
        assertEquals(4, AppMap.get(m, "a.b", 0)); assertEquals(1, AppMap.get(m, "c.d", 0)); assertEquals(9, AppMap.get(m, "x.y", 9))
    }
    @Test fun mergeJoinsDialogueLines() {
        val m = Lens.merge(listOf(Lens.Block("Where were you last night?", 100, 800, 700, 840), Lens.Block("I waited for hours.", 100, 850, 520, 890), Lens.Block("MENU", 900, 50, 1000, 90)))
        assertEquals(2, m.size); assertEquals("MENU", m[0].text); assertEquals("Where were you last night? I waited for hours.", m[1].text); assertEquals(890, m[1].b)
    }
    @Test fun mergeKeepsFarBlocksApart() {
        assertEquals(2, Lens.merge(listOf(Lens.Block("First box here", 100, 100, 500, 140), Lens.Block("Second box far below", 100, 600, 500, 640))).size)
    }
    @Test fun areasAndDelay() {
        assertEquals(listOf(0, 500, 1000, 1000), Lens.area(1, 1000, 1000).toList()); assertEquals(listOf(0, 0, 1000, 1000), Lens.area(0, 1000, 1000).toList())
        assertEquals(2000L, Lens.nextDelayMs(2, 0)); assertEquals(8000L, Lens.nextDelayMs(2, 9))
    }

    @Test fun areaCommands() {
        assertEquals("1", Translate.parse("translate only the bottom")!!.lang); assertEquals("2", Translate.parse("translate the bottom third of the screen")!!.lang)
        assertEquals("3", Translate.parse("translate the top half")!!.lang); assertEquals("0", Translate.parse("translate the whole screen")!!.lang)
        assertEquals("1", Translate.parse("ترجم الجزء السفلي")!!.lang); assertEquals("3", Translate.parse("ترجم بس فوق من الشاشة")!!.lang); assertEquals("0", Translate.parse("ترجم كل الشاشة")!!.lang)
        assertEquals(Translate.Mode.ON, Translate.parse("translate the screen")!!.mode)
    }
}
