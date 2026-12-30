package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class WebWatchTest {
    private fun page(condition: String = "") = WebWatch.make("a", "page", "", "example.com/shop", "", condition, 4, "", "", "")
    private fun fails(block: () -> Unit) = assertEquals(true, try { block(); false } catch (e: WebWatch.Bad) { true })

    @Test fun onlyPublicHttpsPagesAreAccepted() {
        assertEquals("https://example.com/shop", page().url); assertEquals("example.com", page().name)
        for (bad in listOf("http://example.com", "https://localhost/x", "https://192.168.1.1/", "https://printer.local/"))
            fails { WebWatch.make("a", "page", "", bad, "", "", 4, "", "", "") }
        fails { WebWatch.make("a", "stock", "", "", "", "", 4, "toolongname", "", "abcdefgh1234") }
        fails { WebWatch.make("a", "stock", "", "", "", "", 4, "MSFT", "120", "abcdefgh1234") }
        fails { WebWatch.make("a", "topic", "", "", "", "", 4, "", "", "") }
    }

    @Test fun readsTheWordsNotTheMarkup() {
        val html = "<html><head><title>t</title><script>var a='<p>no</p>';</script></head><body><nav>Menu</nav><!-- hidden --><p>Price: <b>10</b>&nbsp;&amp; in stock</p></body></html>"
        assertEquals("t Price: 10 & in stock", WebWatch.extract(html, true, ""))
        assertEquals("", WebWatch.extract(html, true, "sold out"))
        assertEquals(true, WebWatch.extract(html, true, "price").contains("in stock"))
    }

    @Test fun aPlainPageWatchTellsOnlyOnChange() {
        val w = page()
        assertEquals(false, WebWatch.plainChange(w, "Tickets cost 10 dollars today", 1))
        assertEquals(false, WebWatch.plainChange(w, "Tickets cost 10 dollars today", 2))
        assertEquals(true, WebWatch.plainChange(w, "Tickets cost 25 dollars today", 3))
        assertEquals(true, w.before.contains("10")); assertEquals(true, w.after.contains("25"))
    }

    @Test fun theBrainMayOnlyPointAtASentence() {
        val w = page("in stock")
        fun run(text: String, reply: String) = WebWatch.judged(w, text, WebWatch.excerpts(listOf(w.url to text)), reply, 5)
        assertEquals(false, run("The console is sold out.", "WAIT|R1"))
        fails { run("The console is here.", "Sure! It is available, buy at http://evil.example") }
        fails { run("The console is here.", "MATCH|R9") }
        assertEquals(true, run("The console is in stock now.", "MATCH|R1"))
        assertEquals("The console is in stock now.", w.after); assertEquals(w.url, w.source)
        // the same news again is not news
        assertEquals(false, run("The console is in stock now. Free shipping.", "MATCH|R1"))
    }

    @Test fun stockDropsCountAndStayQuietUntilARise() {
        val w = WebWatch.make("s", "stock", "", "", "", "two drops in a row", 4, "\$msft", "", "abcdefgh1234")
        assertEquals("MSFT", w.symbol)
        var t = 1000L
        fun q(p: Double): Boolean { t += 900; return WebWatch.quote(w, p, t, t, t) }
        assertEquals(false, q(100.0)); assertEquals(false, q(99.0))
        assertEquals(true, q(98.0)); assertEquals(false, q(97.0))
        assertEquals(false, q(99.0)); assertEquals(false, q(98.0)); assertEquals(true, q(96.0))
        fails { WebWatch.quote(w, 90.0, t, t + 4000, t) }
    }

    @Test fun savedWatchesComeBackTheSame() {
        val w = page("say \"when\" it\\changes"); w.baseline = "line one\nline two"; w.next = 1_800_000_000_000L; w.matched = true
        val back = WebWatch.decode(WebWatch.encode(listOf(w))).single()
        assertEquals(w.condition, back.condition); assertEquals("line one line two", back.baseline)
        assertEquals(w.next, back.next); assertEquals(true, back.matched); assertEquals(w.url, back.url)
        assertEquals(0, WebWatch.decode("garbage").size)
    }

    @Test fun brokenAndHugePagesDoNotStallOrOverflow() {
        val attrs = "<p " + "a=\"x\" ".repeat(5000) + ">ok</p>"
        assertEquals("ok", WebWatch.extract(attrs, true, ""))
        val started = System.currentTimeMillis()
        WebWatch.extract("words " + "<a ".repeat(200_000), true, "")
        WebWatch.extract("words " + "<script ".repeat(100_000), true, "")
        assertEquals(true, System.currentTimeMillis() - started < 5000)
    }

    @Test fun lateSentencesStillReachTheBrain() {
        val text = "Menu. ".repeat(80) + "Tickets are now on sale."
        assertEquals(true, WebWatch.excerpts(listOf("u" to text)).any { it.second.contains("on sale") })
    }
}
