package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MangaBookTest {
    private fun folder() = File.createTempFile("book", "").also { it.delete(); it.mkdirs(); it.deleteOnExit() }

    @Test fun eachStoryKeepsItsOwnNames() {
        val one = FileBook(folder()); val other = FileBook(folder())
        one.names = Manga.remember(one.names, listOf("Jin" to "جين")); one.cast = "جين = male"; one.note = "rude"
        assertEquals("Jin = جين", one.names); assertEquals("rude", one.note)
        assertEquals("", other.names); assertEquals("", other.cast); assertEquals("", other.earlier)
    }

    @Test fun theTranslatorIsToldAboutTheStory() {
        val about = Manga.about("Tower", "Action", "A boy\nclimbs.")
        val s = Manga.system("Arabic", 0, about, "hero is rude")
        assertTrue(s.contains("Tower | Action | A boy climbs.")); assertTrue(s.contains("hero is rude")); assertTrue(s.contains("Writing Arabic"))
        assertTrue(!Manga.system("English", 0).contains("Writing Arabic"))
    }

    @Test fun theEditorChangesOnlyWhatItAnswered() {
        val a = Manga.Region(0, 0, 10, 10, "Hi", "مرحبا"); val b = Manga.Region(0, 20, 10, 30, "Bye", "باي")
        Manga.review(listOf(a, b), Manga.parseAnswer("{\"items\":[{\"id\":1,\"tr\":\"هلا\"},{\"id\":2,\"tr\":\"\"},{\"id\":9,\"tr\":\"x\"}]}"))
        assertEquals("هلا", a.out); assertEquals("باي", b.out)
    }

    @Test fun placesAreKeptSoAPageCanBeCorrected() {
        val d = folder()
        val r = Manga.Region(1, 2, 30, 40, "A\tB", "ا\nب", "thought").also { it.room = intArrayOf(0, 0, 50, 60) }
        MangaCache.finish(d, "k", listOf(r.text to r.out), listOf(r))
        File(d, "k.jpg").writeText("x")
        assertEquals(listOf("A\tB" to "ا\nب"), MangaCache.lines(d, "k"))
        val back = MangaCache.regions(d, "k")!!.single()
        assertEquals("ا\nب", back.out); assertEquals("thought", back.kind); assertEquals(40, back.b); assertEquals(60, back.room!![3])
        MangaCache.finish(d, "old", listOf("x" to "y"))            // kept before places were saved
        assertNull(MangaCache.regions(d, "old"))
    }

    @Test fun scrollingByItselfKeepsItsSpeedAndNeverJumps() {
        val g = ReaderKit.Glide()
        var moved = 0
        repeat(100) { moved += g.step(5, 2f, 10) }          // one second at level 5 on a 2x screen: 180 pixels
        assertTrue("$moved", moved in 178..180)
        assertTrue(ReaderKit.Glide().step(10, 2f, 60_000) <= 22)
    }

    @Test fun newsAsksTheLongestUnaskedAndSkipsFinishedStories() {
        fun s(id: String, source: String = "web", status: String = "") = Shelf.Series(id, id, source, "r", status = status)
        val turn = MangaNews.turn(listOf(s("a"), s("b"), s("c", status = "completed"), s("d", source = "files")), { mapOf("a" to 5L, "b" to 1L)[it] ?: 0L })
        assertEquals(listOf("b", "a"), turn.map { it.id })
        assertEquals("y  +3\nx  +1", MangaNews.lines(listOf("x" to 1, "y" to 3)))
    }
}
