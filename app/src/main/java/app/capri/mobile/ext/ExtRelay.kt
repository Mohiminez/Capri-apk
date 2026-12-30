package app.capri.mobile

import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Cookie
import okio.Buffer
import java.io.IOException

/**
 * The end of every request inside the sandbox: the request is handed to [fetch] instead of a socket. Extensions add their own
 * interceptors after this one (limits, headers, picture unscrambling), so those are run first, with the hand-over moved to their end.
 */
class ExtRelay(private val fetch: (ExtWire) -> ExtWire) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val client = clientOf(chain)
        val at = client?.interceptors?.indexOfFirst { it === this } ?: -1
        if (client == null || at < 0) return deliver(chain.request(), client)
        // network interceptors would never be reached (no socket is opened here), so they run in the same line
        val rest = client.interceptors.subList(at + 1, client.interceptors.size) + client.networkInterceptors
        if (rest.isEmpty()) return deliver(chain.request(), client)
        val next = client.newBuilder()
        next.networkInterceptors().clear()
        next.interceptors().clear()
        next.interceptors().addAll(rest)
        next.interceptors().add(Interceptor { last -> deliver(last.request(), client) })
        return next.build().newCall(chain.request()).execute()
    }

    // OkHttp does not say which client a call belongs to; the field has had this name for years
    private fun clientOf(chain: Interceptor.Chain): OkHttpClient? = try {
        val call = chain.call()
        call.javaClass.getDeclaredField("client").apply { isAccessible = true }.get(call) as? OkHttpClient
    } catch (e: Exception) { null }

    private fun deliver(request: Request, client: OkHttpClient?): Response {
        val headers = ArrayList<Pair<String, String>>()
        for (i in 0 until request.headers.size) headers.add(request.headers.name(i) to request.headers.value(i))
        val body = request.body?.let { b -> Buffer().also { b.writeTo(it) }.readByteArray() } ?: ByteArray(0)
        request.body?.contentType()?.let { t -> headers.removeAll { it.first.equals("Content-Type", true) }; headers.add("Content-Type" to t.toString()) }
        if (request.header("Cookie") == null) {
            val cookies = client?.cookieJar?.loadForRequest(request.url).orEmpty()
            if (cookies.isNotEmpty()) headers.add("Cookie" to cookies.joinToString("; ") { it.name + "=" + it.value })
        }
        val head = "{\"method\":" + Shelf.quote(request.method) + ",\"url\":" + Shelf.quote(request.url.toString()) + ",\"headers\":[" +
            headers.joinToString(",") { "[" + Shelf.quote(it.first) + "," + Shelf.quote(it.second) + "]" } + "]}"
        val answer = fetch(ExtWire(head, body))
        val m = ModJson.readObject(answer.header) ?: throw IOException("bad answer")
        (m["error"] as? String)?.let { throw IOException(it) }
        val code = (m["code"] as? Double)?.toInt() ?: throw IOException("bad answer")
        val back = Headers.Builder()
        for (h in (m["headers"] as? List<*>).orEmpty()) {
            val pair = h as? List<*> ?: continue
            back.addUnsafeNonAscii(pair.getOrNull(0) as? String ?: continue, pair.getOrNull(1) as? String ?: continue)
        }
        val final = (m["url"] as? String)?.toHttpUrlOrNull()
        val asked = if (final != null && final != request.url) request.newBuilder().url(final).build() else request
        val got = back.build()
        client?.cookieJar?.let { jar -> val set = Cookie.parseAll(asked.url, got); if (set.isNotEmpty()) jar.saveFromResponse(asked.url, set) }
        val bare = Response.Builder().request(asked).protocol(Protocol.HTTP_1_1).code(code).message("OK").headers(got)
            .sentRequestAtMillis(System.currentTimeMillis()).receivedResponseAtMillis(System.currentTimeMillis())
        // rate limiters take a response without a network answer for a cached one and stop counting it
        return bare.body(answer.body.toResponseBody(got["Content-Type"]?.toMediaTypeOrNull())).networkResponse(bare.build()).build()
    }
}
