package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenInkTest {
    private fun draw(s: String) = (ScreenInk.parseAsk(s) as? ScreenInk.Ask.Draw)

    @Test fun asks() {
        assertEquals("cat", draw("draw me a cat")!!.what); assertEquals("a house", draw("Capri, draw a house!")!!.what.let { "a $it" })
        assertEquals("the words \"hi\"", draw("write hi on my screen")!!.what)
        assertEquals("", draw("draw")!!.what); assertEquals("", draw("draw me")!!.what)
        assertEquals("قطة", draw("ارسمي لي قطة")!!.what)
        assertTrue(draw("draw a diagram of how rain forms")!!.diagram); assertTrue(!draw("draw a dog")!!.diagram)
        assertTrue(ScreenInk.parseAsk("clear your drawing") === ScreenInk.Ask.Clear); assertTrue(ScreenInk.parseAsk("امسحي الرسمة") === ScreenInk.Ask.Clear)
        assertNull(ScreenInk.parseAsk("draw a conclusion")); assertNull(ScreenInk.parseAsk("what is the weather")); assertNull(ScreenInk.parseAsk("draw attention to it"))
    }

    @Test fun parsing() {
        val s = ScreenInk.parse("```\ncircle 30 30 70 70; line 10 10 90 10\narrow 50 50 60 60\npath 10 10 20 30 30 10\ntext 40 90 Hello there\n```")
        assertEquals(listOf("circle", "line", "arrow", "path", "text"), s.map { it.kind })
        assertEquals("Hello there", s[4].text); assertEquals(3, s[3].xs.size); assertEquals(40f, s[4].xs[0], 0f); assertEquals(90f, s[4].ys[0], 0f)
    }

    @Test fun badLinesAreDropped() {
        assertEquals(0, ScreenInk.parse("circle 10 10 10 40; line 1 2 3; box 0 0 200 50; path 1 2 3; hello; text 5 5; rect 5 5 5 5").size)
        assertEquals(0, ScreenInk.parse(null).size); assertEquals(0, ScreenInk.parse("").size)
        assertEquals("box", ScreenInk.parse("[\"rect 10.5, 20.5, 60, 70\"]").single().kind)
        assertEquals(ScreenInk.MAX_SHAPES, ScreenInk.parse((1..200).joinToString(";") { "line 1 1 2 2" }).size)
        assertEquals(ScreenInk.MAX_TEXT, ScreenInk.parse("text 5 5 " + "w".repeat(100)).single().text!!.length)
    }

    @Test fun promptAndScale() {
        assertTrue(ScreenInk.prompt("a cat", false, false).contains("ONLY shape lines")); assertTrue(ScreenInk.prompt("rain", true, true).contains("diagram"))
        assertEquals(540f, ScreenInk.px(50f, 1080), 0f)
    }
}
