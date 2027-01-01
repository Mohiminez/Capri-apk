package app.capri.mobile

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.asJsoup
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL

/** Written the way an extension is written: it only knows the Mihon classes. */
class PretendSource : HttpSource() {
    override val name = "Pretend"
    override val baseUrl = "https://pretend.example"
    override val lang = "en"
    override val supportsLatest = false

    // like real extensions that add a header and fix up what comes back
    override val client = network.client.newBuilder()
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("X-Added", "yes").build()) }
        .addInterceptor { chain ->
            val r = chain.proceed(chain.request())
            if (!chain.request().url.encodedPath.endsWith(".img")) r
            else r.newBuilder().body(r.body.bytes().reversedArray().toResponseBody(null)).build()
        }.build()

    override fun popularMangaRequest(page: Int) = GET("$baseUrl/popular?page=$page", headers)
    override fun popularMangaParse(response: Response): MangasPage {
        val found = response.asJsoup().select("a.m").map { a -> SManga.create().apply { setUrlWithoutDomain(a.attr("abs:href")); title = a.text() } }
        return MangasPage(found, true)
    }
    override fun searchMangaRequest(page: Int, query: String, filters: FilterList) = GET("$baseUrl/search?q=$query", headers)
    override fun searchMangaParse(response: Response) = popularMangaParse(response)
    override fun latestUpdatesRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun latestUpdatesParse(response: Response): MangasPage = throw UnsupportedOperationException()
    override fun mangaDetailsParse(response: Response) = SManga.create().apply { url = "/m/1"; title = "One"; description = response.asJsoup().selectFirst("p")!!.text(); author = "Kim"; status = SManga.ONGOING }
    override fun chapterListParse(response: Response) = response.asJsoup().select("li a").mapIndexed { i, a ->
        SChapter.create().apply { setUrlWithoutDomain(a.attr("abs:href")); name = a.text(); chapter_number = (i + 1).toFloat() }
    }
    override fun pageListParse(response: Response) = response.asJsoup().select("img").mapIndexed { i, e -> Page(i, "", e.attr("abs:src")) }
    override fun imageUrlParse(response: Response): String = throw UnsupportedOperationException()
}

class ExtTest {
    private val asked = ArrayList<Map<String, Any?>>()

    private fun web(request: ExtWire): ExtWire {
        val m = ModJson.readObject(request.header)!!
        asked.add(m)
        val path = URL(m["url"] as String).path
        val body = when {
            path == "/popular" || path == "/search" -> "<a class=m href='/m/1'>One</a>"
            path == "/m/1" -> "<p>About it</p><ul><li><a href='/c/1'>Ch 1</a></li></ul>"
            path == "/c/1" -> "<img src='/p/1.img'>"
            else -> "cba"
        }
        return ExtWire("{\"code\":200,\"url\":" + Shelf.quote(m["url"] as String) + ",\"headers\":[[\"Content-Type\",\"text/html; charset=utf-8\"],[\"Set-Cookie\",\"s=1\"]]}", body.toByteArray())
    }

    private fun map(w: ExtWire) = ModJson.readObject(w.header)!!
    private fun first(m: Map<String, Any?>, key: String) = (m[key] as List<*>).first() as Map<*, *>

    @Test fun anExtensionRunsFromSearchToPicture() {
        // the phone build of OkHttp may refuse to start on a desktop test machine; then only the phone can prove this one
        org.junit.Assume.assumeTrue(try { okhttp3.OkHttpClient(); true } catch (e: Throwable) { false })
        ExtHost.prepare(null) { web(it) }
        val sources = ExtHost.load(javaClass.classLoader!!, "app.capri.mobile", ".PretendSource")
        fun ask(json: String) = ExtHost.answer(sources, ExtWire(json))
        val id = first(map(ask("{\"op\":\"sources\"}")), "sources")["id"] as String
        assertEquals(sources.single().id.toString(), id)

        val browse = map(ask("{\"op\":\"browse\",\"source\":\"$id\",\"page\":1,\"query\":\"\"}"))
        assertTrue("$browse", browse["next"] == true)
        assertEquals("/m/1", first(browse, "items")["url"])
        // what Capri makes of that answer, and what it later asks the source for: the address, never the title
        val card = ExtSeries.listing(browse).first()
        assertEquals("One", card.title); assertEquals("/m/1", Shelf.key(card.ref))
        val headers = (asked.last()["headers"] as List<*>).map { val p = it as List<*>; p[0] as String to p[1] as String }.toMap()
        assertEquals("yes", headers["X-Added"]); assertTrue(headers["User-Agent"]!!.startsWith("Mozilla"))

        val series = map(ask("{\"op\":\"series\",\"source\":\"$id\",\"url\":\"/m/1\",\"title\":\"One\"}"))
        assertEquals("About it", series["about"]); assertEquals("Kim", series["author"])
        val chapter = first(series, "chapters")
        assertEquals("/c/1", chapter["url"]); assertEquals(1.0, chapter["number"])
        // the cookie the site set comes back with the next request
        assertTrue((asked.last()["headers"] as List<*>).any { (it as List<*>)[0] == "Cookie" })

        val page = first(map(ask("{\"op\":\"pages\",\"source\":\"$id\",\"url\":\"/c/1\",\"name\":\"Ch 1\"}")), "pages")
        assertEquals("https://pretend.example/p/1.img", page["image"])
        val picture = ask("{\"op\":\"image\",\"source\":\"$id\",\"index\":0,\"url\":\"\",\"image\":\"https://pretend.example/p/1.img\"}")
        assertEquals("abc", String(picture.body))        // the extension's own unscrambling ran
    }

    @Test fun messagesKeepTheirShapeAndSizesAreChecked() {
        val out = ByteArrayOutputStream()
        ExtWire("{\"a\":1}", byteArrayOf(1, 2, 3)).write(out)
        val back = ExtWire.read(ByteArrayInputStream(out.toByteArray()))
        assertEquals("{\"a\":1}", back.header); assertEquals(3, back.body.size)
        assertTrue(try { ExtWire.read(ByteArrayInputStream(byteArrayOf(127, -1, -1, -1))); false } catch (e: IllegalArgumentException) { true })
    }

    private class Fake(val url: URL, val sent: Map<String, String>)

    private fun fetch(url: String, check: (String) -> Unit, vararg answers: Pair<Int, String?>): Pair<Map<String, Any?>, List<Fake>> {
        val made = ArrayList<Fake>()
        val request = ExtWire("{\"method\":\"GET\",\"url\":\"$url\",\"headers\":[[\"Cookie\",\"k=1\"],[\"Host\",\"evil\"],[\"Accept\",\"*/*\"]]}")
        val w = ExtNet.fetch(request, check, transport = { _, u, h, _, _ ->
            val (code, where) = answers[made.size]; made.add(Fake(u, h.toMap()))
            ExtNet.Reply(code, listOfNotNull("Content-Type" to "text/plain", where?.let { "Location" to it }), ByteArrayInputStream("ok".toByteArray()))
        })
        return map(w) to made
    }

    @Test fun aBlockedNameIsAskedForSecurelyAndOnlyThen() {
        val own = NetDns.system; val asking = NetDns.ask
        try {
            val asked = ArrayList<String>()
            NetDns.ask = { asked.add(it); if (it.endsWith("type=A")) """{"Status":0,"Answer":[{"type":5,"data":"cdn.example."},{"type":1,"data":"93.184.216.34"},{"type":1,"data":"evil.example"}]}""" else """{"Status":0}""" }
            fun ip(s: String) = java.net.InetAddress.getByName(s)
            NetDns.fallback = true; NetDns.forget()
            NetDns.system = { listOf(ip("93.184.216.99")) }
            assertEquals("93.184.216.99", NetDns.lookup("fine.example").single().hostAddress); assertTrue(asked.isEmpty())
            NetDns.system = { throw java.net.UnknownHostException(it) }
            assertEquals("93.184.216.34", NetDns.lookup("blocked.example").single().hostAddress)
            NetDns.system = { listOf(ip("10.0.0.1")) }                      // an answer that leads nowhere
            assertEquals("93.184.216.34", NetDns.lookup("sunk.example").single().hostAddress)
            NetDns.fallback = false; NetDns.forget(); asked.clear()
            NetDns.system = { throw java.net.UnknownHostException(it) }
            assertTrue(try { NetDns.lookup("blocked.example"); false } catch (e: java.net.UnknownHostException) { true }); assertTrue(asked.isEmpty())
        } finally { NetDns.system = own; NetDns.ask = asking; NetDns.fallback = true; NetDns.forget() }
    }

    @Test fun aNewerBuildIsNoticedUnderTheSameNumber() {
        assertEquals(57, Updater.buildIn("## notes\n<!-- capri-build:57 -->\n")); assertEquals(0, Updater.buildIn("notes"))
        assertTrue(Updater.isNewer("v0.8.2++", "0.8.2++", 57, 56)); assertTrue(!Updater.isNewer("v0.8.2++", "0.8.2++", 56, 56))
        assertTrue(!Updater.isNewer("v0.8.2++", "0.8.2++", 57, 0)); assertTrue(Updater.isNewer("v0.9", "0.8.2++", 0, 56))
        assertTrue(!Updater.isNewer("v0.8.1", "0.8.2++", 99, 56))
    }

    @Test fun filtersGoOutAsDataAndComeBackOnTheSourcesList() {
        class Pick : Filter.Select<String>("Status", arrayOf("any", "done"))
        class Genre(n: String) : Filter.TriState(n)
        class Genres : Filter.Group<Genre>("Genres", listOf(Genre("action"), Genre("drama")))
        class Order : Filter.Sort("Order", arrayOf("new", "name"))
        class Adult : Filter.CheckBox("Adult")
        class Author : Filter.Text("Author")
        fun fresh() = FilterList(Filter.Header("h"), Pick(), Genres(), Order(), Adult(), Author())
        val nodes = Filters.read(ModJson.readObject("{\"items\":" + Filters.write(fresh()) + "}")!!["items"] as List<*>)
        assertEquals(listOf("header", "select", "group", "sort", "check", "text"), nodes.map { it.type })
        nodes[1].state = 1; nodes[2].children[1].state = 2; nodes[3].state = 1 to true; nodes[4].state = true; nodes[5].state = "kim"
        val chosen = ModJson.readObject("{\"s\":" + Filters.states(nodes) + "}")!!["s"] as List<*>
        val list = fresh(); Filters.apply(list.list, chosen)
        assertEquals(1, list[1].state); assertEquals(2, ((list[2] as Filter.Group<*>).state[1] as Filter.TriState).state)
        assertEquals(Filter.Sort.Selection(1, true), list[3].state); assertEquals(true, list[4].state); assertEquals("kim", list[5].state)
    }

    @Test fun failuresSayWhatToDo() {
        val said = ExtTrouble.words("IOException: UnknownHostException: Unable to resolve host \"a.example\": No address associated with hostname")
        assertTrue("a.example" in said && "Exception" !in said)
        assertTrue("404" in ExtTrouble.words("HttpException: HTTP error 404"))
        assertEquals("IllegalStateException: odd", ExtTrouble.words("IllegalStateException: odd"))
    }

    @Test fun chosenSettingsGoToTheSandboxAndComeBackTheSame() {
        val p = MemoryPrefs()
        p.edit().putString("domain", "https://new.example").putBoolean("adult", true).putInt("q", 3).putLong("t", 5L).putStringSet("g", mutableSetOf("a")).apply()
        val written = ExtHost.written(p)
        val read = ModJson.readObject(written)!!
        assertEquals(listOf("s", "https://new.example"), read["domain"]); assertEquals(listOf("b", true), read["adult"]); assertEquals(listOf("l", "5"), read["t"])
        assertEquals(written, ExtStore.json(read).replace("3.0", "3"))
    }

    @Test fun sitePassesCarryOnlyProofAndStayOnTheirSite() {
        assertEquals("cf_clearance=a; __cf_bm=b; __ddg1_=c", SitePass.proof("session=secret; cf_clearance=a; __cf_bm=b; login=x; __ddg1_=c; cf_clearance_not=1"))
        assertTrue(SitePass.covers("site.example", "cdn.site.example")); assertTrue(SitePass.covers("www.site.example", "site.example"))
        assertTrue(!SitePass.covers("site.example", "evilsite.example")); assertTrue(!SitePass.covers("cdn.site.example", "site.example"))
        val pass = SitePass.Pass("site.example", "cf_clearance=new", "Browser/1")
        val dressed = SitePass.dress(listOf("User-Agent" to "Old", "sec-ch-ua" to "x", "Cookie" to "a=1; cf_clearance=old", "Referer" to "r"), pass).toMap()
        assertEquals("Browser/1", dressed["User-Agent"]); assertEquals("a=1; cf_clearance=new", dressed["Cookie"]); assertEquals("r", dressed["Referer"]); assertTrue("sec-ch-ua" !in dressed)

        assertTrue(SitePass.challenged(403, listOf("cf-mitigated" to "challenge"), ByteArray(0)))
        assertTrue(SitePass.challenged(503, listOf("Server" to "cloudflare"), "<title>Just a moment...</title>".toByteArray()))
        assertTrue(!SitePass.challenged(403, listOf("Server" to "cloudflare"), "you may not come in from your country".toByteArray()))
        assertTrue(!SitePass.challenged(200, listOf("Server" to "cloudflare"), "challenge-platform".toByteArray()))

        // a redirect to another site goes without the pass
        val seen = ArrayList<Map<String, String>>()
        ExtNet.fetch(ExtWire("{\"method\":\"GET\",\"url\":\"https://site.example/a\",\"headers\":[]}"), { }, pass = { if (SitePass.covers("site.example", it.host)) pass else null }, transport = { _, _, h, _, _ ->
            seen.add(h.toMap()); ExtNet.Reply(if (seen.size == 1) 302 else 200, if (seen.size == 1) listOf("Location" to "https://other.example/b") else emptyList(), null)
        })
        assertEquals("cf_clearance=new", seen[0]["Cookie"]); assertTrue("Cookie" !in seen[1]); assertTrue("User-Agent" !in seen[1])
    }

    @Test fun theBrokerChecksEveryStepAndKeepsSecretsHome() {
        val public: (String) -> Unit = { if (!NetGate.allowedUrl(it)) throw SecurityException("no") }
        val (ok, one) = fetch("https://a.example/x", public, 200 to null)
        assertEquals(200.0, ok["code"]); assertEquals("k=1", one[0].sent["Cookie"]); assertTrue("Host" !in one[0].sent)

        val (moved, two) = fetch("https://a.example/x", public, 302 to "https://b.example/y", 200 to null)
        assertEquals("https://b.example/y", moved["url"]); assertTrue("Cookie" !in two[1].sent); assertEquals("*/*", two[1].sent["Accept"])

        val (blocked, tried) = fetch("https://a.example/x", public, 302 to "http://192.168.1.1/admin")
        assertEquals("Capri blocked that address", blocked["error"]); assertEquals(1, tried.size)
        assertEquals("Capri blocked that address", fetch("file:///data/data/x", public).first["error"])
    }

    @Test fun onlyCodeAndTextFilesReachTheSandbox() {
        val apk = java.io.File.createTempFile("pack-in", ".apk"); val out = java.io.File.createTempFile("pack-out", ".apk")
        java.util.zip.ZipOutputStream(apk.outputStream()).use { z ->
            for (n in listOf("classes.dex", "AndroidManifest.xml", "assets/i18n/a.properties", "lib/x.so")) { z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(n.toByteArray()); z.closeEntry() }
        }
        ExtPack.clean(apk, out)
        java.util.zip.ZipFile(out).use { z -> assertEquals(listOf("classes.dex", "assets/i18n/a.properties"), z.entries().toList().map { it.name }) }
        apk.delete(); out.delete()
    }

    @Test fun storesAreReadInBothForms() {
        val old = ExtIndex.parse("""{"meta":{"name":"R","signingKeyFingerprint":"ab"}}""".toByteArray(), "https://h.example/r/repo.json")
        assertEquals("https://h.example/r/index.min.json", old.next); assertEquals("ab", old.key)
        val list = ExtIndex.parseOld("""[{"name":"Tachiyomi: A","pkg":"eu.a.b","apk":"a.apk","lang":"en","code":3,"version":"1.6.3","nsfw":0,"sources":[{"id":"9","name":"A","lang":"en","baseUrl":"https://a.example"}]},
            {"name":"bad","pkg":"../x","apk":"a.apk","version":"1.6.1"}]""", old.next)
        val a = list.single()
        assertEquals("A", a.name); assertEquals("https://h.example/r/apk/a.apk", a.apk); assertTrue(ExtIndex.supported(a)); assertEquals("9", a.sources.single().id)

        fun field(n: Int, value: ByteArray): ByteArray = varint((n shl 3 or 2).toLong()) + varint(value.size.toLong()) + value
        fun text(n: Int, s: String) = field(n, s.toByteArray())
        fun number(n: Int, v: Long) = varint((n shl 3).toLong()) + varint(v)
        val source = number(1, 6247824327199706550L) + text(2, "S") + text(3, "en")
        val ext = text(1, "B") + text(2, "eu.b.c") + field(3, text(1, "apk/b.apk")) + text(4, "1.6") + number(5, 7) + text(6, "1.6.7") + number(7, 3) + field(8, source)
        val store = ExtIndex.parse(text(1, "New") + text(3, "cd") + field(101, field(1, ext)), "https://h.example/index.pb")
        val b = store.list!!.single()
        assertEquals("New", store.name); assertEquals("cd", store.key); assertEquals(7L, b.code); assertTrue(b.adult)
        assertEquals("https://h.example/apk/b.apk", b.apk); assertEquals("6247824327199706550", b.sources.single().id)
    }

    private fun varint(v: Long): ByteArray {
        val out = ByteArrayOutputStream()
        var x = v
        while (x and 127L.inv() != 0L) { out.write((x.toInt() and 127) or 128); x = x ushr 7 }
        out.write(x.toInt())
        return out.toByteArray()
    }

    /** Today's extensions refuse to start unless the client has these, by these names. */
    @Test fun theClientHasWhatExtensionsLookFor() {
        org.junit.Assume.assumeTrue(try { okhttp3.OkHttpClient(); true } catch (e: Throwable) { false })
        val client = eu.kanade.tachiyomi.network.NetworkHelper(null) { web(it) }.client
        val names = client.interceptors.map { it.javaClass.simpleName }
        for (wanted in listOf("UncaughtExceptionInterceptor", "UserAgentInterceptor", "CloudflareInterceptor")) assertTrue("$names", wanted in names)
        assertEquals("UncaughtExceptionInterceptor", names.first())
        client.newCall(okhttp3.Request.Builder().url("https://site.test/popular").build()).execute().close()
        val headers = (asked.last()["headers"] as List<*>).map { (it as List<*>)[0] }
        assertTrue("$headers", "User-Agent" in headers)
    }

    /** Runs everywhere: a title in the address gave "Invalid URL host: site.comTitle" and no series opened. */
    @Test fun aCardKeepsItsTitleAndItsAddressApart() {
        val card = ExtSeries.listing(ModJson.readObject("{\"items\":[{\"url\":\"/manga/freeze\",\"title\":\"Please! Freeze!\",\"cover\":\"c.jpg\",\"memo\":\"{}\"}]}")!!).single()
        assertEquals("Please! Freeze!", card.title)
        assertEquals("/manga/freeze", Shelf.key(card.ref)); assertEquals("{}", card.ref.substringAfter('\t'))
        assertEquals("c.jpg", card.cover)
    }

    @Test fun zoomStaysUnderTheFinger() {
        assertEquals(1f, ZoomMath.scale(0.5f), 0f); assertEquals(4f, ZoomMath.scale(9f), 0f)
        assertEquals(-500f, ZoomMath.shift(0f, 1f, 2f, 500f, 1000f), 0.01f)
        assertEquals(0f, ZoomMath.shift(-500f, 2f, 1f, 500f, 1000f), 0.01f)
        assertEquals(-1000f, ZoomMath.clamp(-5000f, 2f, 1000f), 0f)
    }
}
