package app.capri.mobile

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.PowerManager
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.WindowManager
import kotlin.math.abs

/**
 * Johnny's 3D body as the floating character: a transparent window with the 3D page, put right on top of her usual window and
 * moved and resized with it every frame. Her usual window stays underneath as the touch target (drag, tap) and draws nothing.
 *
 * - Until his first frame is drawn the usual picture stays, so he never disappears while loading; if loading fails or takes too
 *   long the picture simply stays.
 * - He turns to face the way he moves, sits on the edge when she perches, sits on the floor when she sleeps, and reacts when tapped.
 * - His mouth follows her voice; he takes his thinking pose while she thinks.
 * - Nothing is drawn while the screen is off, she is hidden, or the phone is locked.
 */
class Stage3D(private val svc: CapriService) {
    private var web: WebView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var running = false
    private var ready = false
    private var mode = ""
    private var mouth = -1f
    private var seat = ""
    private var yaw = 99f
    private var shown = true
    private var broken = false
    private var lastX = 0
    private var lastMove = 0L
    private var heading = 0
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
        val want = !broken && Characters.JOHNNY_READY && svc.prefs.getB("j3dFloat", true) && !Johnny3D.stageOpen &&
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
                @JavascriptInterface fun event(what: String, extra: String) {
                    when (what) {
                        "failed" -> svc.h.post { fail() }
                        "ready" -> svc.h.post { if (web === w) { ready = true; svc.sprite?.let { it.stage3d = true; it.invalidate() } } }
                    }
                }
            }, "CapriHost")
            w.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                    Johnny3D.response(svc, request.url) ?: Johnny3D.refusal()
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            }
            val box = box()
            val p = WindowManager.LayoutParams(box[2], box[3], WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT)
            p.gravity = Gravity.TOP or Gravity.START
            p.x = box[0]; p.y = box[1]
            svc.wm.addView(w, p)
            web = w; lp = p
            ready = false; mode = ""; mouth = -1f; seat = ""; yaw = 99f; shown = true; lastX = sl.x; heading = 0
            w.loadUrl(Johnny3D.url(svc, svc.prefs, overlay = true))
            running = true
            choreo.postFrameCallback(tick)
            // if he has not appeared in 25 seconds, keep the picture and give up for this run
            svc.h.postDelayed({ if (web === w && !ready) fail() }, 25_000L)
        } catch (e: Throwable) {
            CrashLog.record(svc, e, "Johnny in 3D")
            fail()
        }
    }

    private fun box(): IntArray = svc.spriteLp.let { Johnny3D.window(it.x, it.y, it.width, it.height, Johnny3D.size(svc.prefs.getI("j3dSize", 0))) }

    private var nextIdle = 0L

    fun hide() {
        running = false
        choreo.removeFrameCallback(tick)
        web?.let { w ->
            try { svc.wm.removeView(w) } catch (e: Throwable) { Swallow.note(e) }
            try { w.evaluateJavascript("capri.dispose&&capri.dispose()", null); w.destroy() } catch (e: Throwable) { Swallow.note(e) }
        }
        web = null; lp = null; ready = false
        svc.sprite?.let { it.stage3d = false; it.invalidate() }
    }

    private fun fail() { broken = true; hide() }

    /** She was tapped or poked: he reacts with a gesture. */
    fun react() {
        val w = web ?: return
        if (!ready) return
        val g = listOf("shrug", "point", "fingerSnap", "bow").random()
        w.evaluateJavascript("capri.gesture('$g')", null)
    }

    private fun follow() {
        val w = web ?: return
        val p = lp ?: return
        val sl = svc.spriteLp
        val (bx, by, bw, bh) = box()
        if (p.x != bx || p.y != by || p.width != bw || p.height != bh) {
            p.x = bx; p.y = by; p.width = bw; p.height = bh
            try { svc.wm.updateViewLayout(w, p) } catch (e: Throwable) { Swallow.note(e) }
        }
        if (!ready) return
        val pm = svc.getSystemService(PowerManager::class.java)
        val visible = !svc.hidden && svc.sprite?.visibility == View.VISIBLE && (pm?.isInteractive ?: true)
        if (visible != shown) {
            shown = visible
            w.visibility = if (visible) View.VISIBLE else View.INVISIBLE
            w.evaluateJavascript("capri.setVisible(${visible})", null)
        }
        if (!visible) return

        // which way is he going? (turn only after real movement, and come back to face you a moment after he stops)
        val now = android.os.SystemClock.uptimeMillis()
        val dx = sl.x - lastX
        lastX = sl.x
        if (abs(dx) >= 2) { heading = if (dx > 0) 1 else -1; lastMove = now }
        val face = if (now - lastMove < 450) heading * 0.8f else 0f
        if (abs(face - yaw) > 0.01f) { yaw = face; w.evaluateJavascript("capri.setYaw($face)", null) }

        val sit = when { svc.asleep -> "sit-floor"; svc.perched -> "sit-edge"; else -> "" }
        if (sit != seat) { seat = sit; w.evaluateJavascript("capri.setSeated('$sit')", null) }

        val lv = Voice.level
        val talking = lv > 0.03f
        val m = when { talking -> "talk"; svc.cloudListening || svc.recognizer != null -> "listen"; svc.thinking -> "think"; else -> "idle" }
        if (m != "idle" || sit.isNotEmpty() || nextIdle == 0L) nextIdle = now + (20_000L..50_000L).random()
        else if (now >= nextIdle) {
            nextIdle = now + (20_000L..50_000L).random()
            if (svc.prefs.getB("j3dIdle", true) && !svc.prefs.getB("lowPower", false)) react()
        }
        val mo = if (talking) lv.coerceAtMost(1f) else 0f
        if (m != mode || abs(mo - mouth) > 0.04f) {
            mode = m; mouth = mo
            w.evaluateJavascript("capri.setMouth($mo);capri.setMode('$m')", null)
        }
    }
}
