package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class TranslateTest {
    private fun m(s: String) = Translate.parse(s)?.mode
    @Test fun startsEnglish() {
        assertEquals(Translate.Mode.ON, m("translate")); assertEquals(Translate.Mode.ON, m("Translate my screen")); assertEquals(Translate.Mode.ON, m("auto translate the game"))
        assertEquals("Arabic", Translate.parse("translate the game to Arabic")!!.lang); assertEquals("French", Translate.parse("translate this game into french")!!.lang)
        assertNull(Translate.parse("translate")!!.lang)
    }
    @Test fun startsArabic() {
        assertEquals(Translate.Mode.ON, m("ترجم")); assertEquals(Translate.Mode.ON, m("ترجملي اللعبة")); assertEquals(Translate.Mode.ON, m("ترجم لي الشاشة تلقائيا"))
        assertEquals("English", Translate.parse("ترجم اللعبة للانجليزي")!!.lang); assertEquals("Arabic", Translate.parse("ترجم الشاشة بالعربي")!!.lang)
        assertEquals(Translate.Mode.ON, m("شغل الترجمة التلقائية".replace("التلقائية", "")))
    }
    @Test fun onceAndStop() {
        assertEquals(Translate.Mode.ONCE, m("translate the screen once")); assertEquals(Translate.Mode.ONCE, m("ترجم الشاشة الحين"))
        assertEquals(Translate.Mode.OFF, m("stop translating")); assertEquals(Translate.Mode.OFF, m("وقف الترجمة")); assertEquals(Translate.Mode.OFF, m("بس ترجمة"))
    }
    @Test fun ordinaryTranslationsGoToTheBrain() {
        assertNull(m("translate hello to French")); assertNull(m("translate how are you into spanish please now")); assertNull(m("ترجم لي كلمة apple")); assertNull(m("what does translate mean"))
    }
    @Test fun freshOnlyNewStoryLines() {
        val seen = HashSet<String>()
        val a = Translate.fresh(seen, listOf("Mira: I thought you were gone.", "OK", "12", "Start", "100 coins", "The door creaked open."))
        assertEquals(listOf("Mira: I thought you were gone.", "100 coins", "The door creaked open."), a)
        val b = Translate.fresh(seen, listOf("mira: i thought you were gone!", "The door creaked open.", "Where were you?"))
        assertEquals(listOf("Where were you?"), b)
    }
    @Test fun joinCutsOnLines() { assertEquals("aaaa\nbbbb", Translate.joinForAsk(listOf("aaaa", "bbbb", "cccc"), 11)) }
    @Test fun cleanTidies() {
        assertNull(Translate.clean("NOTHING")); assertNull(Translate.clean("  ")); assertNull(Translate.clean(null))
        assertEquals("ميرا: كنت أظن أنك رحلت.\nانفتح الباب بصرير.", Translate.clean("**ميرا:** كنت أظن أنك رحلت.\n- انفتح الباب بصرير. [[along:on]]"))
        assertEquals(6, Translate.clean((1..20).joinToString("\n") { "line $it" })!!.lines().size)
    }
    @Test fun promptMentionsTargetAndRules() {
        val p = Translate.prompt("Hi there friend", "Arabic", false)
        assertTrue(p.contains("Arabic") && p.contains("NOTHING") && p.contains("Hi there friend"))
        assertFalse(Translate.prompt("", "Arabic", true).contains("New text"))
    }

    @Test fun autoCommands() {
        assertEquals(Translate.Mode.AUTO_ADD, m("always translate this game")); assertEquals(Translate.Mode.AUTO_ADD, m("translate this app automatically"))
        assertEquals(Translate.Mode.AUTO_ADD, m("ترجم هذي اللعبة دايما")); assertEquals(Translate.Mode.AUTO_ADD, m("ترجم هذي اللعبة تلقائي"))
        assertEquals(Translate.Mode.AUTO_REMOVE, m("stop always translating this game")); assertEquals(Translate.Mode.AUTO_REMOVE, m("لا تترجم هذي اللعبة تلقائي"))
        assertEquals(Translate.Mode.ON, m("translate this game")); assertEquals(Translate.Mode.ON, m("ترجم اللعبة"))
    }
    @Test fun contextKeepsNamesAndFlow() {
        val c = Translate.Context(keepLines = 3)
        c.add("Mira: Where were you?\nThe door creaked."); c.add("Kai: Out.\n> Follow him"); c.add("Mira: Fine.")
        assertEquals(3, c.size); assertEquals("Kai, Mira", c.names()); assertTrue(c.lines().contains("Kai: Out."))
        c.clear(); assertEquals("", c.names())
        assertNull(Translate.speaker("The door creaked: loudly now")); assertEquals("Mira", Translate.speaker("Mira: hi")); assertNull(Translate.speaker("> Go: now"))
    }
    @Test fun promptCarriesContextAndBilingual() {
        val p = Translate.prompt("Hello there friend", "Arabic", false, "- Mira: Hi", "Mira, Kai", true)
        assertTrue(p.contains("Mira, Kai") && p.contains("- Mira: Hi") && p.contains("[original]") && p.contains("do NOT translate it again"))
        assertFalse(Translate.prompt("Hello there friend", "Arabic", false).contains("[original]"))
    }
    @Test fun historyKeepsThree() { val h = Translate.History(3); h.add("a"); h.add("b"); h.add("c"); assertEquals(listOf("b", "c", "d"), h.add("d")) }
    @Test fun autoAppsList() {
        var s = ""; s = Translate.addApp(s, "com.x.game"); s = Translate.addApp(s, "com.y.novel"); s = Translate.addApp(s, "com.x.game")
        assertEquals(listOf("com.x.game", "com.y.novel"), Translate.autoApps(s)); assertEquals("com.y.novel", Translate.removeApp(s, "com.x.game"))
        assertTrue(Translate.neverAuto("com.android.systemui", "app.capri.mobile")); assertTrue(Translate.neverAuto("app.capri.mobile", "app.capri.mobile")); assertFalse(Translate.neverAuto("com.x.game", "app.capri.mobile"))
    }
}
