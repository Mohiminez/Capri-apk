package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateBoxTest {
    @Test fun roundTrip() {
        val s = PrivateBox.seal("correct horse", listOf("my wifi is at the shop", "سر البيت 1234 ما أقوله"))
        assertEquals(listOf("my wifi is at the shop", "سر البيت 1234 ما أقوله"), PrivateBox.open("correct horse", s))
    }
    @Test fun wrongPasswordOrDamageFails() {
        val s = PrivateBox.seal("correct horse", listOf("secret"))
        assertNull(PrivateBox.open("wrong horse!", s))
        val bad = s.dropLast(2) + (if (s.endsWith("00")) "11" else "00")
        assertNull(PrivateBox.open("correct horse", bad))
        assertNull(PrivateBox.open("correct horse", "garbage"))
    }
    @Test fun nothingReadableInTheFile() {
        val s = PrivateBox.seal("correct horse", listOf("topsecretword"))
        assertFalse(s.contains("topsecretword")); assertNotNull(PrivateBox.open("correct horse", s))
    }
    @Test fun twoSealsDiffer() { assertFalse(PrivateBox.seal("correct horse", listOf("a")) == PrivateBox.seal("correct horse", listOf("a"))) }
    @Test fun passwordAndLimits() {
        assertFalse(PrivateBox.passwordOk("short")); assertTrue(PrivateBox.passwordOk("longenough"))
        val many = List(300) { "n$it" }
        assertEquals(PrivateBox.MAX_NOTES, PrivateBox.open("longenough", PrivateBox.seal("longenough", many))!!.size)
        assertEquals(PrivateBox.MAX_NOTE, PrivateBox.open("longenough", PrivateBox.seal("longenough", listOf("x".repeat(2000))))!![0].length)
    }
}
