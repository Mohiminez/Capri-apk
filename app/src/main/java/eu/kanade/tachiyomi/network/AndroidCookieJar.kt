package eu.kanade.tachiyomi.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/** Cookies of one extension, kept in the sandbox's memory only. The cookies of Capri's browser are never given to extensions. */
class AndroidCookieJar : CookieJar {
    private val all = ArrayList<Cookie>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (c in cookies) { all.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }; all.add(c) }
        while (all.size > 300) all.removeAt(0)
    }

    fun get(url: HttpUrl): List<Cookie> = loadForRequest(url)

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> = all.filter { it.expiresAt > System.currentTimeMillis() && it.matches(url) }

    @Synchronized
    fun remove(url: HttpUrl, cookieNames: List<String>? = null, maxAge: Int = -1): Int {
        val gone = loadForRequest(url).filter { cookieNames == null || it.name in cookieNames }
        all.removeAll(gone)
        return gone.size
    }
}
