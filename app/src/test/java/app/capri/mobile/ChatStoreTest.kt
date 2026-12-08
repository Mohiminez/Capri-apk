package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ChatStoreTest {
    @Test fun roundTripWithAwkwardText() {
        val l = listOf(ChatStore.Msg(true, "hi\nthere\ttab \\ slash", 1000), ChatStore.Msg(false, "مرحبا\n\nسطرين", 2000))
        val back = ChatStore.decode(ChatStore.encode(l))
        assertEquals(2, back.size)
        assertEquals("hi\nthere\ttab \\ slash", back[0].text); assertTrue(back[0].mine)
        assertEquals("مرحبا\n\nسطرين", back[1].text); assertFalse(back[1].mine); assertEquals(2000L, back[1].at)
    }
    @Test fun skipsBrokenLines() {
        val raw = "junk\nme\tx\thello\nbob\t5\thi\nher\t7\tok"
        val d = ChatStore.decode(raw)
        assertEquals(1, d.size); assertEquals("ok", d[0].text)
        assertTrue(ChatStore.decode("").isEmpty())
    }
    @Test fun keepsOnlyTheLast200() {
        var l = emptyList<ChatStore.Msg>()
        for (i in 1..250) l = ChatStore.add(l, ChatStore.Msg(i % 2 == 0, "m$i", i.toLong()))
        assertEquals(200, l.size); assertEquals("m51", l.first().text); assertEquals("m250", l.last().text)
        assertEquals(200, ChatStore.decode(ChatStore.encode(l)).size)
    }
    @Test fun days() {
        val day = 86_400_000L
        assertTrue(ChatStore.newDay(null, 5))
        assertFalse(ChatStore.newDay(day * 3 + 100, day * 3 + 5000))
        assertTrue(ChatStore.newDay(day * 3 + 100, day * 4 + 1))
        assertEquals("Today", ChatStore.dayLabel(day * 9 + 5, day * 9 + 99, false))
        assertEquals("Yesterday", ChatStore.dayLabel(day * 8, day * 9, false))
        assertEquals("اليوم", ChatStore.dayLabel(day * 9, day * 9, true))
    }
    @Test fun exportReadable() {
        assertEquals("Me: a\n\nCapri: b", ChatStore.export(listOf(ChatStore.Msg(true, "a", 1), ChatStore.Msg(false, "b", 2)), false))
    }
}
