package app.capri.mobile

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse

/**
 * Johnny in 3D: the PC version's own renderer (WebGL) and his models (9,540 to 38,201 triangles) run inside the phone's WebView.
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
        val ok = rel == "viewer.html" || (rel.startsWith("js/") && rel.endsWith(".mjs")) || ((rel.startsWith("model/low/") || rel.startsWith("model/medium/") || rel.startsWith("model/high/")) && rel.count { it == '/' } == 2)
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

    /** Set while the full-screen stage is open, so the floating body can step aside. */
    @Volatile var stageOpen = false

    /**
     * "auto" is High on a phone with room for it, else Medium. On "auto" the floating body stays at Medium (its window is
     * small and it is drawn over other apps all day); choosing High applies to it too.
     */
    fun quality(pref: String, memoryClassMb: Int, lowRam: Boolean, overlay: Boolean = false): String {
        val q = when (pref) { "low", "medium", "high" -> pref; else -> if (!lowRam && memoryClassMb >= 256) "high" else "medium" }
        return if (overlay && q == "high" && pref != "high") "medium" else q
    }

    /** How much larger than the sprite window the floating body is drawn. */
    val SIZES = listOf(1.0f, 1.35f, 1.7f)
    fun size(i: Int) = SIZES[i.coerceIn(0, SIZES.size - 1)]

    /** The floating window around a sprite window: [size] times larger, centred on it, feet on the same spot. x, y, width, height. */
    fun window(x: Int, y: Int, w: Int, h: Int, size: Float): IntArray {
        val nw = (w * size).toInt(); val nh = (h * size).toInt()
        return intArrayOf(x - (nw - w) / 2, y - (nh - h), nw, nh)
    }

    /** The page address with the saved quality, smoothness and glasses (and the floating-window layout when [overlay]). */
    fun url(quality: String, fps: Int, glasses: Boolean, light: Int, guitar: Boolean, overlay: Boolean): String =
        "$START?quality=$quality&fps=$fps&glasses=${if (glasses) "1" else "0"}&lighting=${lighting(light)}" +
            (if (guitar) "&guitar=1" else "") + (if (overlay) "&overlay=1" else "")

    /** "cinema" was added in front of the lights: a choice saved before it keeps pointing at the same light. */
    fun moveLight(prefs: Prefs) {
        if (prefs.getB("j3dLightMoved", false)) return
        if (prefs.raw("j3dLight") != null) prefs.putI("j3dLight", prefs.getI("j3dLight", 0) + 1)
        prefs.putB("j3dLightMoved", true)
    }

    fun url(ctx: Context, prefs: Prefs, overlay: Boolean = false): String {
        moveLight(prefs)
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        return url(quality(prefs.getS("j3dQuality", "auto"), am?.memoryClass ?: 128, am?.isLowRamDevice ?: false, overlay),
            prefs.getI("j3dFps", 24), prefs.getB("j3dGlasses", true), prefs.getI("j3dLight", 0), prefs.getB("j3dGuitar", false), overlay)
    }

    val LIGHTS = listOf("cinema", "studio", "neon", "sunset", "moonlight")
    fun lighting(i: Int) = LIGHTS[i.coerceIn(0, LIGHTS.size - 1)]

    /** The WebView is Chrome underneath; the renderer needs version 80 or newer. */
    fun webviewOk(version: String?): Boolean = (version?.substringBefore('.')?.toIntOrNull() ?: 0) >= 80

    /** Anything that is not ours gets an empty refusal instead of reaching the internet. */
    fun refusal() = WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
}
