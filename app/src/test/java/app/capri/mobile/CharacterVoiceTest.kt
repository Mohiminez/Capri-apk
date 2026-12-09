package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class CharacterVoiceTest {
    private class Mem : Characters.Store, Characters.Live {
        val m = HashMap<String, String>(); val v = HashMap<String, String>()
        override fun get(key: String) = m[key] ?: ""
        override fun put(key: String, value: String) { m[key] = value }
        override fun read(k: String) = v[k]
        override fun write(k: String, v: String?) { if (v == null) this.v.remove(k) else this.v[k] = v }
    }

    @Test fun johnnyGetsHisOwnStartingVoiceAndCapriKeepsHers() {
        val s = Mem(); s.v["ttsPitch"] = "108"; s.v["voiceName"] = "Aoede"; s.v["ttsSpeed"] = "104"
        Characters.switchVoice(s, s, "", "johnny", Characters.voiceDefaults("johnny", emptyList()))
        assertEquals("82", s.v["ttsPitch"]); assertEquals("94", s.v["ttsSpeed"])
        assertNull(s.v["voiceName"])   // Capri's cloud voice does not leak into him
        s.v["ttsPitch"] = "70"          // he is tuned lower still
        Characters.switchVoice(s, s, "johnny", "", null)
        assertEquals("108", s.v["ttsPitch"]); assertEquals("Aoede", s.v["voiceName"]); assertEquals("104", s.v["ttsSpeed"])
        Characters.switchVoice(s, s, "", "johnny", Characters.voiceDefaults("johnny", emptyList()))
        assertEquals("70", s.v["ttsPitch"]); assertNull(s.v["voiceName"])
    }
    @Test fun anotherPackWithoutAStartingVoiceKeepsTheCurrentOne() {
        val s = Mem(); s.v["ttsPitch"] = "110"
        Characters.switchVoice(s, s, "", "some-pack", null)
        assertEquals("110", s.v["ttsPitch"])
    }
    @Test fun sameCharacterChangesNothing() {
        val s = Mem(); s.v["ttsPitch"] = "110"
        Characters.switchVoice(s, s, "", "capri", Characters.voiceDefaults("johnny", emptyList()))
        assertEquals("110", s.v["ttsPitch"]); assertTrue(s.m.isEmpty())
    }
    @Test fun maleKokoroVoiceChosenFromWhatIsDownloaded() {
        assertEquals("am_fenrir", Characters.voiceDefaults("johnny", listOf("af_heart", "am_fenrir"))!!["kokoroVoice"])
        assertNull(Characters.voiceDefaults("johnny", listOf("af_heart"))!!["kokoroVoice"])
        assertEquals("am_michael", Characters.voiceDefaults("johnny", emptyList())!!["kokoroVoice"])
    }
    @Test fun onlyJohnnyHasADefaultVoice() = assertNull(Characters.voiceDefaults("capri", emptyList()))
    @Test fun voiceKeysAreSeparatePerCharacter() = assertNotEquals(Characters.vkey("johnny", "ttsPitch"), Characters.vkey("", "ttsPitch"))
}

class CharacterLookTest {
    private class Mem : Characters.Store, Characters.Live {
        val m = HashMap<String, String>(); val v = HashMap<String, String>()
        override fun get(key: String) = m[key] ?: ""
        override fun put(key: String, value: String) { m[key] = value }
        override fun read(k: String) = v[k]
        override fun write(k: String, v: String?) { if (v == null) this.v.remove(k) else this.v[k] = v }
    }
    @Test fun johnnyGetsHisColoursAndCapriGetsHersBack() {
        val s = Mem(); s.v["col_hair"] = "#FF5FB8"
        Characters.switchLook(s, s, "", "johnny", Characters.lookDefaults("johnny"))
        assertEquals("#F2F2F2", s.v["col_hair"]); assertEquals("#0A0A0F", s.v["col_body"])
        Characters.switchLook(s, s, "johnny", "", null)
        assertEquals("#FF5FB8", s.v["col_hair"]); assertNull(s.v["col_body"])
    }
    @Test fun originalLooksStayOriginal() {
        val s = Mem()
        Characters.switchLook(s, s, "", "johnny", Characters.lookDefaults("johnny"))
        Characters.switchLook(s, s, "johnny", "", null)
        assertTrue(s.v.keys.none { it.startsWith("col_") })
    }
    @Test fun colourSlotsMatchTheRecolorSlots() = assertEquals(listOf("hair", "accent", "eyes", "edges", "body").map { "col_$it" }, Characters.LOOK_KEYS)
    @Test fun allJohnnyColoursAreHex() = Characters.lookDefaults("johnny")!!.values.forEach { assertTrue(Regex("#[0-9A-Fa-f]{6}").matches(it)) }
    @Test fun otherCharactersHaveNoDefaultLook() = assertNull(Characters.lookDefaults("capri"))
}
