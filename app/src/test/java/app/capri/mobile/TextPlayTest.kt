package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class TextPlayTest {
    private val risky = Regex("buy|shop|store", RegexOption.IGNORE_CASE)
    private fun w(t: String, x: Float, y: Float, ww: Float = 0.2f) = Word(t, x, y, ww, 0.05f)
    @Test fun optionsFilterAndOrder() {
        val o = TextPlay.options(listOf(w("PLAY", 0.4f, 0.8f), w("Buy gems", 0.4f, 0.5f), w("Score", 0.1f, 0.1f, 0.1f), w("play", 0.4f, 0.2f), w("x", 0.1f, 0.3f)), risky)
        assertEquals(listOf("Score", "PLAY"), o.map { it.label })   // no buying, no duplicate, no 1-letter, top to bottom
    }
    @Test fun parseNumberAndWords() {
        val o = listOf(TextPlay.Option("PLAY", .5f, .5f), TextPlay.Option("Settings", .5f, .9f))
        assertEquals("Settings", TextPlay.parse("2", o).option?.label)
        assertEquals("PLAY", TextPlay.parse("Option 1.", o).option?.label)
        assertEquals(TextPlay.Kind.BACK, TextPlay.parse("back", o).kind)
        assertEquals(TextPlay.Kind.WAIT, TextPlay.parse("I think WAIT", o).kind)
        assertEquals(TextPlay.Kind.DONE, TextPlay.parse("done", o).kind)
        assertEquals("PLAY", TextPlay.parse("press play", o).option?.label)
        assertEquals(TextPlay.Kind.NONE, TextPlay.parse("hmm", o).kind)
        assertEquals(TextPlay.Kind.NONE, TextPlay.parse("7", o).kind)   // out of range
    }
    @Test fun promptListsOptions() {
        val p = TextPlay.prompt("Chess", "menu", listOf(TextPlay.Option("PLAY", 0f, 0f)), "Your last actions: tap", false)
        assertTrue(p.contains("1. PLAY")); assertTrue(p.contains("Game: Chess")); assertTrue(p.contains("last actions"))
        assertTrue(TextPlay.prompt("G", "", emptyList(), "", false).contains("Nothing readable"))
    }
}
