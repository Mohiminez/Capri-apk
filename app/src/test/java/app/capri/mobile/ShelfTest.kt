package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfTest {
    private fun c(id: String, n: Double, read: Boolean = false, opened: Long = 0) = Shelf.Chapter(id, "", n, "r$id", read = read, opened = opened)

    @Test fun fileNamesGiveTitleAndChapter() {
        assertEquals("Solo Leveling" to 12.0, Shelf.parseName("Solo Leveling - Chapter 012.cbz"))
        assertEquals("Tower of God" to 5.5, Shelf.parseName("[grp] Tower_of_God ch.5.5.zip"))
        assertEquals("One Piece" to 1100.0, Shelf.parseName("One Piece 1100.cbz"))
        assertEquals("نار" to 3.0, Shelf.parseName("نار الفصل 3.pdf"))
        assertEquals(-1.0, Shelf.parseName("Monster.cbz").second, 0.0)
        assertEquals("12", Shelf.label(12.0)); assertEquals("5.5", Shelf.label(5.5)); assertEquals("", Shelf.label(-1.0))
    }

    @Test fun continueGoesWhereYouStopped() {
        val s = Shelf.Series("s1", "t", "files", "", chapters = arrayListOf(c("b", 2.0), c("a", 1.0), c("c", 3.0)))
        assertEquals("a", Shelf.resume(s)!!.id)
        s.chapters[1].read = true; s.chapters[1].opened = 5
        assertEquals("b", Shelf.resume(s)!!.id)
        s.chapters[0].opened = 9
        assertEquals("b", Shelf.resume(s)!!.id)
        assertEquals("c", Shelf.step(s, "b", 1)!!.id); assertNull(Shelf.step(s, "c", 1))
    }

    @Test fun newChaptersAreAddedOnce() {
        val s = Shelf.Series("s1", "t", "web", "", chapters = arrayListOf(c("a", 1.0)))
        assertEquals(1, Shelf.merge(s, listOf(c("a", 1.0), c("z", 1.0), c("b", 2.0), c("b", 2.0))))
        assertEquals(2, s.chapters.size)
    }

    @Test fun aSeriesSurvivesSaving() {
        val s = Shelf.Series("s1", "A \"b\"\n\\c", "mangadex", "x|en", opened = 1_800_000_000_000L, fresh = 2,
            chapters = arrayListOf(Shelf.Chapter("c1", "اسم", 4.5, "u", at = 3, pages = 20, read = true, translated = true, opened = 7)))
        val b = Shelf.fromJson(Shelf.toJson(s))!!
        assertEquals(s.title, b.title); assertEquals(s.opened, b.opened); assertEquals(2, b.fresh)
        val x = b.chapters.single()
        assertEquals("اسم", x.name); assertEquals(4.5, x.number, 0.0); assertEquals(3, x.at); assertTrue(x.read && x.translated)
        assertNull(Shelf.fromJson("{\"id\":\"../x\"}"))
    }

    @Test fun mangaDexAnswersAreRead() {
        val id = "a1c7c817-4e59-43b7-9365-09675a149a6f"
        val found = MangaSource.parseSearch("""{"data":[{"id":"$id","attributes":{"title":{"en":"Title"}},"relationships":[{"type":"cover_art","attributes":{"fileName":"c.jpg"}}]},{"id":"bad"}]}""")
        assertEquals("Title", found.single().title)
        assertEquals("https://uploads.mangadex.org/covers/$id/c.jpg.512.jpg", found.single().cover)
        val feed = MangaSource.parseFeed("""{"total":2,"data":[{"id":"$id","attributes":{"chapter":"7","title":"T","pages":20,"externalUrl":null},"relationships":[{"type":"scanlation_group","attributes":{"name":"G"}}]},
            {"id":"$id","attributes":{"chapter":"8","pages":0,"externalUrl":"https://x"}}]}""")
        assertEquals("T [G]", feed.single().name); assertEquals(7.0, feed.single().number, 0.0)
        assertEquals(listOf("https://node.example/data/h/1.png"), MangaSource.parsePages("""{"baseUrl":"https://node.example","chapter":{"hash":"h","data":["1.png","../2"]}}"""))
    }

    @Test fun repositoriesHoldDataOnly() {
        val ok = """{"id":"mine","base":"https://c.example/","search":"/s?q={q}","item":".r","chapter":"a.ch","page":".p img"}"""
        val defs = MangaSource.parseRepo("""{"sources":[$ok, {"id":"mangadex","base":"https://x","search":"/","item":"a","chapter":"a","page":"a"},
            {"id":"elsewhere","base":"https://c.example","search":"https://evil.example/{q}","item":"a","chapter":"a","page":"a"}, {"id":"short"}]}""")
        assertEquals("mine", defs.single().id)
        assertEquals("https://c.example/s?q=a+b", MangaSource.searchAddress(defs[0], "a b"))
        // a selector cannot break out of its quotes
        val sneaky = MangaSource.parseRepo("""{"sources":[{"id":"q","base":"https://c.example","search":"/","item":"\");alert(1);(\"","chapter":"a","page":"a"}]}""").single()
        assertTrue(MangaSource.searchJs(sneaky).contains("querySelectorAll(\"\\\");alert(1);(\\\"\")"))
    }

    @Test fun seriesPagesAreRead() {
        val p = MangaSource.parseSeries("""{"title":"S","cover":"https://c/1.jpg","chapters":[{"url":"https://c/chapter-2","name":"Chapter 2"},{"url":"https://c/x/ch-3","name":""},{"url":"javascript:x","name":"4"}]}""") { "c" + it.length }
        assertEquals(listOf(2.0, 3.0), p.chapters.map { it.number })
        assertEquals(listOf("https://c/a.jpg"), MangaSource.parsePageList("""{"pages":["https://c/a.jpg","data:x"]}"""))
    }

    @Test fun theLibraryIsSearchedFilteredAndOrdered() {
        val a = Shelf.Series("a", "Zeta", "files", "", opened = 1, added = 9, category = "x", chapters = arrayListOf(c("1", 1.0, read = true)))
        val b = Shelf.Series("b", "Alpha", "web", "", opened = 2, added = 3, author = "Kim", chapters = arrayListOf(c("1", 1.0), c("2", 2.0)))
        val all = listOf(a, b)
        fun ids(q: String = "", cat: String = "", unread: Boolean = false, sort: String = "read") = Shelf.view(all, q, cat, unread, sort).joinToString("") { it.id }
        assertEquals("ba", ids()); assertEquals("ba", ids(sort = "title")); assertEquals("ab", ids(sort = "added")); assertEquals("ba", ids(sort = "unread"))
        assertEquals("b", ids(q = "kim")); assertEquals("a", ids(q = " ZET ")); assertEquals("a", ids(cat = "x")); assertEquals("b", ids(unread = true))
        assertEquals(listOf("x"), Shelf.categories(all))
    }

    @Test fun updatesAndHistoryAreNewestFirst() {
        val s = Shelf.Series("s", "t", "web", "", chapters = arrayListOf(c("a", 1.0, opened = 5)))
        assertEquals(1, Shelf.merge(s, listOf(c("b", 2.0)), 100))
        assertEquals(1, Shelf.merge(s, listOf(c("z", 3.0)), 200))
        assertEquals(listOf("z", "b"), Shelf.updates(listOf(s)).map { it.second.id })
        val other = Shelf.Series("o", "u", "web", "", chapters = arrayListOf(c("q", 1.0, opened = 9), c("r", 2.0, opened = 7)))
        assertEquals(listOf("q", "a"), Shelf.history(listOf(s, other)).map { it.second.id })
    }

    @Test fun theNewFieldsSurviveSaving() {
        val s = Shelf.Series("s1", "t", "mangadex", "x", about = "a \"b\"", author = "A", status = "ongoing", category = "c", mode = "webtoon", added = 5,
            chapters = arrayListOf(Shelf.Chapter("c1", "", 1.0, "u", found = 8, mark = true)))
        val b = Shelf.fromJson(Shelf.toJson(s))!!
        assertEquals("a \"b\"", b.about); assertEquals("A", b.author); assertEquals("ongoing", b.status); assertEquals("c", b.category); assertEquals("webtoon", b.mode); assertEquals(5, b.added)
        assertEquals(8, b.chapters.single().found); assertTrue(b.chapters.single().mark)
    }

    @Test fun mangaDexDescriptionIsRead() {
        val i = MangaSource.parseInfo("""{"data":{"attributes":{"description":{"en":"Story\n---\nlinks"},"status":"completed"},"relationships":[{"type":"author","attributes":{"name":"Kim"}},{"type":"artist"}]}}""")
        assertEquals("Story", i.about); assertEquals("Kim", i.author); assertEquals("completed", i.status)
        assertEquals("", MangaSource.parseInfo("junk").about)
    }

    @Test fun theReaderTurnsTheRightWay() {
        assertEquals(ReaderKit.Act.NEXT, ReaderKit.tap(10f, 900, ReaderKit.RTL))
        assertEquals(ReaderKit.Act.PREVIOUS, ReaderKit.tap(890f, 900, ReaderKit.RTL))
        assertEquals(ReaderKit.Act.NEXT, ReaderKit.tap(890f, 900, ReaderKit.LTR))
        assertEquals(ReaderKit.Act.MENU, ReaderKit.tap(450f, 900, ReaderKit.LTR))
        assertEquals(ReaderKit.Act.NEXT, ReaderKit.swipe(-200f, ReaderKit.LTR))
        assertEquals(ReaderKit.Act.NEXT, ReaderKit.swipe(200f, ReaderKit.RTL))
        assertEquals(ReaderKit.WEBTOON, ReaderKit.mode("", ReaderKit.WEBTOON))
        assertEquals(ReaderKit.WEBTOON, ReaderKit.mode("junk", ReaderKit.LTR))
        assertEquals(1.0f, ReaderKit.fit(1000, 2000, 1000, 2000), 0.001f)
        assertEquals(0.5f, ReaderKit.fit(2000, 1000, 1000, 2000), 0.001f)
        assertEquals(2.0f, ReaderKit.fit(500, 9000, 1000, 2000), 0.001f)
        assertEquals(50f, ReaderKit.clamp(-30f, 900f, 1000), 0.001f)
        assertEquals(-500f, ReaderKit.clamp(-900f, 1500f, 1000), 0.001f)
    }

    @Test fun onlyThePublicWebPassesTheGate() {
        for (ok in listOf("https://mangadex.org/x", "http://example.com:8080/a.json", "https://8.8.8.8/", "https://[2606:4700::1111]/"))
            assertTrue(ok, NetGate.allowedUrl(ok))
        for (bad in listOf("file:///data/x", "ftp://example.com/", "http://localhost/", "http://router/", "http://192.168.1.1/", "http://10.0.0.2/", "http://127.0.0.1:8080/",
            "http://127.1/", "http://2130706433/", "http://0x7f.0.0.1/", "http://0177.0.0.1/", "http://169.254.1.1/", "http://100.64.0.1/", "http://[::1]/", "http://[fd00::1]/",
            "http://[::ffff:192.168.0.1]/", "http://[64:ff9b::c0a8:1]/", "http://printer.local/", "http://nas.lan./", "https://user@example.com/", "junk"))
            assertTrue(bad, !NetGate.allowedUrl(bad))
    }

    @Test fun pagesAreFetchedAroundTheReaderOnly() {
        val here = HashSet<Int>()
        val order = generateSequence { ReaderKit.nextToFetch(10, 80) { it in here }.takeIf { it >= 0 }?.also { here.add(it) } }.toList()
        assertEquals(listOf(10, 11, 12, 13, 14, 9), order)
        assertEquals(-1, ReaderKit.nextToFetch(0, 0) { false })
        assertEquals(1, ReaderKit.nextToFetch(0, 2) { it == 0 })
    }

    @Test fun extensionIconsAndLanguages() {
        val old = ExtIndex.parseOld("""[{"name":"A","pkg":"x.y","apk":"a.apk","version":"1.6.1","code":1,"nsfw":1,"sources":[{"id":"1","name":"A","lang":"ar"}]}]""", "https://h.test/r/index.min.json")
        assertEquals("https://h.test/r/icon/x.y.png", old[0].icon)
        val new = ExtIndex.parseList("""{"extensions":[{"name":"B","packageName":"x.z","resources":{"apkUrl":"b.apk","iconUrl":"i/b.png"},"extensionLib":"1.6","versionCode":"2","versionName":"1.6.2","sources":[]}]}""".toByteArray(), "https://h.test/r/list.json")
        assertEquals("https://h.test/r/i/b.png", new[0].icon)
        assertEquals("ar", ExtIndex.group(old[0]))
        assertEquals("Arabic", ExtIndex.langName("ar", false))
        assertTrue(ExtIndex.rank("ar", true) < ExtIndex.rank("en", true))
        assertTrue(ExtIndex.rank("en", true) < ExtIndex.rank("ja", true))
        assertTrue(ExtIndex.rank("ja", true) < ExtIndex.rank("all", true))
    }

    @Test fun tallPagesAreCutNotShrunk() {
        assertEquals(1, PageMath.sample(800, 30000)); assertEquals(2, PageMath.sample(3000, 4000)); assertEquals(2, PageMath.sample(800, 60000))
        val cuts = PageMath.slices(5000, 1)
        assertEquals(listOf(0 to 2048, 2048 to 4096, 4096 to 5000), cuts)
        assertEquals(1, PageMath.slices(1200, 1).size)
    }

    @Test fun aSecondSeasonKeepsTheSourcesOrder() {
        fun c(id: String, number: Double) = Shelf.Chapter(id, "Chapter $number", number, "/$id")
        val s = Shelf.Series("s1", "t", "ext:a:1", "r")
        val newestFirst = listOf(c("s2c2", 2.0), c("s2c1", 1.0), c("s1c2", 2.0), c("s1c1", 1.0))
        s.chapters.addAll(newestFirst); Shelf.place(s, newestFirst)
        assertEquals(listOf("s1c1", "s1c2", "s2c1", "s2c2"), Shelf.sorted(s.chapters).map { it.id })
        assertEquals(3, Shelf.fromJson(Shelf.toJson(s))!!.chapters.first { it.id == "s2c2" }.order)
        // numbers that do not repeat still decide, whatever order the source used
        val plain = Shelf.Series("s2", "t", "ext:a:1", "r")
        val upside = listOf(c("a", 1.0), c("b", 2.0)); plain.chapters.addAll(upside); Shelf.place(plain, upside)
        assertEquals(listOf("a", "b"), Shelf.sorted(plain.chapters).map { it.id })
    }

    @Test fun jumpingAndDownloadingAheadPickTheRightChapters() {
        val s = Shelf.Series("s1", "x", "web", "r")
        for (n in listOf(3, 1, 2, 5, 4)) s.chapters.add(Shelf.Chapter("c$n", "", n.toDouble(), "u$n", read = n < 3))
        val shown = Shelf.sorted(s.chapters)
        assertEquals(3, Shelf.nearest(shown, 4.0)); assertEquals(4, Shelf.nearest(shown, 99.0))
        assertEquals(-1, Shelf.nearest(emptyList(), 1.0))
        assertEquals(listOf("c3", "c4"), Shelf.ahead(s, 2).map { it.id })
    }
}
