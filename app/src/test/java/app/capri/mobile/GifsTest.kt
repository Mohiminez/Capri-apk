package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GifsTest {
    private fun gif(extra: Int = 0) = "GIF89a".toByteArray() + ByteArray(20 + extra)
    private fun tmp(): File = java.nio.file.Files.createTempDirectory("gifs").toFile()

    @Test fun names() {
        assertEquals("cat dance", Gifs.clean("  cat/dance!! "))
        assertEquals("gif", Gifs.clean("***")); assertEquals("con gif", Gifs.clean("con"))
        assertEquals(Gifs.LONGEST, Gifs.clean("x".repeat(90)).length)
        assertEquals("cat 2", Gifs.unique(listOf("cat"), "cat")); assertEquals("cat 3", Gifs.unique(listOf("Cat", "cat 2"), "cat"))
    }

    @Test fun checks() {
        assertNull(Gifs.check(gif(), "a.gif"))
        assertEquals("a.png isn't a GIF.", Gifs.check("PNG....".toByteArray() + ByteArray(30), "a.png"))
        assertEquals("big.gif is over 8 MB.", Gifs.check(gif(9 * 1024 * 1024), "big.gif"))
        assertEquals("t.gif isn't a GIF.", Gifs.check("GIF89a".toByteArray(), "t.gif"))
    }

    @Test fun shelf() {
        val d = tmp()
        val a = Gifs.save(d, "Cat Dance.gif", gif()); assertEquals("Cat Dance", a.name)
        assertEquals("cat dance 2", Gifs.save(d, "cat dance.GIF", gif()).name)
        assertEquals("x.txt isn't a GIF.", Gifs.save(d, "x.txt", ByteArray(40)).why)
        assertEquals(listOf("Cat Dance", "cat dance 2"), Gifs.names(d))
        assertTrue(Gifs.pathOf(d, "cat dance")!!.exists()); assertNull(Gifs.pathOf(d, "dog"))
        assertTrue(Gifs.remove(d, "cat dance 2")); assertFalse(Gifs.remove(d, "cat dance 2")); assertEquals(listOf("Cat Dance"), Gifs.names(d))
        d.deleteRecursively()
    }

    @Test fun limit() {
        val d = tmp()
        for (i in 1..Gifs.MOST) assertEquals(null, Gifs.save(d, "g$i.gif", gif()).why)
        assertTrue(Gifs.save(d, "more.gif", gif()).why!!.contains("60")); d.deleteRecursively()
    }

    @Test fun choosing() {
        val n = listOf("cat dance", "facepalm", "wow")
        assertEquals("wow", Gifs.choose(n, "", { 2 })); assertEquals("facepalm", Gifs.choose(n, "random", { 1 }))
        assertEquals("facepalm", Gifs.choose(n, "FACEPALM", { 0 })); assertEquals("cat dance", Gifs.choose(n, "cat", { 0 }))
        assertNull(Gifs.choose(n, "dog", { 0 })); assertNull(Gifs.choose(emptyList(), "", { 0 }))
        assertEquals("cat dance", Gifs.choose(n, "عشوائي", { 0 }))
    }

    @Test fun asks() {
        assertEquals("", Gifs.parse("send me a gif")); assertEquals("", Gifs.parse("Capri, send a random gif!")); assertEquals("", Gifs.parse("gif please"))
        assertEquals("cat dance", Gifs.parse("send the cat dance gif")); assertEquals("cats", Gifs.parse("show me a gif of cats"))
        assertEquals("", Gifs.parse("ارسل جيف")); assertEquals("قطة", Gifs.parse("وريني جيف قطة"))
        assertNull(Gifs.parse("what is a gif")); assertNull(Gifs.parse("send a message")); assertNull(Gifs.parse("how do I make a gif of my screen"))
    }

    @Test fun restAndPrompt() {
        assertTrue(Gifs.hold(10_000, 0)); assertFalse(Gifs.hold(46_000, 0))
        assertEquals("", Gifs.promptLine(emptyList())); assertTrue(Gifs.promptLine(listOf("wow", "cat")).contains("[[gif:name]]"))
    }
}
