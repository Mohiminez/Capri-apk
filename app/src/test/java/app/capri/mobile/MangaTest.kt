package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaTest {
    private fun r(l: Int, t: Int, w: Int, h: Int, text: String) = Manga.Region(l, t, l + w, t + h, text)

    @Test fun aLongStripIsCutIntoOverlappingScreens() {
        assertEquals(listOf(0 to 1200), Manga.slices(800, 1200))
        val s = Manga.slices(800, 15000)
        assertTrue(s.size > 8)
        assertEquals(0, s.first().first); assertEquals(15000, s.last().second)
        for (i in 1 until s.size) assertTrue("overlap", s[i].first < s[i - 1].second && s[i].first > s[i - 1].first)
        assertTrue(Manga.slices(0, 10).isEmpty())
    }

    @Test fun closeLinesBecomeOneBubble() {
        val b = Manga.bubbles(listOf(r(100, 100, 200, 30, "I will never"), r(110, 134, 180, 30, "for-"), r(120, 168, 150, 30, "give you"), r(600, 900, 120, 30, "Run!")))
        assertEquals(2, b.size)
        assertEquals("I will never forgive you", b.first { it.t == 100 }.text)
    }

    @Test fun verticalJapaneseColumnsReadRightToLeft() {
        val b = Manga.bubbles(listOf(r(100, 100, 30, 160, "です"), r(140, 100, 30, 160, "元気")))
        assertEquals(1, b.size); assertEquals("元気です", b[0].text)
    }

    @Test fun readingOrderFollowsTheKindOfComic() {
        val two = listOf(r(50, 100, 100, 50, "left"), r(500, 105, 100, 50, "right"), r(50, 600, 100, 50, "below"))
        assertEquals(listOf("right", "left", "below"), Manga.order(two, true).map { it.text })
        assertEquals(listOf("left", "right", "below"), Manga.order(two, false).map { it.text })
        assertTrue(Manga.rightToLeft("ja", two)); assertTrue(!Manga.rightToLeft("ko", two))
    }

    @Test fun theSameBubbleFromTwoSlicesIsKeptOnce() {
        val d = Manga.dedupe(listOf(r(10, 10, 100, 50, "Hel"), r(12, 11, 100, 52, "Hello there"), r(10, 500, 100, 50, "Bye")))
        assertEquals(listOf("Hello there", "Bye"), d.map { it.text })
    }

    @Test fun theAnswerIsReadEvenWhenFencedOrCut() {
        val ok = Manga.parseAnswer("```json\n{\"items\":[{\"id\":1,\"tr\":\"مرحبا\"}],\"names\":{\"Jin\":\"جين\"}}\n```")
        assertEquals(1, ok.items.size); assertEquals(listOf("Jin" to "جين"), ok.names)
        val cut = Manga.parseAnswer("{\"items\":[{\"id\":1,\"tr\":\"a {b}\"},{\"id\":2,\"tr\":\"c\"},{\"id\":3,\"tr\":\"unfin")
        assertEquals(2, cut.items.size)
        assertTrue(Manga.parseAnswer("sorry, no").items.isEmpty())
    }

    @Test fun answersLandOnTheirBubbles() {
        val regions = listOf(r(10, 10, 100, 40, "HELLO"), r(10, 100, 100, 40, "scan site"))
        val a = Manga.parseAnswer("{\"items\":[{\"id\":1,\"orig\":\"HELLO\",\"tr\":\"أهلا\",\"type\":\"speech\"},{\"id\":2,\"tr\":\"\",\"type\":\"skip\"}," +
            "{\"id\":0,\"tr\":\"بوم\",\"type\":\"sfx\",\"box_2d\":[500,100,600,400]},{\"id\":0,\"tr\":\"كبير\",\"box_2d\":[0,0,1000,1000]},{\"id\":9,\"tr\":\"x\"}]}")
        val out = Manga.apply(regions, a, 1000, 2000)
        assertEquals(listOf("أهلا", "بوم"), out.map { it.out })
        assertEquals(100, out[1].l); assertEquals(1000, out[1].t); assertEquals(400, out[1].r)
    }

    @Test fun namesStayTheSameAcrossPages() {
        val m = Manga.remember("", listOf("Jin" to "جين"))
        assertEquals(m, Manga.remember(m, listOf("Jin" to "جن")))
        assertTrue(Manga.memoryLine("Jin = چين", m).contains("Jin = چين"))
        assertEquals(2, Manga.remember(m, listOf("A" to "1", "B" to "2"), max = 2).lines().size)
    }

    @Test fun aBubbleIsWipedToItsOwnColour() {
        val w = 120; val h = 120
        val px = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        for (y in 50 until 70) for (x in 40 until 80) if ((x + y) % 3 == 0) px[y * w + x] = 0xFF000000.toInt()
        val c = Cleaner.clean(px, w, h, 40, 50, 80, 70)
        assertTrue(c.flat)
        assertTrue(px.all { it == 0xFFFFFFFF.toInt() })
        assertTrue(c.area[0] <= 40 && c.area[2] >= 80 && c.area[1] <= 50 && c.area[3] >= 70)
    }

    @Test fun textOverArtIsFilledFromAroundIt() {
        val w = 100; val h = 100
        val px = IntArray(w * h) { i -> val v = 80 + (i % w) * 3 / 2; 0xFF000000.toInt() or (v shl 16) or (v shl 8) or v }
        for (y in 45 until 55) for (x in 45 until 55) px[y * w + x] = 0xFFFF0000.toInt()
        val c = Cleaner.clean(px, w, h, 44, 44, 56, 56)
        assertTrue(!c.flat)
        assertTrue(px.none { it == 0xFFFF0000.toInt() })
    }

    @Test fun mangaCommands() {
        for (t in listOf("translate manga", "Translate this manhwa", "open the webtoon translator", "ترجم المانجا", "ترجملي المانهوا", "ترجم لي هاي المانجا", "شغل مترجم المانجا"))
            assertEquals(t, Translate.Mode.MANGA, Translate.parse(t)?.mode)
        for (t in listOf("stop the manga translator", "وقف مترجم المانجا", "سكر زر الترجمة")) assertEquals(t, Translate.Mode.MANGA_OFF, Translate.parse(t)?.mode)
        assertEquals("English", Translate.parse("translate manga to english")?.lang)
        assertNull(Translate.parse("do you read manga"))
        assertEquals(Translate.Mode.ON, Translate.parse("ترجم اللعبة")?.mode)
    }

    @Test fun thePageYouAreOnIsTranslatedFirst() {
        assertEquals(2, Manga.next(listOf(false, false, false, false), 2))
        assertEquals(3, Manga.next(listOf(false, false, true, false), 2))
        assertEquals(1, Manga.next(listOf(false, false, true, true), 2))
        assertEquals(-1, Manga.next(listOf(true, true), 0)); assertEquals(-1, Manga.next(emptyList(), 0))
    }

    @Test fun aStillScreenIsRecognisedAndAScrolledOneIsNot() {
        val a = IntArray(2048) { if (it / 32 % 8 < 2) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val clock = a.copyOf().also { for (i in 0 until 10) it[i] = 0xFF777777.toInt() }
        val scrolled = IntArray(2048) { a[(it + 32 * 3) % 2048] }
        assertTrue(Manga.same(a, clock)); assertTrue(!Manga.same(a, scrolled))
        assertTrue("not sure enough to reuse the old words", !Manga.same(a, clock, 4))
    }

    @Test fun busyIsWaitedForButARefusalIsNot() {
        assertTrue(Manga.transient(429, "")); assertTrue(Manga.transient(503, "")); assertTrue(Manga.transient(null, "Read timed out"))
        assertTrue(!Manga.transient(400, "")); assertTrue(!Manga.transient(null, "the model sent an empty answer"))
    }

    @Test fun genderNotesAreRead() {
        val a = Manga.parseAnswer("{\"items\":[],\"genders\":{\"سارا\":\"Female\",\"x\":\"robot\"}}")
        assertEquals(listOf("سارا" to "female"), a.genders)
    }

    @Test fun wordsStayInsideARoundBubble() {
        val w = 300; val h = 300
        val px = IntArray(w * h) { i ->
            val dx = i % w - 150; val dy = i / w - 150; val d = dx * dx + dy * dy
            if (d < 100 * 100) 0xFFFFFFFF.toInt() else 0xFF202020.toInt()
        }
        val c = Cleaner.clean(px, w, h, 135, 100, 165, 200)          // a tall column of old text
        val a = c.area
        assertTrue("wider than the old column", a[2] - a[0] > 60)
        for (x in listOf(a[0], a[2])) for (y in listOf(a[1], a[3])) assertTrue("corner $x,$y", (x - 150) * (x - 150) + (y - 150) * (y - 150) <= 100 * 100)
    }

    @Test fun translatedPagesAreKeptAndTrimmed() {
        val dir = java.nio.file.Files.createTempDirectory("manga").toFile()
        val source = java.io.File(dir, "src").apply { writeText("page one") }
        val key = MangaCache.key(source, "Arabic")
        assertTrue(key != MangaCache.key(source, "English"))
        assertNull(MangaCache.lines(dir, key))
        MangaCache.picture(dir, key).writeText("jpg")
        MangaCache.finish(dir, key, listOf("a\tb\nc \\n" to "مرحبا"))
        assertEquals(listOf("a\tb\nc \\n" to "مرحبا"), MangaCache.lines(dir, key))
        MangaCache.trim(dir, 0)
        assertNull(MangaCache.lines(dir, key))
        dir.deleteRecursively()
    }
}

class MangaOfflineTest {
    @Test fun comicCapitalsBecomeSentences() {
        assertEquals("I can't forgive you! I never will.", MangaText.prepare("I CAN'T FOR- GIVE YOU!!! I NEVER WILL.", "en"))
        assertEquals("Run, Jinwoo\u2026", MangaText.prepare("RUN, JINWOO....", "en", listOf("Jinwoo")))
        assertEquals("NASA sent it.", MangaText.prepare("NASA sent it.", "en"))
        assertEquals("やめて\u2026", MangaText.prepare("やめて....", "ja"))
    }

    @Test fun thePhoneModelsNumberedAnswerIsRead() {
        val got = MangaText.localParse("Sure:\n1| مرحبا\n2) \"اهرب\"\n9| زيادة\n3 - \n", 3)
        assertEquals(mapOf(0 to "مرحبا", 1 to "اهرب"), got)
        assertEquals(mapOf(0 to "مرحبا"), MangaText.localParse("مرحبا", 1))
        assertTrue(MangaText.localAsk(listOf("a\nb"), "", "").contains("1| a b"))
    }

    @Test fun yourCorrectionsAreRemembered() {
        var fixes = MangaText.addFix("", "Hunter!", "يا صياد")
        fixes = MangaText.addFix(fixes, "HUNTER", "أيها الصياد")
        assertEquals("أيها الصياد", MangaText.fixFor(fixes, "hunter."))
        assertNull(MangaText.fixFor(fixes, "other")); assertNull(MangaText.fixFor(fixes, "..."))
        assertEquals("", MangaText.addFix(fixes, "hunter", ""))
    }

    @Test fun theDetectorsRowsAreCleanedUp() {
        val boxes = listOf(floatArrayOf(0f, 0f, 400f, 300f), floatArrayOf(100f, 100f, 300f, 200f), floatArrayOf(102f, 101f, 298f, 199f), floatArrayOf(5f, 5f, 8f, 8f), floatArrayOf(500f, 500f, 900f, 900f))
        val f = MangaVision.keep(intArrayOf(0, 1, 2, 1, 2), boxes, floatArrayOf(0.9f, 0.8f, 0.6f, 0.9f, 0.1f), 800, 800)
        assertEquals(2, f.size)
        val text = f.first { it.kind == MangaVision.TEXT_IN_BUBBLE }
        val bubble = MangaVision.bubbleOf(text, f)!!
        assertTrue(MangaVision.inside(bubble)[0] > 0)
    }

    @Test fun theJapaneseReadersIdsBecomeText() {
        val vocab = listOf("[PAD]", "[UNK]", "[CLS]", "[SEP]", "[MASK]", "こ", "##ん", "に")
        assertEquals("こんに", MangaVision.decode(listOf(2, 5, 6, 7, 3, 99), vocab))
        assertEquals(1, MangaVision.best(floatArrayOf(0f, 3f, 1f)))
        assertTrue(MangaVision.looping(listOf(1, 2, 9, 9, 9, 9, 9))); assertTrue(!MangaVision.looping(listOf(1, 2, 3, 4, 5)))
    }
}
