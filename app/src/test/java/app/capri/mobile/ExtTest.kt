package app.capri.mobile

import eu.kanade.tachiyomi.network.GET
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
import java.net.HttpURLConnection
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

    private class Fake(url: URL, val status: Int, val where: String? = null) : HttpURLConnection(url) {
        val sent = HashMap<String, String>()
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun addRequestProperty(k: String, v: String) { sent[k] = v }
        override fun getHeaderField(name: String) = if (name == "Location") where else null
        override fun getHeaderFields(): Map<String?, List<String>> = mapOf("Content-Type" to listOf("text/plain"))
        override fun getContentEncoding(): String? = null
        override fun getInputStream() = ByteArrayInputStream("ok".toByteArray())
    }

    private fun fetch(url: String, check: (String) -> Unit, vararg answers: Pair<Int, String?>): Pair<Map<String, Any?>, List<Fake>> {
        val made = ArrayList<Fake>()
        val request = ExtWire("{\"method\":\"GET\",\"url\":\"$url\",\"headers\":[[\"Cookie\",\"k=1\"],[\"Host\",\"evil\"],[\"Accept\",\"*/*\"]]}")
        val w = ExtNet.fetch(request, check) { u -> Fake(u, answers[made.size].first, answers[made.size].second).also { made.add(it) } }
        return map(w) to made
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

    @Test fun zoomStaysUnderTheFinger() {
        assertEquals(1f, ZoomMath.scale(0.5f), 0f); assertEquals(4f, ZoomMath.scale(9f), 0f)
        assertEquals(-500f, ZoomMath.shift(0f, 1f, 2f, 500f, 1000f), 0.01f)
        assertEquals(0f, ZoomMath.shift(-500f, 2f, 1f, 500f, 1000f), 0.01f)
        assertEquals(-1000f, ZoomMath.clamp(-5000f, 2f, 1000f), 0f)
    }
}
