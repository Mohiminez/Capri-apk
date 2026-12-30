package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZipsTest {
    @Test fun cappedReadingCutsOrRefuses() {
        val big = ByteArray(100_000) { 7 }
        assertEquals(1000, Zips.readCapped(big.inputStream(), 1000).size)
        assertEquals(100_000, Zips.readCapped(big.inputStream(), 100_000, true).size)
        assertTrue(try { Zips.readCapped(big.inputStream(), 99_999, true); false } catch (e: java.io.IOException) { true })
    }

    @Test fun aVeryLongGlossaryLineIsSkipped() {
        val t = System.currentTimeMillis()
        assertEquals(1, Glossary.parse(" ".repeat(20000) + "\nsword = سيف").size)
        assertTrue(System.currentTimeMillis() - t < 800)
    }
}
