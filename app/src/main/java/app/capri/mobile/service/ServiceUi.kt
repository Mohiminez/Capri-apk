package app.capri.mobile

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt
import kotlin.random.Random

// The chat panel, the bubble and the setup
// Moved out of CapriService.kt; these are extensions of the service so the file stays readable.

internal fun CapriService.buildPanel() {
    val p = LinearLayout(this)
    p.orientation = LinearLayout.HORIZONTAL
    p.gravity = Gravity.CENTER_VERTICAL
    p.layoutDirection = if (L.ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    p.setPadding(dp(12), dp(6), dp(6), dp(6))
    p.background = PanelDrawable(Night.sCyan, Night.pink, resources.displayMetrics.density, 10f, Color.argb(244, 9, 11, 15))
    val prompt = TextView(this)
    prompt.text = "> "
    prompt.typeface = tfMono
    prompt.textSize = 17f
    prompt.setTextColor(Night.amber)
    p.addView(prompt)
    val e = EditText(this)
    e.typeface = tfMono
    e.background = null
    e.hint = L.t("Say something to Capri", "قل شي لكابري")
    e.setHintTextColor(Night.faint)
    e.setTextColor(Night.white)
    // Wrapping, multi-line box (up to 5 lines) with a Send key. The old single-line box scrolled sideways, so the start of long
    // messages slid out of view and the text seemed to vanish and come back while typing.
    e.setRawInputType(android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
    e.setHorizontallyScrolling(false)
    e.maxLines = 5
    e.textSize = 16f
    e.gravity = Gravity.CENTER_VERTICAL or Gravity.START
    e.imeOptions = EditorInfo.IME_ACTION_SEND
    e.setOnEditorActionListener { _, id, _ ->
        if (id == EditorInfo.IME_ACTION_SEND) { sendTyped(); true } else false
    }
    input = e
    p.addView(e, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    fun button(label: String, click: () -> Unit) {
        val t = TextView(this)
        t.text = label
        t.textSize = 21f
        t.setTextColor(Night.sCyan)
        t.setPadding(dp(10), dp(8), dp(10), dp(8))
        t.setOnClickListener { click() }
        p.addView(t)
    }
    button("\uD83C\uDFA4") { hidePanel(); convoActive = prefs.getB("convo", false); startListening() }
    button("\u27A4") { sendTyped() }
    button("\u2630") { hidePanel(); mainMenu() }
    button("\u2715") { hidePanel() }

    panel = p
    panelLp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
        CapriService.OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP
        y = screenH * 12 / 100
        horizontalMargin = 0.03f
        // The box sits near the top, away from the keyboard, so nothing needs to be panned or resized when the keyboard opens
        // (panning is what made the text jump down and back).
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
    }
}

internal fun CapriService.buildBubble() {
    val d = resources.displayMetrics.density
    val b = LinearLayout(this)
    b.orientation = LinearLayout.VERTICAL
    b.layoutDirection = if (L.ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    val pl = SpeechPlate(d)
    plate = pl
    b.background = pl
    val hv = TextView(this)
    hv.typeface = android.graphics.Typeface.create(tfMono, android.graphics.Typeface.ITALIC)
    hv.textSize = 12f
    hv.setTextColor(Night.dim)
    hv.visibility = View.GONE
    hv.setPadding(0, 0, 0, dp(3))
    b.addView(hv)
    heardView = hv
    val body = TextView(this)
    body.typeface = tfMono
    body.textSize = 15f
    body.setLineSpacing(0f, 1.12f)
    body.setTextColor(Night.neon)
    body.maxWidth = (screenW * 0.8f).toInt()
    b.addView(body)
    bubbleText = body
    val gv = ImageView(this); gv.visibility = View.GONE; gv.adjustViewBounds = true; gv.scaleType = ImageView.ScaleType.FIT_CENTER
    gv.maxWidth = (screenW * 0.6f).toInt(); gv.maxHeight = dp(170); gv.setPadding(0, dp(8), 0, 0)
    b.addView(gv); gifView = gv
    body.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE   // screen readers hear what she says (capri-desktop does too)
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.visibility = View.GONE
    row.setPadding(0, dp(8), 0, 0)
    fun pill(label: String, click: () -> Unit) {
        val t = TextView(this)
        t.text = label
        t.typeface = tfMono
        t.textSize = 13f
        t.setTextColor(Night.sCyan)
        t.setPadding(dp(18), dp(7), dp(18), dp(7))
        t.background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.argb(40, 58, 214, 235)); setStroke(dp(1), Night.sCyan) }
        t.setOnClickListener { click() }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.rightMargin = dp(10)
        row.addView(t, lp)
    }
    pill(L.t("Yes", "نعم")) { val y = pendingConfirm; pendingConfirm = null; hideBubble(); y?.invoke() }
    pill(L.t("No", "لا")) { pendingConfirm = null; hideBubble() }
    b.addView(row)
    buttonsRow = row
    b.setOnClickListener { bubbleTapped() }
    b.setOnLongClickListener { copyReply(); true }
    bubble = b
}

internal fun CapriService.setup() {
    val hPx = dp(prefs.getI("size", 140))
    val wPx = hPx * 5 / 8
    val s = SpriteView(this)
    sprite = s
    spriteLp = WindowManager.LayoutParams(wPx, hPx, CapriService.OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            (if (prefs.getB("hologram", false)) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0), PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.getI("x", screenW - wPx)
        y = prefs.getI("y", screenH * 45 / 100)
    }
    fx = spriteLp.x.toFloat()
    fy = spriteLp.y.toFloat()
    s.unit = hPx / 384f
    if (prefs.getB("startSilent", false)) prefs.putB("voice", false)
    s.glowColor = Themes.accent(prefs)
    s.lowPower = prefs.getB("lowPower", false)
    s.bob = !s.lowPower
    s.setOnTouchListener { v, e -> engagedAt = System.currentTimeMillis(); touch.onTouch(v, e) }
    s.alpha = 0f
    wm.addView(s, spriteLp)
    s.animate().alpha(1f).setDuration(400).start()

    buildBubble()
    bubbleLp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        CapriService.OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.START
    }

    agent = Agent(this, brain, prefs,
        { line -> h.post { jobNote = line; if (jobSince == 0L) jobSince = System.currentTimeMillis(); say(line, false) } },
        { line -> h.post { jobSince = 0L; jobNote = ""; busy = false; say(line); settle() } })
    ReminderReceiver.speaker = { t -> h.post { say(t) } }
    ChessBridge.speaker = { t -> h.post { say(t) } }
    ChessBridge.explainer = { prompt, cb -> h.post { brain.ask(prompt, true) { r, _ -> cb(r?.let { Actions.strip(it) }) } } }
    CapriAccess.onForeground = { p -> h.post { foregroundChanged(p) } }
    CapriAccess.onScrolled = { p -> h.post { scrolled(p) } }
    CapriService.notifier = { line -> h.post { if (!quiet && !hidden && !busy) say(line) } }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_BATTERY_LOW); addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_POWER_DISCONNECTED)
        addAction(Intent.ACTION_HEADSET_PLUG); addAction(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)
    }
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(events, filter, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(events, filter)

    if (!prefs.getB("lowPower", false)) startShake()
    applyHusk()
    CapriService.clipSaved = { name -> if (name != null) { sprite?.emote("star"); say(L.t("Clip saved in Movies/Capri.", "انحفظ المقطع بـ Movies/Capri."), false) } else say(L.t("I couldn't save the clip.", "ما قدرت أحفظ المقطع."), false) }
    tts = TextToSpeech(this) { status ->
        if (status == TextToSpeech.SUCCESS) {
            val loc = L.locale(prefs)
            tts?.language = loc
            // The phone's best installed voice for her language, not just the first one.
            try {
                val best = tts?.voices?.filter { it.locale.language == loc.language && !it.features.contains("notInstalled") }?.maxByOrNull { it.quality }
                if (best != null) tts?.voice = best
            } catch (e: Exception) { Swallow.note(e) }
            // a worn companion's own pace (its free_speed, 1.1 being the normal one)
            val packPace = CompanionStore.worn(this, prefs)?.let { if (it.speaker >= 0) (it.speed / 1.1).toFloat().coerceIn(0.7f, 1.3f) else 1f } ?: 1f
            tts?.setSpeechRate(1.08f * packPace * prefs.getI("ttsSpeed", 100) / 100f)
            tts?.setPitch(1.12f * prefs.getI("ttsPitch", 100) / 100f)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { h.post { talkDone() } }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { h.post { talkDone() } }
            })
            ttsReady = true
        }
    }

    clip("arrive", false) { settle() }
    tendrils()
    if (prefs.getB("intro", true) && !prefs.getB("lowPower", false) && Settings.canDrawOverlays(this)) {
        val now = System.currentTimeMillis()
        val plan = IntroPlan.pick(prefs.getS("introStyle", "random"), prefs.getL("introLast", 0L), now, (now / 1000).toInt())
        try {
            if (plan == "peek" || plan == "close") { prefs.putL("introLast", now); CinemaIntro(this, plan).play(wm, h) }
            else if (plan == "glitch") IntroView(this, Themes.accent(prefs)).play(wm, h)
        } catch (e: Throwable) { Swallow.note(e) }
    }
    poke()
    h.postDelayed(blinkTask, 4000)
    h.postDelayed(autoModeTask, 30_000L)
    h.postDelayed(wanderTask, 8_000L)
    h.postDelayed(glitchTask, 12_000L)
    h.postDelayed(unstickTask, 2000)
    h.postDelayed(wakeTask, 3000)
    h.postDelayed(musicTask, 5000)
    h.postDelayed(watchTask, 60_000L)
    h.postDelayed(checkInTask, 20 * 60_000L)
    h.postDelayed(careTask, 60_000L)
    h.postDelayed(mischiefTask, 30 * 60_000L)
    h.postDelayed(charmTask, 10 * 60_000L)
    h.postDelayed(queueTask, 45_000L)
    h.postDelayed(webWatchTask, 90_000L)
    h.postDelayed({
        if (!brainReady()) say(L.t("Hi. Open the Capri app and give me a brain first.", "هلا. افتح تطبيق كابري وأعطني عقل أشتغل فيه أول."), false)
        else ask("(You just booted up on the user's phone. Say hi in one short line.)", true)
    }, 1200)
}
