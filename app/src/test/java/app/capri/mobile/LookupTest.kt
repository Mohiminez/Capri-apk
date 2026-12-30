package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class LookupTest {
    @Test fun picks() {
        val json = """{"batchcomplete":true,"query":{"pages":[
            {"pageid":2,"title":"Other","index":2,"thumbnail":{"source":"https://upload.wikimedia.org/a.jpg"}},
            {"pageid":1,"title":"Dwayne Johnson","index":1,"extract":"American actor, known as The Rock.","thumbnail":{"source":"https://upload.wikimedia.org/r.jpg","width":800}}]}}"""
        val f = Lookup.parse(json, "en")!!
        assertEquals("Dwayne Johnson", f.title); assertEquals("https://upload.wikimedia.org/r.jpg", f.image)
        assertEquals("https://en.wikipedia.org/wiki/Dwayne_Johnson", f.page)
        assertTrue(Lookup.result(f, "the rock").contains("Dwayne Johnson"))
    }
    @Test fun noPictureAndBad() {
        val f = Lookup.parse("""{"query":{"pages":[{"title":"X","index":1,"thumbnail":{"source":"https://evil.com/x.jpg"}}]}}""", "ar")!!
        assertEquals("", f.image)
        assertNull(Lookup.parse("""{"batchcomplete":true}""", "en")); assertNull(Lookup.parse("oops", "en"))
        assertFalse(Lookup.imageAllowed("http://upload.wikimedia.org/x")); assertFalse(Lookup.imageAllowed("https://upload.wikimedia.org.evil.com/x"))
    }
    @Test fun tags() {
        assertEquals("pic", Lookup.first("sure [[pic:The Rock]]")?.name)
        assertNull(Lookup.first("ok [[open:YouTube]]"))
        assertEquals("", Actions.strip("[[pic:x]]"))
    }
    @Test fun unsure() {
        assertTrue(Lookup.shouldSearch("who is Rebecca from Edgerunners?", "I don't know who that is."))
        assertTrue(Lookup.shouldSearch("منو هو ذا روك", "والله ما أعرف منو هذا"))
        assertTrue(Lookup.shouldSearch("tell me about the Kiroshi optics", "Never heard of it, choom."))
        assertFalse(Lookup.shouldSearch("who is The Rock?", "That's Dwayne Johnson."))
        assertFalse(Lookup.shouldSearch("what's my name?", "I don't know that."))
        assertFalse(Lookup.shouldSearch("وش اسمي؟", "ما أعرف وش اسمك"))
        assertFalse(Lookup.shouldSearch("i am bored", "I don't know what to tell you."))
        assertFalse(Lookup.shouldSearch("who is that?", "I don't know who. [[web:x]]"))
    }
}
