package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenGuardShizukuTest {
    private fun flat(c: Int) = IntArray(64 * 128) { c }

    @Test fun blackIsBlankDarkThemeIsNot() {
        assertTrue(ScreenGuard.isBlank(flat(0xFF000000.toInt()), 64, 128))
        assertFalse(ScreenGuard.isBlank(flat(0xFF121212.toInt()), 64, 128))
        val oneButton = flat(0xFF000000.toInt()).also { for (i in 0 until 400) it[i * 20] = 0xFFFFFFFF.toInt() }
        assertFalse(ScreenGuard.isBlank(oneButton, 64, 128))
        assertFalse(ScreenGuard.isBlank(IntArray(0), 0, 0))
    }

    @Test fun piecesAreTidied() {
        val p = ScreenGuard.clean(listOf(ScreenGuard.Piece("  Hi \n there ", 0, 0, 10, 10), ScreenGuard.Piece("Hi there", 0, 0, 10, 10),
            ScreenGuard.Piece("off", 500, 0, 600, 10), ScreenGuard.Piece(" ", 0, 0, 5, 5)), 100, 100)
        assertEquals(listOf("Hi there"), p.map { it.text })
    }

    @Test fun everyCommandHasASafeShape() {
        val perms = listOf("RECORD_AUDIO", "POST_NOTIFICATIONS", "CAMERA", "SEND_SMS").map { "android.permission.$it" }
        val s = ShizukuPlan.steps("app.capri.mobile", 34, perms, "app.capri.mobile.CapriNotifListener")
        assertTrue(s.size >= 8)
        assertTrue(s.all { ShizukuPlan.safe(it.cmd) })
        assertFalse(s.any { it.cmd.contains("SEND_SMS") })
        assertFalse(ShizukuPlan.steps("app.capri.mobile", 29, perms, "a.b").any { it.cmd.contains("POST_NOTIFICATIONS") || it.cmd.contains("RESTRICTED") })
    }

    @Test fun nothingCanBeSmuggledIn() {
        assertTrue(ShizukuPlan.steps("a.b; rm -rf /", 34, emptyList(), "x.y").isEmpty())
        assertFalse(ShizukuPlan.safe("pm grant a.b android.permission.CAMERA; reboot"))
        assertFalse(ShizukuPlan.safe("rm -rf /sdcard"))
    }
}
