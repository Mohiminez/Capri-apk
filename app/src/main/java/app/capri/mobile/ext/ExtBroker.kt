package app.capri.mobile

import android.os.Binder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import okhttp3.Dns
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.InputStream
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

// Capri's side of the sandbox's only way out. Whatever the extension asks for is treated as hostile: public web addresses only, checked
// again on every redirect, a few methods, size limits, and none of Capri's own cookies or keys.
object ExtNet {
    private val METHODS = setOf("GET", "POST", "PUT", "DELETE", "HEAD")
    private val NOT_FORWARDED = setOf("host", "connection", "content-length", "accept-encoding", "transfer-encoding", "upgrade", "proxy-authorization", "te", "trailer", "expect")

    /** One exchange with one server, redirects not followed. [body] is already unpacked. */
    class Reply(val code: Int, val headers: List<Pair<String, String>>, val body: InputStream?, val done: () -> Unit = {})
    fun interface Transport { fun send(method: String, url: URL, headers: List<Pair<String, String>>, body: ByteArray, timeLeft: Long): Reply }

    // The address a name really leads to is checked at the moment of connecting, so a name cannot answer "public" to the check and
    // "your router" to the connection.
    private val publicOnly = Dns { host ->
        val found = NetDns.lookup(host)
        val proxy = host == System.getProperty("http.proxyHost") || host == System.getProperty("https.proxyHost")
        if (!proxy && found.any { !NetGate.public(it) }) throw UnknownHostException("blocked address")
        found
    }

    // the same kind of client a Mihon source runs on (HTTP/2), which is what sites expect from a browser
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).dns(publicOnly)
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    }

    val web = Transport { method, url, headers, body, timeLeft ->
        val h = Headers.Builder()
        for ((n, v) in headers) try { h.addUnsafeNonAscii(n, v) } catch (e: IllegalArgumentException) { }
        val sends = method == "POST" || method == "PUT" || (method == "DELETE" && body.isNotEmpty())
        val request = Request.Builder().url(url).headers(h.build()).method(method, if (sends) body.toRequestBody() else null).build()
        val call = client.newCall(request)
        call.timeout().timeout(timeLeft, TimeUnit.MILLISECONDS)
        val r = call.execute()
        val got = (0 until r.headers.size).map { r.headers.name(it) to r.headers.value(it) }
        Reply(r.code, got, r.body.byteStream()) { r.close() }
    }

    private fun error(why: String) = ExtWire("{\"error\":" + Shelf.quote(why) + "}")

    fun fetch(request: ExtWire, check: (String) -> Unit = NetGate::check, pass: (URL) -> SitePass.Pass? = { null }, challenged: (String) -> Unit = {},
              transport: Transport = web): ExtWire = try {
        val m = ModJson.readObject(request.header) ?: throw IllegalArgumentException("bad request")
        var method = (m["method"] as? String ?: "GET").uppercase()
        require(method in METHODS) { "method not allowed" }
        var at = m["url"] as? String ?: ""
        var body = request.body
        var headers = (m["headers"] as? List<*>).orEmpty().mapNotNull { h ->
            val p = h as? List<*> ?: return@mapNotNull null
            val name = p.getOrNull(0) as? String ?: return@mapNotNull null
            val value = p.getOrNull(1) as? String ?: return@mapNotNull null
            if (name.lowercase() in NOT_FORWARDED || value.any { it == '\r' || it == '\n' }) null else name to value
        }
        var answer: ExtWire? = null
        var hops = 0
        val deadline = System.currentTimeMillis() + 60_000
        while (answer == null) {
            require(++hops <= 8) { "too many redirects" }
            check(at)
            val url = URL(at)
            // the pass is picked for each step by its own address, so it never travels to another site with a redirect
            val reply = transport.send(method, url, SitePass.dress(headers, pass(url)), if (method == "GET" || method == "HEAD") ByteArray(0) else body,
                (deadline - System.currentTimeMillis()).coerceAtLeast(1))
            try {
                val code = reply.code
                val to = reply.headers.firstOrNull { it.first.equals("Location", true) }?.second
                if (code in setOf(301, 302, 303, 307, 308) && to != null) {
                    val next = URL(url, to)
                    // secrets meant for one site are not handed to another
                    if (!next.host.equals(url.host, true)) headers = headers.filter { it.first.lowercase() !in setOf("authorization", "cookie") }
                    if (code == 303 || ((code == 301 || code == 302) && method == "POST")) { method = "GET"; body = ByteArray(0); headers = headers.filter { !it.first.equals("content-type", true) } }
                    at = next.toString()
                    continue
                }
                val bytes = if (method == "HEAD" || reply.body == null) ByteArray(0) else Zips.readCapped(reply.body, ExtWire.MAX_BODY, true)
                val back = reply.headers.filter { it.first.lowercase() !in setOf("content-length", "transfer-encoding") }
                    .map { "[" + Shelf.quote(it.first) + "," + Shelf.quote(it.second) + "]" }
                require(System.currentTimeMillis() < deadline) { "took too long" }
                if (SitePass.challenged(code, reply.headers, bytes)) challenged(at)
                answer = ExtWire("{\"code\":" + code + ",\"url\":" + Shelf.quote(at) + ",\"headers\":[" + back.joinToString(",") + "]}", bytes)
            } finally { reply.done() }
        }
        answer
    } catch (e: SecurityException) {
        error("Capri blocked that address")
    } catch (e: Throwable) {
        if (e is UnknownHostException && e.message == "blocked address") error("Capri blocked that address")
        else error((e.javaClass.simpleName + ": " + (e.message ?: "")).take(200))
    }
}

/** The binder the sandbox calls. [limit] stops a runaway source from hammering a site through the phone. */
class ExtBroker(private val limit: Int = 600, private val pass: (URL) -> SitePass.Pass? = { null }) : Binder() {
    private val used = AtomicInteger()
    /** Set when the question this broker was made for has been answered: after that the sandbox has no way out. */
    @Volatile var closed = false
    /** The last page that asked whether a person is there. */
    @Volatile var challenged: String? = null

    private companion object { val slots = Semaphore(6) }      // so a source cannot occupy all of Capri's incoming threads or its memory

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code != ExtSandboxService.ASK || reply == null) return super.onTransact(code, data, reply, flags)
        val header = data.readString().orEmpty()
        val body = data.createByteArray() ?: ByteArray(0)
        val answer = when {
            closed -> ExtWire("{\"error\":\"closed\"}")
            used.incrementAndGet() > limit -> ExtWire("{\"error\":\"too many requests\"}")
            !slots.tryAcquire(3, TimeUnit.SECONDS) -> ExtWire("{\"error\":\"too many requests at once\"}")
            else -> try { ExtNet.fetch(ExtWire(header, body), pass = pass, challenged = { challenged = it }) } finally { slots.release() }
        }
        val pipe = ParcelFileDescriptor.createPipe()
        Thread { try { ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { answer.write(it) } } catch (e: Exception) { Swallow.note(e) } }.start()
        pipe[0].writeToParcel(reply, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE)
        return true
    }
}
