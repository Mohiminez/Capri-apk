package app.capri.mobile

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse

/**
 * Johnny in 3D: the PC version's own renderer (WebGL) and his low-detail model (9,540 triangles) run inside the phone's WebView.
 * Everything is served from the app's own assets under a private address; nothing is fetched from the internet and no other
 * address is allowed to load. Path and type rules are pure so they can be tested.
 */
object Johnny3D {
    const val HOST = "johnny3d.local"
    const val START = "https://$HOST/viewer.html"
    private const val ROOT = "johnny3d"

    fun mime(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "html" -> "text/html"
        "mjs", "js" -> "text/javascript"
        "webp" -> "image/webp"
        "png" -> "image/png"
        "meshbin" -> "application/octet-stream"
        "json" -> "application/json"
        else -> "application/octet-stream"
    }

    /** The asset behind a request path, or null when it is not one of ours (no folder tricks, no unknown places). */
    fun assetPath(urlPath: String): String? {
        val p = urlPath.substringBefore('?').substringBefore('#')
        if (!p.startsWith("/") || p.contains("..") || p.contains("\\") || p.contains("%")) return null
        val rel = p.removePrefix("/")
        val ok = rel == "viewer.html" || (rel.startsWith("js/") && rel.endsWith(".mjs")) || ((rel.startsWith("model/low/") || rel.startsWith("model/medium/")) && rel.count { it == '/' } == 2)
        return if (ok && rel.none { it.isISOControl() }) "$ROOT/$rel" else null
    }

    fun response(ctx: Context, uri: Uri): WebResourceResponse? {
        if (uri.scheme != "https" || uri.host != HOST) return null
        val asset = assetPath(uri.encodedPath ?: return null) ?: return null
        return try {
            WebResourceResponse(mime(asset), "utf-8", 200, "OK",
                mapOf("Access-Control-Allow-Origin" to "https://$HOST", "Cache-Control" to "max-age=3600"), ctx.assets.open(asset))
        } catch (e: Throwable) { null }
    }

    /** The page address with the saved quality, smoothness and glasses (and the floating-window layout when [overlay]). */
    fun url(prefs: Prefs, overlay: Boolean = false): String =
        START + "?quality=" + (if (prefs.getS("j3dQuality", "medium") == "low") "low" else "medium") + "&fps=" + prefs.getI("j3dFps", 24) +
            "&glasses=" + (if (prefs.getB("j3dGlasses", true)) "1" else "0") + "&lighting=" + lighting(prefs.getI("j3dLight", 1)) +
            (if (prefs.getB("j3dGuitar", false)) "&guitar=1" else "") + (if (overlay) "&overlay=1" else "")

    val LIGHTS = listOf("studio", "neon", "sunset", "moonlight")
    fun lighting(i: Int) = LIGHTS[i.coerceIn(0, LIGHTS.size - 1)]

    /** Anything that is not ours gets an empty refusal instead of reaching the internet. */
    fun refusal() = WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
}
