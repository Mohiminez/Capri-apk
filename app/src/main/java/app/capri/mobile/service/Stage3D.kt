package app.capri.mobile

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.WindowManager

/**
 * Johnny's 3D body as the floating character: a transparent window with the 3D page, put right on top of her usual window and
 * moved and resized with it every frame. Her usual window stays underneath as the touch target (drag, tap) and draws nothing,
 * so everything that moves her (walking, dragging, perching) moves him. His mouth and pose follow her voice and thinking.
 * If the phone's WebView cannot do it the picture simply stays.
 */
class Stage3D(private val svc: CapriService) {
    private var web: WebView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var running = false
    private var mode = ""
    private var mouth = -1f
    private var shown = true
    private var broken = false
    private val choreo = Choreographer.getInstance()

    val active get() = web != null

    private val tick = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            try { follow() } catch (e: Throwable) { Swallow.note(e) }
            choreo.postFrameCallback(this)
        }
    }

    /** Show or hide him to match who is worn and the setting. */
    fun refresh() {
        val want = !broken && Characters.JOHNNY_READY && svc.prefs.getB("j3dFloat", true) &&
            CompanionStore.worn(svc, svc.prefs)?.id == Characters.JOHNNY_ID && svc.sprite != null
        if (want) show() else hide()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun show() {
        if (web != null) return
        try {
            val sl = svc.spriteLp
            val w = WebView(svc)
            w.setBackgroundColor(Color.TRANSPARENT)
            w.settings.apply { javaScriptEnabled = true; domStorageEnabled = true; allowFileAccess = false; allowContentAccess = false }
            w.isClickable = false; w.isFocusable = false
            w.addJavascriptInterface(object {
                @JavascriptInterface fun event(what: String, extra: String) { if (what == "failed") svc.h.post { fail() } }
            }, "CapriHost")
            w.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                    Johnny3D.response(svc, request.url) ?: Johnny3D.refusal()
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            }
            val p = WindowManager.LayoutParams(sl.width, sl.height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT)
            p.gravity = Gravity.TOP or Gravity.START
            p.x = sl.x; p.y = sl.y
            svc.wm.addView(w, p)
            web = w; lp = p
            w.loadUrl(Johnny3D.url(svc.prefs, overlay = true))
            svc.sprite?.stage3d = true
            svc.sprite?.invalidate()
            running = true; mode = ""; mouth = -1f; shown = true
            choreo.postFrameCallback(tick)
        } catch (e: Throwable) {
            CrashLog.record(svc, e, "Johnny in 3D")
            fail()
        }
    }

    fun hide() {
        running = false
        choreo.removeFrameCallback(tick)
        web?.let { w ->
            try { svc.wm.removeView(w) } catch (e: Throwable) { Swallow.note(e) }
            try { w.evaluateJavascript("capri.dispose&&capri.dispose()", null); w.destroy() } catch (e: Throwable) { Swallow.note(e) }
        }
        web = null; lp = null
        svc.sprite?.let { it.stage3d = false; it.invalidate() }
    }

    private fun fail() { broken = true; hide() }

    private fun follow() {
        val w = web ?: return
        val p = lp ?: return
        val sl = svc.spriteLp
        if (p.x != sl.x || p.y != sl.y || p.width != sl.width || p.height != sl.height) {
            p.x = sl.x; p.y = sl.y; p.width = sl.width; p.height = sl.height
            try { svc.wm.updateViewLayout(w, p) } catch (e: Throwable) { Swallow.note(e) }
        }
        val visible = !svc.hidden && svc.sprite?.visibility == View.VISIBLE
        if (visible != shown) {
            shown = visible
            w.visibility = if (visible) View.VISIBLE else View.INVISIBLE
            w.evaluateJavascript("capri.setVisible(${visible})", null)
        }
        if (!visible) return
        val lv = Voice.level
        val talking = lv > 0.03f
        val m = when { talking -> "talk"; svc.thinking -> "think"; else -> "idle" }
        val mo = if (talking) lv.coerceAtMost(1f) else 0f
        if (m != mode || kotlin.math.abs(mo - mouth) > 0.04f) {
            mode = m; mouth = mo
            w.evaluateJavascript("capri.setMouth($mo);capri.setMode('$m')", null)
        }
    }
}
