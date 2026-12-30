package app.capri.mobile

import android.os.Binder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPInputStream

// Capri's side of the sandbox's only way out. Whatever the extension asks for is treated as hostile: public web addresses only, checked
// again on every redirect, a few methods, size limits, and none of Capri's own cookies or keys.
object ExtNet {
    private val METHODS = setOf("GET", "POST", "PUT", "DELETE", "HEAD")
    private val NOT_FORWARDED = setOf("host", "connection", "content-length", "accept-encoding", "transfer-encoding", "upgrade", "proxy-authorization", "te", "trailer", "expect")

    private val clock = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "ext-deadline").apply { isDaemon = true } }

    private fun error(why: String) = ExtWire("{\"error\":" + Shelf.quote(why) + "}")

    fun fetch(request: ExtWire, check: (String) -> Unit = NetGate::check, open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }): ExtWire = try {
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
            val c = open(url)
            // the read timeout is per piece: a server dripping bytes is cut off as a whole
            val cut = clock.schedule({ try { c.disconnect() } catch (e: Exception) { Swallow.note(e) } }, (deadline - System.currentTimeMillis()).coerceAtLeast(1), TimeUnit.MILLISECONDS)
            try {
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000; c.readTimeout = 30000
            c.requestMethod = method
            for ((n, v) in headers) c.addRequestProperty(n, v)
            if (body.isNotEmpty() && method != "GET" && method != "HEAD") { c.doOutput = true; c.outputStream.use { it.write(body) } }
            val code = c.responseCode
            val to = c.getHeaderField("Location")
            if (code in setOf(301, 302, 303, 307, 308) && to != null) {
                val next = URL(url, to)
                // secrets meant for one site are not handed to another
                if (!next.host.equals(url.host, true)) headers = headers.filter { it.first.lowercase() !in setOf("authorization", "cookie") }
                if (code == 303 || ((code == 301 || code == 302) && method == "POST")) { method = "GET"; body = ByteArray(0); headers = headers.filter { !it.first.equals("content-type", true) } }
                c.disconnect(); at = next.toString()
                continue
            }
            var stream = if (code >= 400) c.errorStream else c.inputStream
            val gzip = c.contentEncoding.equals("gzip", true)
            if (gzip && stream != null) stream = GZIPInputStream(stream)
            val bytes = if (method == "HEAD" || stream == null) ByteArray(0) else stream.use { Zips.readCapped(it, ExtWire.MAX_BODY, true) }
            val back = c.headerFields.entries.filter { it.key != null && it.key.lowercase() !in setOf("content-length", "transfer-encoding") && !(gzip && it.key.equals("content-encoding", true)) }
                .flatMap { e -> e.value.map { "[" + Shelf.quote(e.key) + "," + Shelf.quote(it) + "]" } }
            require(System.currentTimeMillis() < deadline) { "took too long" }
            answer = ExtWire("{\"code\":" + code + ",\"url\":" + Shelf.quote(at) + ",\"headers\":[" + back.joinToString(",") + "]}", bytes)
            } finally { cut.cancel(false) }
        }
        answer
    } catch (e: SecurityException) {
        error("Capri blocked that address")
    } catch (e: Throwable) {
        error((e.javaClass.simpleName + ": " + (e.message ?: "")).take(200))
    }
}

/** The binder the sandbox calls. [limit] stops a runaway source from hammering a site through the phone. */
class ExtBroker(private val limit: Int = 600) : Binder() {
    private val used = AtomicInteger()
    /** Set when the question this broker was made for has been answered: after that the sandbox has no way out. */
    @Volatile var closed = false

    private companion object { val slots = Semaphore(6) }      // so a source cannot occupy all of Capri's incoming threads or its memory

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code != ExtSandboxService.ASK || reply == null) return super.onTransact(code, data, reply, flags)
        val header = data.readString().orEmpty()
        val body = data.createByteArray() ?: ByteArray(0)
        val answer = when {
            closed -> ExtWire("{\"error\":\"closed\"}")
            used.incrementAndGet() > limit -> ExtWire("{\"error\":\"too many requests\"}")
            !slots.tryAcquire(3, TimeUnit.SECONDS) -> ExtWire("{\"error\":\"too many requests at once\"}")
            else -> try { ExtNet.fetch(ExtWire(header, body)) } finally { slots.release() }
        }
        val pipe = ParcelFileDescriptor.createPipe()
        Thread { try { ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { answer.write(it) } } catch (e: Exception) { Swallow.note(e) } }.start()
        pipe[0].writeToParcel(reply, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE)
        return true
    }
}
