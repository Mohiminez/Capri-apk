package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class VoicePresetTest {
    @Test fun allPresetsUseSameKeysInRange() {
        for (p in VoicePreset.all) {
            assertEquals(p.key, VoicePreset.keys, p.values.keys)
            assertTrue(p.values["ttsSpeed"]!! in 60..160); assertTrue(p.values["ttsPitch"]!! in 60..160)
            for (k in listOf("voiceLayers", "voiceRobot", "voiceGlitch")) assertTrue(p.values[k]!! in 0..100)
        }
    }
    @Test fun matching() {
        assertEquals("night", VoicePreset.matching(VoicePreset.byKey("night")!!.values)?.key)
        assertNull(VoicePreset.matching(mapOf("ttsSpeed" to 77)))
        assertNull(VoicePreset.byKey("nope"))
    }
}
