package app.capri.mobile

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Her own browser: tabs, bookmarks, history, find in page, desktop mode, downloads, an ad blocker, and a panel where she answers about
 * the page without ever leaving it.
 */
class BrowserActivity : Activity() {
    private class Tab(var web: WebView) {
        var url = ""           // empty on the start page
        var title = ""
        var loading = false
        var progress = 100
        var failed: String? = null
    }

    private val prefs by lazy { Prefs(this) }
    private val brain by lazy { Brain(applicationContext, prefs) }
    private val tabs = ArrayList<Tab>()
    private var cur = 0
    private val tab get() = tabs[cur]

    private lateinit var bar: EditText
    private lateinit var lock: TextView
    private lateinit var reload: TextView
    private lateinit var prog: ProgressBar
    private lateinit var stage: FrameLayout
    private lateinit var errorView: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var findBar: LinearLayout
    private lateinit var findBox: EditText
    private lateinit var findCount: TextView
    private lateinit var tabsBtn: TextView
    private lateinit var top: LinearLayout
    private lateinit var bottom: LinearLayout
    private lateinit var panel: LinearLayout
    private lateinit var panelScroll: ScrollView
    private lateinit var talk: LinearLayout
    private lateinit var ask: EditText
    private lateinit var fullHolder: FrameLayout
    private var fullCallback: WebChromeClient.CustomViewCallback? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    private val thread = ArrayList<Pair<String, String>>()
    private var waiting = false
    private var round = 0          // a new question or a closed panel makes older answers stale
    private var tall = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun shape(fill: Int, stroke: Int, radius: Int = 10) = GradientDrawable().apply { cornerRadius = dp(radius).toFloat(); setColor(fill); setStroke(dp(1), stroke) }

    private fun key(text: String, size: Float = 16f, click: () -> Unit): TextView = TextView(this).apply {
        this.text = text; textSize = size; typeface = Typeface.DEFAULT_BOLD; setTextColor(Night.cyan); gravity = Gravity.CENTER
        minWidth = dp(40); minHeight = dp(40); setPadding(dp(6), dp(4), dp(6), dp(4))
        setOnClickListener { click() }
    }

    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun field(hintText: String) = EditText(this).apply {
        hint = hintText; setHintTextColor(Night.faint); setTextColor(Night.white); textSize = 14f; setSingleLine()
        background = shape(Night.field, Night.rule, 20); setPadding(dp(14), dp(8), dp(14), dp(8))
    }

    // ---- building the screen ----

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        L.init(prefs); Night.useFrom(prefs)
        window.statusBarColor = Night.ground; window.navigationBarColor = Night.ground

        val root = column(); root.setBackgroundColor(Night.ground); root.fitsSystemWindows = true

        top = row(); top.setPadding(dp(8), dp(6), dp(4), dp(4))
        lock = TextView(this).apply { textSize = 13f; setPadding(0, 0, dp(4), 0) }
        top.addView(lock)
        bar = field(L.t("Search or type a site", "ابحث أو اكتب موقع")).apply {
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSelectAllOnFocus(true)
            setOnEditorActionListener { v, _, _ -> go(v.text.toString()); true }
            setOnFocusChangeListener { _, on -> if (tabs.isNotEmpty()) setText(if (on) tab.url else BrowserKit.shown(tab.url)); if (on) selectAll() }
        }
        top.addView(bar, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reload = key("\u21BB", 20f) { if (tab.loading) tab.web.stopLoading() else retry() }
        top.addView(reload)
        top.addView(key("\u22EE", 22f) { menu() })
        root.addView(top)

        prog = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progressTintList = android.content.res.ColorStateList.valueOf(Night.cyan) }
        root.addView(prog, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))

        findBar = row(); findBar.visibility = View.GONE; findBar.setPadding(dp(8), dp(2), dp(4), dp(2))
        findBox = field(L.t("Find on this page", "دوّر بالصفحة"))
        findBox.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { tab.web.findAllAsync(s.toString()) }
        })
        findBar.addView(findBox, LinearLayout.LayoutParams(0, -2, 1f))
        findCount = TextView(this).apply { textSize = 11f; setTextColor(Night.faint); setPadding(dp(6), 0, 0, 0) }
        findBar.addView(findCount)
        findBar.addView(key("\u25B2", 14f) { tab.web.findNext(false) })
        findBar.addView(key("\u25BC", 14f) { tab.web.findNext(true) })
        findBar.addView(key("\u2715") { closeFind() })
        root.addView(findBar)

        stage = FrameLayout(this)
        errorView = column(); errorView.gravity = Gravity.CENTER; errorView.setBackgroundColor(Night.ground); errorView.visibility = View.GONE; errorView.isClickable = true
        errorText = TextView(this).apply { setTextColor(Night.white); textSize = 15f; gravity = Gravity.CENTER; setPadding(dp(24), 0, dp(24), dp(14)) }
        errorView.addView(errorText)
        errorView.addView(key(L.t("TRY AGAIN", "جرّب مرة ثانية"), 14f) { retry() }.apply { background = shape(Night.field, Night.cyan); setPadding(dp(18), dp(8), dp(18), dp(8)) },
            LinearLayout.LayoutParams(-2, -2))
        stage.addView(errorView, FrameLayout.LayoutParams(-1, -1))
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(buildPanel(), LinearLayout.LayoutParams(-1, 0, 0f))

        bottom = row(); bottom.setPadding(dp(6), dp(2), dp(6), dp(4))
        fun nav(v: View) = bottom.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
        nav(key("\u25C0") { if (tab.web.canGoBack()) tab.web.goBack() })
        nav(key("\u25B6") { if (tab.web.canGoForward()) tab.web.goForward() })
        nav(key("\u2302", 22f) { home() })
        tabsBtn = key("1", 13f) { tabList() }
        val box = FrameLayout(this)
        tabsBtn.background = shape(Night.ground, Night.cyan, 6); tabsBtn.minWidth = dp(28); tabsBtn.minHeight = dp(28)
        box.addView(tabsBtn, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
        box.setOnClickListener { tabList() }
        nav(box)
        val capri = key(L.t("\u25C9 CAPRI", "\u25C9 كابري"), 13f) { if (panel.visibility == View.VISIBLE) closePanel() else openPanel() }
        capri.background = shape(Night.deep, Night.cyan, 18)
        bottom.addView(capri, LinearLayout.LayoutParams(0, -2, 1.7f))
        root.addView(bottom)

        fullHolder = FrameLayout(this); fullHolder.setBackgroundColor(0xFF000000.toInt()); fullHolder.visibility = View.GONE
        val screen = FrameLayout(this); screen.addView(root, -1, -1); screen.addView(fullHolder, -1, -1)
        setContentView(screen)

        val target = intent.getStringExtra("target").orEmpty()
        val last = prefs.getS("browserTabs", "").split('\n').filter { it.startsWith("http") }.takeLast(5)
        last.forEach { newTab(it, show = false) }
        if (target.isNotBlank()) newTab(target) else if (tabs.isEmpty()) newTab("") else select((prefs.getI("browserCur", tabs.size - 1)).coerceIn(0, tabs.size - 1))
        openNextComic()
    }

    private fun buildPanel(): View {
        panel = column(); panel.visibility = View.GONE
        panel.background = shape(Night.field, Night.cyan, 14); panel.setPadding(dp(10), dp(4), dp(10), dp(8))
        val head = row()
        head.addView(TextView(this).apply { text = L.t("CAPRI \u00B7 this page", "كابري \u00B7 هالصفحة"); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Night.cyan) }, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(key("\u21D5") { tall = !tall; sizePanel() })
        head.addView(key(L.t("NEW", "جديد"), 11f) { round++; waiting = false; thread.clear(); talk.removeAllViews() })
        head.addView(key("\u2715") { closePanel() })
        panel.addView(head)
        talk = column()
        panelScroll = ScrollView(this); panelScroll.addView(talk, -1, -2)
        panel.addView(panelScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val chips = row()
        fun chip(label: String, go: () -> Unit) {
            val c = key(label, 12f, go); c.background = shape(Night.ground, Night.rule, 16); c.minHeight = dp(32); c.setPadding(dp(12), dp(4), dp(12), dp(4))
            chips.addView(c, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        }
        chip(L.t("Sum up", "لخّصي")) { question(L.t("Sum this page up.", "لخّصي لي هالصفحة.")) }
        chip(L.t("Explain", "اشرحي")) { question(L.t("Explain this to me simply.", "اشرحي لي هذا ببساطة.")) }
        chip(L.t("Translate", "ترجمي")) { question(L.t("Translate the main part into my language.", "ترجمي أهم الكلام للعربي.")) }
        chip(L.t("Look \uD83D\uDC41", "شوفي \uD83D\uDC41")) { question(L.t("What do you see on my screen here?", "وش تشوفين بالصورة اللي قدامك؟"), withPicture = true) }
        chip(L.t("Is it safe?", "الموقع آمن؟")) { question(L.t("Does this page look like a scam or unsafe? Why?", "هل هالصفحة تبين نصب أو مو آمنة؟ وليش؟")) }
        panel.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4); bottomMargin = dp(4) })
        val line = row()
        ask = field(L.t("Ask her about this page, or anything", "اسألها عن الصفحة أو أي شي"))
        ask.imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        ask.setOnEditorActionListener { _, _, _ -> sendTyped(); true }
        line.addView(ask, LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(key("\u27A4", 18f) { sendTyped() })
        panel.addView(line)
        return panel
    }

    // ---- tabs ----

    @SuppressLint("SetJavaScriptEnabled")
    private fun makeWeb(): WebView {
        val w = WebView(this)
        w.setBackgroundColor(Night.ground)
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.setSupportZoom(true); s.builtInZoomControls = true; s.displayZoomControls = false
        s.useWideViewPort = true; s.loadWithOverviewMode = true
        s.allowFileAccess = false; s.allowContentAccess = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.setSupportMultipleWindows(true)
        s.userAgentString = userAgent(prefs.getB("browserDesktop", false))
        s.textZoom = prefs.getI("browserZoom", 100)
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, false)
        w.webViewClient = client()
        w.webChromeClient = chrome()
        w.setFindListener { at, count, done -> if (done) findCount.text = if (count == 0) "0" else "${at + 1}/$count" }
        w.setDownloadListener { url, agent, disposition, mime, size -> download(url, agent, disposition, mime, size) }
        w.setOnLongClickListener { longPress(w) }
        return w
    }

    private fun userAgent(desktop: Boolean): String {
        val base = WebSettings.getDefaultUserAgent(this).replace("; wv", "").replace(Regex("Version/\\S+ "), "")
        return if (!desktop) base else base.replace(Regex("\\([^)]*\\)"), "(X11; Linux x86_64)").replace("Mobile ", "")
    }

    private fun newTab(target: String, show: Boolean = true): Tab? {
        if (tabs.size >= 8) { toast(L.t("That is a lot of tabs. Close one first.", "التبويبات كثيرة. سكّر واحد أول.")); return null }
        val t = Tab(makeWeb())
        t.web.visibility = View.GONE
        tabs.add(t)
        stage.addView(t.web, 0, FrameLayout.LayoutParams(-1, -1))
        if (target == POPUP) Unit else if (target.isBlank()) startPage(t) else load(t, BrowserKit.toUrl(target, prefs.getI("browserEngine", 0)))
        if (show) select(tabs.size - 1)
        return t
    }

    private fun select(i: Int) {
        cur = i
        tabs.forEachIndexed { n, t -> t.web.visibility = if (n == i) View.VISIBLE else View.GONE; if (n == i) t.web.onResume() else t.web.onPause() }
        closeFind()
        refresh()
    }

    private fun closeTab(i: Int) {
        val t = tabs.removeAt(i)
        stage.removeView(t.web); t.web.destroy()
        if (tabs.isEmpty()) newTab("") else select((if (i < cur) cur - 1 else cur).coerceIn(0, tabs.size - 1))
    }

    private fun tabList() {
        val names = tabs.mapIndexed { n, t -> (if (n == cur) "\u25CF " else "") + t.title.ifBlank { if (t.url.isEmpty()) L.t("Start page", "صفحة البداية") else BrowserKit.shown(t.url) } }
        darkDialog(AlertDialog.Builder(this).setTitle(L.t("Tabs (hold to close)", "التبويبات (اضغط مطوّل للإغلاق)"))
            .setItems(names.toTypedArray()) { _, i -> select(i) }
            .setPositiveButton(L.t("New tab", "تبويب جديد")) { _, _ -> newTab("") }
            .setNegativeButton(L.t("Close this tab", "سكّر هذا")) { _, _ -> closeTab(cur) }
            .create().also { d -> d.setOnShowListener { d.listView.setOnItemLongClickListener { _, _, i, _ -> d.dismiss(); closeTab(i); tabList(); true } } })
    }

    // ---- loading ----

    private fun load(t: Tab, url: String) {
        if (url.isEmpty()) return
        t.failed = null; t.url = url; t.title = ""
        t.web.loadUrl(url)
    }

    private fun go(raw: String) {
        val url = BrowserKit.toUrl(raw, prefs.getI("browserEngine", 0))
        if (url.isEmpty()) return
        hideKeys(bar); bar.clearFocus()
        load(tab, url)
        refresh()
    }

    private fun retry() {
        val t = tab
        val u = t.failed ?: t.url
        t.failed = null
        if (u.isEmpty()) startPage(t) else t.web.loadUrl(u)
        refresh()
    }

    private fun home() { startPage(tab); refresh() }

    private fun startPage(t: Tab) {
        t.url = ""; t.title = ""; t.failed = null
        t.web.loadDataWithBaseURL(HOME, startHtml(), "text/html", "UTF-8", HOME)
    }

    private fun startHtml() = BrowserKit.startPage(L.ar, prefs.getI("browserEngine", 0), marks(), history(), Night.ground, Night.field, Night.cyan, Night.white)

    private fun refresh() {
        if (tabs.isEmpty()) return
        val t = tab
        if (!bar.hasFocus()) bar.setText(BrowserKit.shown(t.url))
        lock.text = when { t.url.startsWith("https://") -> "\uD83D\uDD12"; t.url.startsWith("http://") -> "\u26A0"; else -> "" }
        lock.setTextColor(Night.amber)
        reload.text = if (t.loading) "\u2715" else "\u21BB"
        prog.progress = t.progress; prog.visibility = if (t.loading && t.progress < 100) View.VISIBLE else View.INVISIBLE
        tabsBtn.text = tabs.size.toString()
        errorView.visibility = if (t.failed != null) View.VISIBLE else View.GONE
    }

    private fun fail(t: Tab, url: String, why: String) {
        t.failed = url; t.loading = false
        if (t === tabs.getOrNull(cur)) { errorText.text = why + "\n" + BrowserKit.shown(url); refresh() }
    }

    private fun tabOf(v: WebView) = tabs.firstOrNull { it.web === v }

    private fun client() = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
            val u = r.url.toString()
            if (u.startsWith("http://") || u.startsWith("https://")) return false
            // another app's address (phone, mail, a store link): only when you tapped, and only after you say yes
            if (r.hasGesture()) leave(u)
            return true
        }

        override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
            // going back to the start page can ask for it again: serve it from here, it is not a real address
            if (r.url.toString() == HOME) return WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(startHtml().toByteArray()))
            if (r.isForMainFrame || !prefs.getB("browserNoAds", true) || !BrowserKit.isAd(r.url.host ?: "")) return null
            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
        }

        override fun onPageStarted(v: WebView, url: String, icon: Bitmap?) {
            val t = tabOf(v) ?: return
            t.url = if (url.startsWith("http") && !url.startsWith(HOME)) url else ""
            t.title = ""; t.failed = null; t.loading = true; t.progress = 5
            if (t === tab) refresh()
            comicLoaded(v)
        }

        override fun doUpdateVisitedHistory(v: WebView, url: String, isReload: Boolean) {
            val t = tabOf(v) ?: return
            if (url.startsWith("http") && !url.startsWith(HOME)) t.url = url else t.url = ""
            if (t === tab) refresh()
        }

        override fun onPageFinished(v: WebView, url: String) {
            val t = tabOf(v) ?: return
            t.loading = false; t.progress = 100; t.title = if (t.url.isEmpty()) "" else v.title.orEmpty()
            if (t.failed == null && t.url.isNotEmpty()) saveHistory(BrowserKit.add(history(), BrowserKit.Page(t.title, t.url, System.currentTimeMillis())))
            if (t === tab) refresh()
        }

        override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
            if (r.isForMainFrame) tabOf(v)?.let { fail(it, r.url.toString(), L.t("I couldn't load that page. Check the connection.", "ما قدرت أفتح الصفحة. تأكد من النت.")) }
        }

        override fun onReceivedSslError(v: WebView, h: SslErrorHandler, e: SslError) {
            h.cancel()
            val t = tabOf(v) ?: return
            if (e.url == t.url) fail(t, e.url, L.t("This site's security certificate is wrong, so I stopped.", "شهادة أمان الموقع غلط، فوقّفت."))
        }

        // without this, a page that crashes the web engine takes the whole app down with it
        override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
            val i = tabs.indexOfFirst { it.web === v }
            if (i < 0) return true
            val url = tabs[i].url
            stage.removeView(v); v.destroy()
            val fresh = makeWeb()
            tabs[i].web = fresh
            stage.addView(fresh, 0, FrameLayout.LayoutParams(-1, -1))
            if (url.isEmpty()) startPage(tabs[i]) else fail(tabs[i], url, L.t("That page crashed.", "الصفحة طاحت."))
            select(cur)
            if (i == cur && url.isNotEmpty()) refresh()
            return true
        }
    }

    private fun chrome() = object : WebChromeClient() {
        override fun onProgressChanged(v: WebView, p: Int) { val t = tabOf(v) ?: return; t.progress = p; if (t === tab) refresh() }
        override fun onReceivedTitle(v: WebView, title: String?) { val t = tabOf(v) ?: return; if (t.url.isNotEmpty()) t.title = title.orEmpty() }

        override fun onCreateWindow(v: WebView, isDialog: Boolean, gesture: Boolean, msg: Message): Boolean {
            if (!gesture) return false                                  // pop-ups you did not ask for stay shut
            val t = newTab(POPUP) ?: return false
            (msg.obj as WebView.WebViewTransport).webView = t.web
            msg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) { val i = tabs.indexOfFirst { it.web === window }; if (i >= 0) closeTab(i) }

        override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
            fileCallback?.onReceiveValue(null); fileCallback = cb
            return try { startActivityForResult(params.createIntent(), PICK_FILE); true } catch (e: Exception) { fileCallback = null; false }
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (fullCallback != null) { callback.onCustomViewHidden(); return }
            fullCallback = callback; fullHolder.addView(view, -1, -1); fullHolder.visibility = View.VISIBLE
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }

        override fun onHideCustomView() { leaveFullscreen() }
    }

    private fun leaveFullscreen() {
        val cb = fullCallback ?: return
        fullCallback = null; fullHolder.removeAllViews(); fullHolder.visibility = View.GONE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        cb.onCustomViewHidden()
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (request != PICK_FILE) return
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data)); fileCallback = null
    }

    private fun leave(url: String) {
        val i = try {
            if (url.startsWith("intent:")) Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply { component = null; selector = null; addCategory(Intent.CATEGORY_BROWSABLE) }
            else if (url.substringBefore(':') in setOf("tel", "mailto", "sms", "geo", "market", "whatsapp", "tg")) Intent(Intent.ACTION_VIEW, Uri.parse(url))
            else return
        } catch (e: Exception) { Swallow.note(e); return }
        darkDialog(AlertDialog.Builder(this).setMessage(L.t("Open this in another app?\n", "أفتح هذا بتطبيق ثاني؟\n") + url.take(100))
            .setPositiveButton(L.t("Open", "افتح")) { _, _ -> try { i.flags = Intent.FLAG_ACTIVITY_NEW_TASK; startActivity(i) } catch (e: Exception) { toast(L.t("No app can open it.", "ما في تطبيق يفتحه.")) } }
            .setNegativeButton(L.t("No", "لا"), null).create())
    }

    private fun download(url: String, agent: String, disposition: String?, mime: String?, size: Long) {
        if (!url.startsWith("http")) { toast(L.t("I can't download that kind of link.", "ما أقدر أنزّل هالنوع من الروابط.")); return }
        val name = URLUtil.guessFileName(url, disposition, mime)
        val mb = if (size > 0) " (%.1f MB)".format(size / 1_000_000.0) else ""
        darkDialog(AlertDialog.Builder(this).setMessage(L.t("Download ", "أنزّل ") + name + mb + L.t("?", "؟"))
            .setPositiveButton(L.t("Download", "نزّل")) { _, _ ->
                try {
                    val r = DownloadManager.Request(Uri.parse(url)).setTitle(name)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .addRequestHeader("User-Agent", agent)
                    CookieManager.getInstance().getCookie(url)?.let { r.addRequestHeader("Cookie", it) }
                    if (mime != null) r.setMimeType(mime)
                    if (Build.VERSION.SDK_INT >= 29) r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                    else r.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, name)
                    (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(r)
                    toast(L.t("Downloading. See the notification.", "جاري التنزيل. شوف الإشعارات."))
                } catch (e: Exception) { Swallow.note(e); toast(L.t("The download failed.", "ما زبط التنزيل.")) }
            }.setNegativeButton(L.t("No", "لا"), null).create())
    }

    private fun longPress(w: WebView): Boolean {
        val hit = w.hitTestResult
        val link = hit.extra ?: return false
        val isLink = hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
        val isImage = hit.type == WebView.HitTestResult.IMAGE_TYPE
        if ((!isLink && !isImage) || !link.startsWith("http")) return false
        if (hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
            // for a picture inside a link the hit is the picture's address; the page has to be asked for the link itself
            val h = android.os.Handler(android.os.Looper.getMainLooper()) { m -> if (!isDestroyed) linkMenu(m.data.getString("url")?.takeIf { it.startsWith("http") } ?: link, picture = link); true }
            w.requestFocusNodeHref(h.obtainMessage())
        } else linkMenu(link, picture = if (isImage) link else null)
        return true
    }

    private fun linkMenu(link: String, picture: String? = null) {
        val entries = ArrayList<Pair<String, () -> Unit>>()
        if (picture != null) entries.add(L.t("Translate this picture", "ترجم هالصورة") to { linkImage(picture) })
        entries.add(L.t("Open in a new tab", "افتح بتبويب جديد") to { newTab(link); Unit })
        entries.add(L.t("Copy address", "انسخ العنوان") to { copy(link) })
        entries.add(L.t("Share", "شارك") to { share(link) })
        darkDialog(AlertDialog.Builder(this).setTitle(BrowserKit.shown(link)).setItems(entries.map { it.first }.toTypedArray()) { _, i -> entries[i].second() }.create())
    }

    private fun copy(s: String) { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", s)); toast(L.t("Copied.", "انتسخ.")) }
    private fun share(s: String) = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s), null))

    // ---- bookmarks, history, menu ----

    private fun marks() = BrowserKit.decode(prefs.getS("browserMarks", ""))
    private fun history() = BrowserKit.decode(prefs.getS("browserHistory", ""))
    private fun saveMarks(l: List<BrowserKit.Page>) = prefs.putS("browserMarks", BrowserKit.encode(l))
    private fun saveHistory(l: List<BrowserKit.Page>) = prefs.putS("browserHistory", BrowserKit.encode(l))

    private fun menu() {
        val url = tab.url
        val marked = marks().any { it.url == url }
        val desktop = prefs.getB("browserDesktop", false)
        val noAds = prefs.getB("browserNoAds", true)
        val entries = ArrayList<Pair<String, () -> Unit>>()
        entries.add(L.t("New tab", "تبويب جديد") to { newTab(""); Unit })
        if (url.isNotEmpty()) entries.add((if (marked) L.t("Remove bookmark", "شيل من المفضلة") else L.t("Add bookmark", "أضف للمفضلة")) to {
            saveMarks(if (marked) BrowserKit.remove(marks(), url) else BrowserKit.add(marks(), BrowserKit.Page(tab.title, url, System.currentTimeMillis())))
            toast(if (marked) L.t("Removed.", "انشالت.") else L.t("Saved.", "انحفظت."))
        })
        entries.add(L.t("Bookmarks", "المفضلة") to { pages(L.t("Bookmarks", "المفضلة"), marks()) })
        entries.add(L.t("History", "السجل") to { pages(L.t("History", "السجل"), history()) })
        if (url.isNotEmpty()) {
            entries.add(L.t("Find on page", "دوّر بالصفحة") to { findBar.visibility = View.VISIBLE; findBox.requestFocus(); showKeys(findBox) })
            entries.add(L.t("Translate manga / manhwa", "ترجم المانجا / المانهوا") to { translateComic() })
            entries.add(L.t("Add this series to my manga library", "أضف هالمانجا لمكتبتي") to {
                ShelfActivity.followPage = url
                startActivity(Intent(this, ShelfActivity::class.java))
            })
            entries.add(L.t("Share", "شارك") to { share(url) })
            entries.add(L.t("Copy address", "انسخ العنوان") to { copy(url) })
            entries.add(L.t("Open in the phone's browser", "افتح بمتصفح الجوال") to {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { Swallow.note(e) }
            })
        }
        entries.add((if (desktop) L.t("Mobile site", "نسخة الجوال") else L.t("Desktop site", "نسخة الكمبيوتر")) to {
            prefs.putB("browserDesktop", !desktop); tabs.forEach { it.web.settings.userAgentString = userAgent(!desktop) }; retry()
        })
        entries.add(L.t("Text size", "حجم الخط") to { textSize() })
        entries.add((if (noAds) L.t("Ad blocker: on", "حاجب الإعلانات: شغّال") else L.t("Ad blocker: off", "حاجب الإعلانات: طافي")) to { prefs.putB("browserNoAds", !noAds); retry() })
        entries.add((L.t("Search engine: ", "محرك البحث: ") + BrowserKit.engine(prefs.getI("browserEngine", 0)).name) to { engineList() })
        entries.add(L.t("Clear history and cookies", "امسح السجل والكوكيز") to { clearData() })
        darkDialog(AlertDialog.Builder(this).setItems(entries.map { it.first }.toTypedArray()) { _, i -> entries[i].second() }.create())
    }

    // The comic pages of the open site go to the reader. Lazy sites keep the real address in data-src; a canvas reader has none, so the screen itself is sent.
    private fun translateComic() {
        val t = tab
        val js = "(function(){var out=[],seen={};function add(u){if(!u)return;try{u=new URL(u,location.href).href}catch(e){return}" +
            "if(u.indexOf('http')===0&&!seen[u]){seen[u]=1;out.push(u)}}" +
            "var all=document.images;for(var i=0;i<all.length&&out.length<250;i++){var m=all[i];" +
            "var lazy=m.getAttribute('data-src')||m.getAttribute('data-lazy-src')||m.getAttribute('data-original')||m.getAttribute('data-url');" +
            "var big=(m.naturalWidth>=400&&m.naturalHeight>=300)||m.getBoundingClientRect().width>=window.innerWidth*0.6;" +
            "if(lazy&&(big||m.naturalWidth<50))add(lazy.trim());else if(big||(!m.naturalWidth&&m.getAttribute('loading')==='lazy'))add(m.currentSrc||m.src)}" +
            "var next='';var rel=document.querySelector('a[rel~=next],link[rel~=next]');if(rel&&rel.href)next=rel.href;" +
            "var words=/^\\s*(next( chapter| ep(isode)?)?|chapter suivant|siguiente|الفصل التالي|التالي|다음 ?화?|次の話|次へ|下一[章话話])\\s*[>\u203A\u00BB\u2192\u2190\u00AB<]*\\s*$/i;" +
            "var as=document.querySelectorAll('a[href]');for(var j=0;!next&&j<as.length;j++){var x=as[j];" +
            "if(words.test(x.textContent||'')||words.test(x.getAttribute('aria-label')||'')||/next[-_ ]?(chap|ep)/i.test(x.className+' '+x.id))next=x.href}" +
            "if(next.indexOf('http')!==0||next.split('#')[0]===location.href.split('#')[0])next='';return JSON.stringify([out,next])})()"
        t.web.evaluateJavascript(js) { raw ->
            if (isDestroyed) return@evaluateJavascript
            val urls = ArrayList<String>()
            var after = ""
            try {
                val both = org.json.JSONArray(org.json.JSONArray("[$raw]").getString(0))
                val a = both.getJSONArray(0); after = both.getString(1)
                for (i in 0 until a.length()) urls.add(a.getString(i))
            } catch (e: Exception) { Swallow.note(e) }
            val go = Intent(this, MangaActivity::class.java)
            if (urls.isNotEmpty()) { MangaActivity.handoff = urls to t.url; MangaActivity.next = after; go.putExtra("fromBrowser", true) }
            else {
                val shot = snapshot() ?: run { toast(L.t("I couldn't find any pages here.", "ما لقيت صفحات هنا.")); return@evaluateJavascript }
                val f = java.io.File(cacheDir, "manga-shot.jpg")
                try { f.writeBytes(android.util.Base64.decode(shot, android.util.Base64.NO_WRAP)) } catch (e: Exception) { Swallow.note(e); return@evaluateJavascript }
                go.putExtra("shot", f.path)
            }
            startActivity(go)
        }
    }

    // "Next chapter" in the reader comes back here: open it, give the page a moment to fill in, and hand its pictures over.
    private var comicWanted = ""

    private fun openNextComic() {
        val url = nextComic ?: return
        nextComic = null
        comicWanted = url
        load(tab, url); refresh()
    }

    private fun comicLoaded(web: WebView) {
        if (comicWanted.isEmpty() || web !== tab.web) return
        comicWanted = ""
        web.postDelayed({ if (!isDestroyed && web === tab.web) translateComic() }, 2500L)
    }

    private fun linkImage(src: String) {
        MangaActivity.handoff = listOf(src) to tab.url
        startActivity(Intent(this, MangaActivity::class.java).putExtra("fromBrowser", true))
    }

    private fun pages(title: String, list: List<BrowserKit.Page>) {
        if (list.isEmpty()) { toast(L.t("Nothing there yet.", "ما في شي للحين.")); return }
        darkDialog(AlertDialog.Builder(this).setTitle(title)
            .setItems(list.map { it.title.ifBlank { it.url } + "\n" + BrowserKit.shown(it.url) }.toTypedArray()) { _, i -> load(tab, list[i].url); refresh() }
            .setNegativeButton(L.t("Close", "سكّر"), null).create())
    }

    private fun textSize() {
        val sizes = intArrayOf(80, 90, 100, 115, 130, 150, 175)
        darkDialog(AlertDialog.Builder(this).setItems(sizes.map { "$it%" }.toTypedArray()) { _, i ->
            prefs.putI("browserZoom", sizes[i]); tabs.forEach { it.web.settings.textZoom = sizes[i] }
        }.create())
    }

    private fun engineList() {
        darkDialog(AlertDialog.Builder(this).setItems(BrowserKit.engines.map { it.name }.toTypedArray()) { _, i ->
            prefs.putI("browserEngine", i); if (tab.url.isEmpty()) home()
        }.create())
    }

    private fun clearData() {
        darkDialog(AlertDialog.Builder(this).setMessage(L.t("Clear history, cookies and site data? Bookmarks stay.", "أمسح السجل والكوكيز وبيانات المواقع؟ المفضلة تبقى."))
            .setPositiveButton(L.t("Clear", "امسح")) { _, _ ->
                prefs.putS("browserHistory", "")
                CookieManager.getInstance().removeAllCookies(null); WebStorage.getInstance().deleteAllData()
                tabs.forEach { it.web.clearCache(true); it.web.clearHistory() }
                home()
            }.setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    private fun closeFind() {
        if (findBar.visibility != View.VISIBLE) return
        findBar.visibility = View.GONE; findBox.setText(""); findCount.text = ""; tabs.getOrNull(cur)?.web?.clearMatches(); hideKeys(findBox)
    }

    private fun hideKeys(v: View) { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0) }
    private fun showKeys(v: View) { v.post { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(v, 0) } }

    // ---- asking her, right here ----

    private fun sizePanel() {
        val lp = panel.layoutParams as LinearLayout.LayoutParams
        lp.weight = if (tall) 2.6f else 1.1f
        panel.layoutParams = lp
    }

    private fun openPanel() {
        panel.visibility = View.VISIBLE; sizePanel()
        if (talk.childCount == 0) say(L.t("Ask me anything about this page. I'll stay right here.", "اسألني عن أي شي بالصفحة. أنا هنا وما راح أطلعك."))
    }

    private fun closePanel() {
        round++; waiting = false
        panel.visibility = View.GONE
        (panel.layoutParams as LinearLayout.LayoutParams).weight = 0f
        hideKeys(ask)
    }

    private fun say(text: String, mine: Boolean = false): TextView {
        val t = TextView(this)
        t.text = text; t.textSize = 14.5f; t.setTextColor(Night.white); t.setLineSpacing(0f, 1.15f)
        t.background = shape(if (mine) Night.deep else Night.ground, if (mine) Night.rule else Night.alpha(Night.rose, 170), 12)
        t.setPadding(dp(12), dp(7), dp(12), dp(7))
        t.setOnLongClickListener { copy(t.text.toString()); true }
        talk.addView(t, LinearLayout.LayoutParams(-2, -2).apply { gravity = if (mine) Gravity.END else Gravity.START; setMargins(if (mine) dp(30) else 0, dp(3), if (mine) 0 else dp(30), dp(3)) })
        down()
        return t
    }

    private fun down() = panelScroll.post { panelScroll.fullScroll(View.FOCUS_DOWN) }

    private fun sendTyped() {
        val q = ask.text.toString().trim()
        if (q.isEmpty() || waiting) return
        ask.setText(""); hideKeys(ask)
        question(q)
    }

    private fun snapshot(): String? = try {
        val w = tab.web
        val (bw, bh) = Attach.fit(w.width, w.height)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); c.scale(bw.toFloat() / w.width.coerceAtLeast(1), bh.toFloat() / w.height.coerceAtLeast(1))
        c.translate(-w.scrollX.toFloat(), -w.scrollY.toFloat()); w.draw(c)
        val out = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, 80, out); bmp.recycle()
        android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
    } catch (e: Throwable) { Swallow.note(e); null }

    private fun question(q: String, withPicture: Boolean = false) {
        if (panel.visibility != View.VISIBLE) openPanel()
        if (waiting) return
        if (Crisis.means(q)) { say(q, true); say(Crisis.line(java.util.Locale.getDefault().country, L.ar)); return }
        var image: String? = null
        if (withPicture) {
            if (brain.isLocal()) { say(L.t("The on-phone brain can't see pictures. Pick an online brain.", "عقل الجوال ما يشوف الصور. اختر عقل أونلاين.")); return }
            image = snapshot()
        }
        say(q, true)
        waiting = true
        val mine = ++round
        val bubble = say("\u25CF \u25CF \u25CF")
        val t = tab
        val url = t.url; val title = t.title
        fun ready(page: String, selected: String) {
            if (mine != round) return
            val limit = if (brain.isLocal()) 2000 else 9000
            val prompt = if (url.isEmpty()) "(You are inside your own browser with them, on your start page. Answer what they ask properly.)\n$q"
                else BrowserKit.pagePrompt(title, url, page.take(limit), selected, q)
            send(mine, bubble, q, prompt, image, looked = false)
        }
        if (url.isEmpty()) { ready("", ""); return }
        t.web.evaluateJavascript("(function(){var s=String(window.getSelection?window.getSelection():'');var b=document.body?document.body.innerText:'';return JSON.stringify([s.slice(0,2000),b.slice(0,9000)])})()") { raw ->
            var selected = ""; var page = ""
            try {
                val a = org.json.JSONArray(org.json.JSONArray("[$raw]").getString(0))
                selected = a.getString(0); page = a.getString(1)
            } catch (e: Exception) { Swallow.note(e) }
            ready(page, selected)
        }
    }

    // Her reply is only ever shown (and at most one search or picture is run). No phone actions: a web page must not be able to drive them.
    private fun send(mine: Int, bubble: TextView, q: String, prompt: String, image: String?, looked: Boolean) {
        brain.askAside(prompt, image, thread, { partial -> if (mine == round) { bubble.text = Actions.strip(partial).ifBlank { "\u25CF \u25CF \u25CF" }; down() } }) { reply, err ->
            if (mine != round || isDestroyed) return@askAside
            if (reply == null) { waiting = false; bubble.text = L.t("Signal lost: ", "انقطعت الإشارة: ") + err.orEmpty(); return@askAside }
            var tag = Lookup.first(reply)?.takeIf { it.name == "web" || it.name == "wiki" || it.name == "pic" }
            if (tag == null && Lookup.shouldSearch(q, reply)) tag = Tags.Tag("web", q.take(200), IntRange.EMPTY)
            if (tag != null && !looked) {
                val name = tag.name; val arg = tag.arg
                bubble.text = L.t("Searching: ", "أدوّر: ") + arg
                bg("lookup", this) {
                    val (result, found) = Lookup.fetch(prefs, name, arg)
                    val pic = if (found != null && found.image.isNotEmpty()) Lookup.imageBytes(found.image)?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) } else null
                    runOnUiThread {
                        if (mine != round || isDestroyed) return@runOnUiThread
                        if (pic != null && found != null) picture(found, pic, talk.indexOfChild(bubble))
                        send(mine, bubble, q, Lookup.followUp(name, arg, result) + "\nTheir question was: " + q, image, looked = true)
                    }
                }
                return@askAside
            }
            waiting = false
            val text = Actions.strip(reply).ifBlank { "..." }
            bubble.text = text; down()
            // the search told her who it is: still show the picture
            val extra = Lookup.first(reply)?.takeIf { looked && it.name == "pic" }
            if (extra != null) bg("picture", this) {
                val f = Lookup.fetch(prefs, "pic", extra.arg).second ?: return@bg
                val bmp = Lookup.imageBytes(f.image)?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) } ?: return@bg
                runOnUiThread { if (mine == round && !isDestroyed) picture(f, bmp, talk.indexOfChild(bubble)) }
            }
            thread.add("user" to q); thread.add("assistant" to text)
        }
    }

    private fun picture(f: Lookup.Found, bmp: Bitmap, at: Int) {
        val box = column(); box.background = shape(Night.ground, Night.cyan, 12); box.setPadding(dp(8), dp(8), dp(8), dp(8))
        val iv = ImageView(this); iv.adjustViewBounds = true; iv.maxHeight = dp(200); iv.maxWidth = dp(260); iv.setImageBitmap(bmp)
        box.addView(iv)
        box.addView(TextView(this).apply { text = f.title; setTextColor(Night.white); textSize = 13f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(4), 0, 0) })
        box.setOnClickListener { newTab(f.page); closePanel() }
        talk.addView(box, at.coerceIn(0, talk.childCount), LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, dp(3), 0, dp(3)) })
        down()
    }

    // ---- leaving and coming back ----

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i); intent = i
        if (nextComic != null) { openNextComic(); return }
        val target = i.getStringExtra("target")?.takeIf { it.isNotBlank() } ?: return
        if (tab.url.isEmpty()) { load(tab, BrowserKit.toUrl(target, prefs.getI("browserEngine", 0))); refresh() } else if (newTab(target) == null) { load(tab, BrowserKit.toUrl(target, prefs.getI("browserEngine", 0))); refresh() }
    }

    override fun onBackPressed() {
        when {
            fullCallback != null -> leaveFullscreen()
            findBar.visibility == View.VISIBLE -> closeFind()
            panel.visibility == View.VISIBLE -> closePanel()
            tab.failed != null && tab.web.canGoBack() -> { tab.failed = null; tab.web.goBack(); refresh() }
            tab.web.canGoBack() -> tab.web.goBack()
            tabs.size > 1 -> closeTab(cur)
            else -> super.onBackPressed()
        }
    }

    override fun onPause() {
        super.onPause()
        prefs.putS("browserTabs", tabs.filter { it.url.isNotEmpty() }.joinToString("\n") { it.url })
        prefs.putI("browserCur", tabs.take(cur).count { it.url.isNotEmpty() })
        CookieManager.getInstance().flush()
        tabs.forEach { it.web.onPause() }
    }

    override fun onResume() { super.onResume(); tabs.getOrNull(cur)?.web?.onResume() }

    override fun onDestroy() {
        round++
        fileCallback?.onReceiveValue(null)
        for (t in tabs) try { stage.removeView(t.web); t.web.destroy() } catch (e: Throwable) { Swallow.note(e) }
        tabs.clear()
        super.onDestroy()
    }

    companion object {
        /** set by the manga reader's "next chapter" */
        @Volatile var nextComic: String? = null
        private const val HOME = "https://start.capri.invalid/"
        private const val PICK_FILE = 501
        private const val POPUP = "about:blank"          // a window the page opens itself fills it
    }
}
