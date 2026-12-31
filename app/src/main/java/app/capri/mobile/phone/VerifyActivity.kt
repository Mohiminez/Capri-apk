package app.capri.mobile

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

// The site's "are you human?" page, shown to the person, who answers it. Capri only watches for the proof the site hands back and keeps it
// for the extension that was stopped. Nothing on the page is filled in or clicked by Capri.
class VerifyActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: String
    private lateinit var pkg: String
    private lateinit var agent: String
    private var before = ""
    private var finished = false
    private val main = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun clearance(url: String) = CookieManager.getInstance().getCookie(url).orEmpty().split(';').map { it.trim() }.firstOrNull { it.startsWith("cf_clearance=") }.orEmpty()

    // a new proof appearing means the person passed: close by itself
    private val watch = object : Runnable {
        override fun run() {
            if (finished) return
            val now = clearance(web.url ?: address)
            if (now.isNotEmpty() && now != before && web.progress >= 100) { done(); return }
            main.postDelayed(this, 1000)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = Prefs(this); L.init(prefs); Night.useFrom(prefs)
        address = intent.getStringExtra("url").orEmpty(); pkg = intent.getStringExtra("pkg").orEmpty()
        if (pkg.isEmpty() || !NetGate.allowedUrl(address)) { finish(); return }
        window.statusBarColor = Night.ground; window.navigationBarColor = Night.ground
        // the phone's own browser name, without the marks that say "inside an app"
        agent = WebSettings.getDefaultUserAgent(this).replace("; wv", "").replace(Regex("Version/\\S+ "), "")

        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.setBackgroundColor(Night.ground); root.fitsSystemWindows = true
        val bar = LinearLayout(this); bar.gravity = Gravity.CENTER_VERTICAL; bar.setPadding(dp(8), dp(8), dp(8), dp(4))
        fun button(label: String, click: () -> Unit) = TextView(this).apply {
            text = label; textSize = 14f; setTextColor(Night.cyan); setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Night.field); setStroke(dp(1), Night.rule) }
            setOnClickListener { click() }
        }
        bar.addView(button("\u2715") { finish() })
        val where = TextView(this); where.textSize = 12f; where.setTextColor(Night.white); where.maxLines = 1; where.setPadding(dp(10), 0, dp(10), 0)
        where.textDirection = TextView.TEXT_DIRECTION_LTR
        bar.addView(where, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(button("\u21BB") { web.reload() })
        bar.addView(button(L.t("\u2713 Done", "\u2713 خلصت")) { done() }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        root.addView(bar)
        root.addView(TextView(this).apply {
            text = L.t("Pass the site's check yourself. When the site opens normally, press Done.", "اعبر تحقق الموقع بنفسك. من يفتح الموقع طبيعي، اضغط خلصت.")
            textSize = 12f; setTextColor(Night.faint); setPadding(dp(12), 0, dp(12), dp(6))
        })
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); progress.max = 100
        root.addView(progress, LinearLayout.LayoutParams(-1, dp(3)))

        web = WebView(this)
        web.settings.javaScriptEnabled = true; web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false; web.settings.allowContentAccess = false
        web.settings.userAgentString = agent
        web.settings.useWideViewPort = true; web.settings.loadWithOverviewMode = true
        web.settings.builtInZoomControls = true; web.settings.displayZoomControls = false
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)      // the check is often a frame from another domain
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                // only public web pages; app links and local addresses go nowhere
                // (the check itself builds empty frames inside the page: those are left alone)
                if (!r.isForMainFrame && r.url.scheme in setOf("about", "data", "blob")) return false
                return !NetGate.allowedUrl(r.url.toString())
            }
            override fun onPageStarted(v: WebView, url: String, icon: android.graphics.Bitmap?) { where.text = BrowserKit.shown(url) }
        }
        web.webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) { progress.progress = p; progress.alpha = if (p >= 100) 0f else 1f }
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        before = clearance(address)
        where.text = BrowserKit.shown(address)
        web.loadUrl(address)
        main.postDelayed(watch, 2000)
    }

    private fun done() {
        if (finished) return
        finished = true
        CookieManager.getInstance().flush()
        var saved = false
        // the site may have moved us to another of its names: each keeps its own proof
        for (url in listOfNotNull(address, web.url).distinct())
            if (NetGate.allowedUrl(url) && SitePass.save(this, pkg, url, CookieManager.getInstance().getCookie(url).orEmpty(), agent)) saved = true
        Toast.makeText(this, if (saved) L.t("Check saved. Loading again...", "انحفظ التحقق. أحمّل من جديد...") else L.t("The site gave no check proof. Trying again anyway.", "الموقع ما أعطى إثبات تحقق. أجرب مرة ثانية على أي حال."), Toast.LENGTH_SHORT).show()
        ExtClient.lastCheck = null
        setResult(RESULT_OK)
        finish()
    }

    override fun onDestroy() {
        finished = true; main.removeCallbacksAndMessages(null)
        if (::web.isInitialized) { (web.parent as? ViewGroup)?.removeView(web); web.destroy() }
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (::web.isInitialized && web.canGoBack()) web.goBack() else finish() }

    companion object {
        fun intent(ctx: Context, pkg: String, url: String) = Intent(ctx, VerifyActivity::class.java).putExtra("pkg", pkg).putExtra("url", url)
    }
}
