package app.capri.mobile

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** A stage for Johnny in 3D. His mouth follows her voice level; the buttons play his gestures. */
class Johnny3DActivity : Activity() {
    private var web: WebView? = null
    private val ui = Handler(Looper.getMainLooper())
    private var alive = false

    private val pump = object : Runnable {
        override fun run() {
            if (!alive) return
            val lv = Voice.level
            val talking = lv > 0.03f
            web?.evaluateJavascript("capri.setMouth(${if (talking) lv.coerceAtMost(1f) else 0f});capri.setMode('${if (talking) "talk" else "idle"}')", null)
            ui.postDelayed(this, 90)
        }
    }

    private inner class Host {
        @JavascriptInterface fun event(what: String, extra: String) {
            if (what == "failed") ui.post {
                Toast.makeText(this@Johnny3DActivity, L.t("3D is not available on this phone (its web view cannot do it).", "الثلاثي الأبعاد مو متاح بهالجوال (الويب فيو ما يدعمه)."), Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val dp = resources.displayMetrics.density
        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#0B0B12")) }
        // a phone can be without a working WebView (being updated, or removed): say so instead of crashing
        val wv = try { WebView(this) } catch (e: Throwable) {
            Swallow.note(e)
            Toast.makeText(this, L.t("3D needs Android System WebView. Install or update it in the Play Store.", "الثلاثي الأبعاد يحتاج Android System WebView. ثبّته أو حدّثه من المتجر."), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        web = wv
        wv.setBackgroundColor(Color.TRANSPARENT)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mediaPlaybackRequiresUserGesture = true
        }
        wv.addJavascriptInterface(Host(), "CapriHost")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                Johnny3D.response(this@Johnny3DActivity, request.url) ?: Johnny3D.refusal()
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        root.addView(wv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        fun chip(text: String, click: () -> Unit) = TextView(this).apply {
            this.text = text; setTextColor(Color.WHITE); textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            setPadding((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (10 * dp).toInt())
            setBackgroundColor(Color.parseColor("#33FF0046")); setOnClickListener { click() }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins((4 * dp).toInt(), 0, (4 * dp).toInt(), 0) }
        }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding((8 * dp).toInt(), (6 * dp).toInt(), (8 * dp).toInt(), (10 * dp).toInt()) }
        for ((label, clip) in listOf(
            L.t("SHRUG", "هزّ كتوفه") to "shrug", L.t("POINT", "يأشر") to "point", L.t("BOW", "ينحني") to "bow",
            L.t("SNAP", "طقطقة") to "fingerSnap", L.t("GUITAR", "جيتار") to "guitar"
        )) bar.addView(chip(label) { web?.evaluateJavascript("capri.gesture('$clip')", null) })
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(bar) }
        val top = chip(L.t("BACK", "رجوع")) { finish() }
        root.addView(top, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { setMargins((10 * dp).toInt(), (28 * dp).toInt(), 0, 0) })
        root.addView(scroll, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        setContentView(root)
        wv.loadUrl(Johnny3D.url(this, Prefs(this)))
    }

    // one Johnny at a time: the floating body steps aside while he is on the stage
    private fun stage(open: Boolean) {
        Johnny3D.stageOpen = open
        if (CapriService.running) try { startService(android.content.Intent(this, CapriService::class.java).setAction(CapriService.ACT_STAGE)) } catch (e: Throwable) { Swallow.note(e) }
    }

    override fun onResume() { super.onResume(); alive = true; stage(true); web?.onResume(); web?.evaluateJavascript("capri.setVisible&&capri.setVisible(true)", null); ui.post(pump) }

    override fun onPause() { alive = false; stage(false); ui.removeCallbacksAndMessages(null); web?.evaluateJavascript("capri.setVisible&&capri.setVisible(false)", null); web?.onPause(); super.onPause() }

    override fun onDestroy() {
        alive = false; ui.removeCallbacksAndMessages(null)
        web?.let { (it.parent as? ViewGroup)?.removeView(it); it.evaluateJavascript("capri.dispose&&capri.dispose()", null); it.destroy() }
        web = null
        super.onDestroy()
    }
}
