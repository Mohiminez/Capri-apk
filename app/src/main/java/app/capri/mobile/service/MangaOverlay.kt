package app.capri.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/**
 * A small floating button for reading manga or manhwa in any app. Tap it once and she follows along: the bubbles of the screen are redrawn
 * translated, your touches go through to the app, and after you scroll or turn the page she translates the new one by herself. Tap again to
 * pause, hold to close. Both windows belong to the accessibility service, which is what lets touches pass through them on Android 12+.
 */
class MangaOverlay(private val ctx: Context) {
    private val h = Handler(Looper.getMainLooper())
    private val prefs = Prefs(ctx)
    @Volatile private var round = 0                 // changes whenever the screen moved or we stopped: older work is thrown away
    @Volatile private var working = 0
    // it gives up waiting for the brain as soon as the screen it works on is gone
    private val engine = MangaEngine(ctx.applicationContext, prefs) { working == round }
    private var wm: WindowManager? = null
    private var owner: CapriAccess? = null
    private var button: TextView? = null
    private var patches: Patches? = null
    private var following = false
    private var busy = false
    private var app = ""                            // she follows only the app you started her on
    private var lastScreen: IntArray? = null
    private var last: MangaEngine.Page? = null
    private var tries = 0
    private var warned = ""

    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()
    private fun params(w: Int, ht: Int, flags: Int) = WindowManager.LayoutParams(w, ht, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or flags, PixelFormat.TRANSLUCENT)

    /** Draws only the translated parts of the screen picture; everything else stays the live app. */
    private inner class Patches(c: Context) : View(c) {
        var page: MangaEngine.Page? = null
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val at = IntArray(2)
        override fun onDraw(canvas: Canvas) {
            val p = page ?: return
            getLocationOnScreen(at)
            for (b in p.boxes) canvas.drawBitmap(p.picture, Rect(b[0], b[1], b[2], b[3]), Rect(b[0] - at[0], b[1] - at[1], b[2] - at[0], b[3] - at[1]), paint)
        }
    }

    /** False when the accessibility service is off. */
    fun show(): Boolean {
        val acc = CapriAccess.instance ?: return false
        if (button != null && owner === acc) return true
        hide()                                    // the service was restarted: its old windows are gone
        owner = acc
        val manager = acc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val b = TextView(acc)
        b.textSize = 14f; b.setTextColor(0xFFFFFFFF.toInt()); b.gravity = Gravity.CENTER
        b.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xE61B1B2A.toInt()); setStroke(dp(2), Themes.accent(prefs)) }
        b.contentDescription = L.t("Translate the manga; hold to close", "ترجم المانجا، ومطوّلة تسكّر")
        val lp = params(dp(56), dp(56), WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = ctx.resources.displayMetrics.widthPixels - dp(66); lp.y = ctx.resources.displayMetrics.heightPixels / 2
        val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        var downX = 0f; var downY = 0f; var fromX = 0; var fromY = 0; var moved = false
        val hold = Runnable { moved = true; hide(); toast(L.t("Manga translator closed.", "سكّرت مترجم المانجا.")) }
        b.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> moved()
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; fromX = lp.x; fromY = lp.y; moved = false; h.postDelayed(hold, 800L) }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (moved || abs(dx) > slop || abs(dy) > slop) {
                        moved = true; h.removeCallbacks(hold)
                        lp.x = fromX + dx.toInt(); lp.y = fromY + dy.toInt()
                        if (button != null) manager.updateViewLayout(b, lp)
                    }
                }
                MotionEvent.ACTION_UP -> { h.removeCallbacks(hold); if (!moved) toggle() }
                MotionEvent.ACTION_CANCEL -> h.removeCallbacks(hold)
            }
            true
        }
        try {
            val p = Patches(acc)
            val full = params(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            if (android.os.Build.VERSION.SDK_INT >= 28) full.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            manager.addView(p, full); patches = p
            manager.addView(b, lp); button = b; wm = manager
        } catch (e: Exception) { Swallow.note(e); wm = manager; hide(); return false }
        label()
        CapriAccess.onMangaScroll = { pkg -> h.post { if (pkg == app) moved() else if (following) pause() } }
        return true
    }

    private fun label() { button?.text = if (!following) L.t("TR", "ترجم") else if (busy) "\u2026" else L.t("ON", "شغّال") }

    private fun toggle() {
        if (following) { pause(); return }
        val pkg = CapriAccess.foreground
        if (Translate.neverAuto(pkg, ctx.packageName)) { toast(L.t("Open your manga first.", "افتح المانجا أول.")); return }
        following = true; app = pkg; tries = 0; warned = ""
        round++
        label()
        h.removeCallbacks(settle); h.postDelayed(settle, 150L)
    }

    private fun pause() {
        following = false; round++
        h.removeCallbacks(settle)
        clear(); label()
    }

    private fun clear() { patches?.let { if (it.page != null) { it.page = null; it.invalidate() } } }

    // You touched the app or it scrolled: the drawn words no longer match, so take them away and look again when things are still.
    private fun moved() {
        if (!following) return
        round++; tries = 0
        clear()
        h.removeCallbacks(settle); h.postDelayed(settle, 700L)
    }

    private fun thumbnail(b: Bitmap): IntArray {
        val small = Bitmap.createScaledBitmap(b, 32, 64, true)
        val px = IntArray(32 * 64); small.getPixels(px, 0, 32, 0, 0, 32, 64)
        if (small !== b) small.recycle()
        return px
    }

    // Takes a picture with her own windows hidden. Worker thread.
    private fun capture(acc: CapriAccess): Bitmap? {
        h.post { button?.alpha = 0f; patches?.alpha = 0f }
        Thread.sleep(120)
        val shot = acc.screenBitmap()
        h.post { button?.alpha = 1f; patches?.alpha = 1f }
        return shot
    }

    private val settle: Runnable = Runnable {
        if (!following || busy) return@Runnable               // a busy worker looks again when it finishes
        val acc = CapriAccess.instance ?: run { pause(); return@Runnable }
        if (CapriAccess.foreground != app) { pause(); return@Runnable }
        busy = true
        val mine = round
        bg("manga-screen", ctx.applicationContext) {
            var page: MangaEngine.Page? = null
            var why = ""
            var again = false
            var screen: IntArray? = null
            try {
                val first = capture(acc)
                Thread.sleep(if (android.os.Build.VERSION.SDK_INT == 30) 1100L else 500L)   // Android limits how often a screenshot may be taken
                val shot = if (mine == round) capture(acc) else null
                if (first == null || shot == null) {
                    if (acc.secureBlank) why = L.t("This app blocks screenshots.", "هالتطبيق يمنع لقطة الشاشة.") else again = true
                } else {
                    screen = thumbnail(shot)
                    val before = lastScreen
                    if (!Manga.same(thumbnail(first), screen!!)) again = true          // still moving
                    else if (before != null && Manga.same(before, screen!!, 4)) page = last   // nothing really changed: no need to ask again
                    else {
                        h.post { if (mine == round) button?.text = "\u2026" }
                        working = mine
                        page = engine.translate(shot)
                    }
                }
            } catch (e: Throwable) { Swallow.note(e); why = ApiErrors.clean(e, L.ar) }
            h.post {
                busy = false; label()
                if (!following) return@post
                if (mine != round) { h.removeCallbacks(settle); h.postDelayed(settle, 300L); return@post }
                if (again) {
                    if (++tries < 8) h.postDelayed(settle, 700L)
                    else toast(L.t("I couldn't get a still picture of the screen (needs Android 11 or Shizuku).", "ما قدرت آخذ صورة ثابتة للشاشة (تحتاج أندرويد ١١ أو شيزوكو)."))
                    return@post
                }
                if (why.isNotEmpty()) { toast(why); pause(); return@post }
                val got = page ?: return@post
                lastScreen = screen; last = got
                if (got.problem.isNotEmpty() && got.problem != warned) { warned = got.problem; toast(L.t("Translated on the phone: ", "ترجمت على الجوال: ") + got.problem) }
                patches?.let { it.page = got; it.invalidate() }
            }
        }
    }

    fun hide() {
        following = false; round++; busy = false
        h.removeCallbacks(settle)
        CapriAccess.onMangaScroll = null
        val manager = wm ?: return
        for (v in listOfNotNull(button, patches)) try { manager.removeView(v) } catch (e: Exception) { Swallow.note(e) }
        button = null; patches = null; last = null; lastScreen = null; wm = null
    }
}
