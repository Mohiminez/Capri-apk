package eu.kanade.tachiyomi.network

import android.content.Context
import app.capri.mobile.ExtRelay
import app.capri.mobile.ExtWire
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor
import eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor
import okhttp3.OkHttpClient

/** Capri's version: every request leaves the sandbox through [ExtRelay], because the sandbox has no network of its own. */
class NetworkHelper(@Suppress("UNUSED_PARAMETER") context: Context?, fetch: (ExtWire) -> ExtWire) {
    val cookieJar = AndroidCookieJar()

    // Extensions built today refuse to start unless these three are here, by these names. The relay comes right after the first, so that
    // everything behind it, including what the extension adds, runs before the request leaves the sandbox.
    val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor(UncaughtExceptionInterceptor())
        .addInterceptor(ExtRelay(fetch))
        .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))
        .addInterceptor(CloudflareInterceptor())
        .build()

    @Deprecated("The regular client handles Cloudflare by default")
    val cloudflareClient: OkHttpClient get() = client

    fun defaultUserAgentProvider() = "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
}
