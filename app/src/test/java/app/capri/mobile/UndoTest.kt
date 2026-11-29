package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoTest {
    @Test fun phrases() {
        for (s in listOf("undo", "Undo that", "put it back.", "hey capri undo", "تراجع", "رجعها زي ما كانت", "الغي آخر شي")) assertTrue(s, Undo.ask(s))
        for (s in listOf("undo the whole project and rewrite it", "open undo", "what is undo", "back", "")) assertFalse(s, Undo.ask(s))
    }

    @Test fun lastInFirstOut() {
        var s = ""
        s = Undo.record(s, 1000, "volume", "30"); s = Undo.record(s, 2000, "flash", "off")
        val (a, r1) = Undo.take(s, 3000)
        assertEquals("flash", a!!.tool); assertEquals("off", a.arg)
        val (b, r2) = Undo.take(r1, 3000)
        assertEquals("volume", b!!.tool); assertEquals("30", b.arg)
        assertNull(Undo.take(r2, 3000).first)
    }

    @Test fun oldEntriesAreForgotten() {
        val s = Undo.record("", 0, "volume", "30")
        assertNull(Undo.take(s, Undo.KEEP_MS + 1).first)
        assertEquals("volume", Undo.take(s, Undo.KEEP_MS).first!!.tool)
    }

    @Test fun keepsOnlyTheLastFive() {
        var s = ""
        for (i in 1..8) s = Undo.record(s, i * 10L, "volume", "" + i)
        assertEquals(5, s.split("\n").size)
        assertEquals("8", Undo.take(s, 100).first!!.arg)
    }

    @Test fun oddTextCannotBreakTheFormat() {
        val s = Undo.record("", 5, "volume", "a|b\nc")
        assertEquals("a/b c", Undo.take(s, 6).first!!.arg)
    }
}
