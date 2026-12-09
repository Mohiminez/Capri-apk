package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CharactersTest {
    private class Mem : Characters.Store {
        val m = HashMap<String, String>()
        override fun get(key: String) = m[key] ?: ""
        override fun put(key: String, value: String) { m[key] = value }
    }
    @Test fun eachCharacterKeepsItsOwnData() {
        val s = Mem(); s.put("history", "[capri]"); s.put("chatLog", "hello capri"); s.put("notes", "- likes tea")
        Characters.switchTo(s, "", "johnny")
        assertEquals("", s.get("history")); assertEquals("", s.get("notes")); assertEquals("johnny", s.get("companion"))
        s.put("notes", "- hates mornings"); s.put("chatLog", "hi johnny")
        Characters.switchTo(s, "johnny", "")
        assertEquals("- likes tea", s.get("notes")); assertEquals("hello capri", s.get("chatLog")); assertEquals("", s.get("companion"))
        Characters.switchTo(s, "", "johnny")
        assertEquals("- hates mornings", s.get("notes")); assertEquals("hi johnny", s.get("chatLog"))
    }
    @Test fun eachCharacterKeepsItsOwnLook() {
        val s = Mem(); s.put("skinsOn", "neon"); s.put("lookOn", "1")
        Characters.switchTo(s, "", "other")
        assertEquals("", s.get("skinsOn")); assertEquals("", s.get("lookOn"))
        s.put("skinsOn", "gold")
        Characters.switchTo(s, "other", "")
        assertEquals("neon", s.get("skinsOn")); assertEquals("1", s.get("lookOn"))
        Characters.switchTo(s, "", "other"); assertEquals("gold", s.get("skinsOn"))
    }
    @Test fun sameCharacterChangesNothing() {
        val s = Mem(); s.put("notes", "x"); Characters.switchTo(s, "johnny", "johnny")
        assertEquals("x", s.get("notes")); assertTrue(s.m.keys.none { it.startsWith("char:") })
    }
    @Test fun builtInJohnnyIsValid() {
        val json = Companions.json("Johnny", listOf("Johnny", "Silverhand"), Characters.JOHNNY_GREETINGS, 0, 0.95)
        val p = Companions.parse(json, Characters.JOHNNY_TEXT.replace("{name}", "Johnny"))
        assertEquals("johnny", p.id)
        assertTrue(p.personality.length < Companions.MAX_PERSONALITY)
        assertTrue(p.wake.any { it == "Silverhand" })
    }
}
