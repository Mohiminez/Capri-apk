package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class SafeModeTest {
    @Test fun threshold() { assertFalse(SafeMode.needed(2)); assertTrue(SafeMode.needed(3)) }
    @Test fun keepsKeysAndChoices() {
        for (k in listOf("k0", "k14", "u3", "m7", "provider", "lang", "hfToken", "voiceSecret", "localModel", "firstRunDone", "nick")) assertTrue(k, SafeMode.keep(k))
        for (k in listOf("tone", "charm", "gameMode", "kokoroHd", "key2x", "mixer")) assertFalse(k, SafeMode.keep(k) && k != "key2x")
    }
    @Test fun resetListAndBackup() {
        val r = SafeMode.toReset(listOf("k0", "tone", "theme", "provider"))
        assertEquals(listOf("tone", "theme"), r)
        val b = SafeMode.backupText(mapOf("tone" to 3, "k0" to "SECRET", "voiceKey" to "x", "theme" to "dark\nx"))
        assertEquals("theme=dark x\ntone=3", b)
    }
}
