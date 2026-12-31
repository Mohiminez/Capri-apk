package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** First in the client, as in Mihon: whatever an extension's own code throws comes out as a failed request. Extensions look it up by name. */
class UncaughtExceptionInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = try {
        chain.proceed(chain.request())
    } catch (e: Exception) {
        if (e is IOException) throw e else throw IOException(e)
    }
}
