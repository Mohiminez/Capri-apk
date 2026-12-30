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

// Translate the screen once, and the lens pass
// Moved out of CapriService.kt; these are extensions of the service so the file stays readable.

internal fun CapriService.translateOnce(force: Boolean) {
    val acc = CapriAccess.instance ?: return
    if (trAsking && System.currentTimeMillis() - trAskedAt > 45_000L) trAsking = false     // a request that never came back must not freeze translating
    if (trAsking) return
    trAsking = true; trAskedAt = System.currentTimeMillis()
    val engine = prefs.getI("translateEngine", 0)       // 0 automatic, 1 her brain, 2 on the phone
    val style = prefs.getI("translateStyle", 0)         // 0 bar, 1 bubble, 2 on the screen in place (Lens)
    val tgt = Lens.tag(trTarget)                        // null: the on-phone translator does not know this language
    bg("translate", this) {
      try {
        val lines = acc.storyText()
        val haveText = lines.joinToString("").length >= 20
        if (tgt != null && android.os.Build.VERSION.SDK_INT >= 30 && (style == 2 || engine == 2 || (engine == 0 && !haveText))) {
            lensPass(acc, tgt, force, style)
            return@bg
        }
        val ignore = Ignore.parse(prefs.getS("translateIgnore", ""))
        val usable = lines.filter { !Ignore.skip(it, ignore) }
        // wait until the text stops changing (typewriter effect, fades) before translating it
        if (!force && usable.isNotEmpty() && !trSettle.stable(usable.joinToString("\n") { Translate.key(it) })) { h.post { trAsking = false }; return@bg }
        val fresh = Translate.fresh(trSeen, usable)
        val now = System.currentTimeMillis()
        val canPic = prefs.getB("vision", false) && !brain.isLocal()
        // a game that draws its own text shows nothing to read: fall back to looking at a picture, at most every 6 seconds
        val picture = fresh.isEmpty() && !haveText && canPic && engine != 2 && now - trPictureAt >= 6_000L
        if (fresh.isEmpty() && !picture) {
            h.post { trAsking = false; if (force) say(L.t("I can't find any story text on this screen.", "ما لقيت نص قصة على هالشاشة."), false) }
            return@bg
        }
        // the phone does it alone: no brain at all
        if (tgt != null && engine == 2 && fresh.isNotEmpty()) {
            val out = offlineLines(fresh, tgt)
            h.post { trAsking = false; if (out != null && (trOn || force) && !hidden) { showTranslation(out, log = false); polishWithBrain(fresh, out) } else if (force) say(L.t("Nothing to translate right now.", "ما في شي أترجمه الحين."), false) }
            return@bg
        }
        if (picture) trPictureAt = now
        val img = if (picture) acc.shotBlocking() else null
        val text = Translate.joinForAsk(fresh, if (brain.isLocal()) 600 else Translate.MAX_ASK_CHARS)
        h.post {
            if (!trOn && !force) { trAsking = false; return@post }
            brain.ask(Translate.prompt(text, trTarget, img != null, trContext.lines(), trContext.names(), prefs.getB("translateBi", false), prefs.getI("translateDialect", 0), Glossary.forPrompt(glossary(), text)), true, img, remember = false) { reply, err ->
                if (reply == null || err != null) {
                    // automatic: the phone's own translator takes over for these lines, so nothing is lost while the brain is down
                    if (tgt != null && engine == 0 && fresh.isNotEmpty()) {
                        bg("translate-fallback", this) {
                            val out = offlineLines(fresh, tgt)
                            h.post { trAsking = false; if (out != null && (trOn || force) && !hidden) { trErrors = 0; showTranslation(out) } else failedTranslate(fresh) }
                        }
                        return@ask
                    }
                    trAsking = false
                    failedTranslate(fresh)
                    return@ask
                }
                trAsking = false
                trErrors = 0
                val out = Translate.clean(Actions.strip(reply))?.let { if (trTarget == "Arabic") it.lines().joinToString("\n") { l -> ArabicFix.polish(l) } else it }
                if (out != null && out != trLastPicture && (trOn || force) && !hidden) {
                    trLastPicture = out
                    showTranslation(out)
                } else if (force && out == null) say(L.t("Nothing to translate right now.", "ما في شي أترجمه الحين."), false)
            }
        }
      } catch (e: Throwable) {
        CrashLog.record(this, e, "translating")
        h.post { trAsking = false; if (++trErrors >= 4 && trOn) { stopTranslate(); say(L.t("Translating keeps failing, so I stopped.", "الترجمة تفشل كل مرة، فوقفت."), false) } }
      }
    }
}

internal fun CapriService.lensPass(acc: CapriAccess, tgt: String, force: Boolean, style: Int) {
    val covered = lensView != null || subView != null
    if (covered) { h.post { lensView?.alpha = 0f; subView?.alpha = 0f }; try { Thread.sleep(190) } catch (e: InterruptedException) { } }   // so she does not read her own translation
    val areaIdx = AppMap.get(prefs.getS("translateAreas", ""), CapriAccess.foreground, prefs.getI("translateArea", 0))
    val shot = acc.shotPixels(if (areaIdx != 0) 1440 else 1100)      // a smaller area can afford a sharper picture: ML Kit wants letters at least 16 px tall
    if (covered) h.post { lensView?.alpha = 1f; subView?.alpha = 1f }
    var blocks: List<Lens.Block> = emptyList()
    var dx = 0; var dy = 0; var k = 1f
    val from = prefs.getS("translateFrom", "")
    trFromBlocked = shot == null && acc.secureBlank
    if (shot == null) {
        // a window that blocks pictures still reports its words and where they are
        if (acc.secureBlank) blocks = acc.textPieces().map { Lens.Block(it.text, it.l, it.t, it.r, it.b) }
        if (blocks.isEmpty()) { h.post { trAsking = false; if (force) say(L.t("I couldn't take a picture of the screen.", "ما قدرت آخذ صورة للشاشة."), false) }; return }
        if (!trNoticedBlank) { trNoticedBlank = true; h.post { say(ScreenGuard.note(), false) } }
    } else {
        k = shot.k
        val full = android.graphics.Bitmap.createBitmap(shot.px, shot.w, shot.h, android.graphics.Bitmap.Config.ARGB_8888)
        val ar = Lens.area(areaIdx, shot.w, shot.h)
        dx = ar[0]; dy = ar[1]
        val bmp = if (areaIdx != 0) android.graphics.Bitmap.createBitmap(full, ar[0], ar[1], ar[2] - ar[0], ar[3] - ar[1]) else full
        for (r in Lens.readers(from, trReader)) { val b = OfflineTranslate.recognize(bmp, r); if (Lens.enough(b)) { blocks = b; trReader = r; break } }
        if (bmp !== full) bmp.recycle()
        full.recycle()
    }
    val ignore = Ignore.parse(prefs.getS("translateIgnore", ""))
    // one dialogue box that the reader cut into lines becomes one paragraph again; then drop what is not story
    val usable = Lens.merge(blocks.map { Lens.Block(it.text, it.l + dx, it.t + dy, it.r + dx, it.b + dy) })
        .filter { Lens.worth(it.text) && !Ignore.skip(it.text, ignore) }.take(14)
    if (usable.isEmpty()) {
        trSettle.stable("")
        h.post {
            trAsking = false
            if (++trEmpty >= 6 && !trNoticedBlank && trOn) { trNoticedBlank = true; say(L.t("I can't see any text here. The game may block screenshots, or try \"translate only the bottom\".", "ما أشوف نص هنا. يمكن اللعبة تمنع لقطات الشاشة، أو جرب \"ترجم الجزء السفلي بس\"."), false) }
            else if (force) say(L.t("I can't find any text to translate on this screen.", "ما لقيت نص أترجمه على هالشاشة."), false)
            if (style == 2) hideLens()
        }
        return
    }
    trEmpty = 0
    // wait until the words stop changing (typewriter text, a fade) before translating
    if (!force && !trSettle.stable(usable.joinToString("\n") { Translate.key(it.text) })) { h.post { trAsking = false; if (style == 2) hideLens() }; return }
    val fallback = Lens.tag(from) ?: "en"
    val shown = ArrayList<LensView.Item>(); val fresh = ArrayList<String>(); val freshOriginals = ArrayList<String>(); var failed = 0
    for (b0 in usable) {
        val b = b0.scaled(k)
        val key = Translate.key(b.text)
        var tr = synchronized(trCache) { trCache[key] ?: Fuzzy.find(trCache.keys, key)?.let { trCache[it] } }
        if (tr == null) {
            val src = OfflineTranslate.sourceOf(b.text, fallback)
            if (src == tgt || Lens.alreadyTarget(b.text, tgt)) tr = ""
            else {
                if (!OfflineTranslate.isReady(src, tgt)) h.post { say(L.t("Getting the translation pack for this language, one time only...", "أنزّل حزمة الترجمة لهذي اللغة، مرة وحدة بس..."), false) }
                tr = offlineOne(b.text, src, tgt)
                if (tr == null) { failed++; continue }
                fresh.add(tr); freshOriginals.add(b.text)
            }
            synchronized(trCache) { trCache[key] = tr; while (trCache.size > 300) trCache.remove(trCache.keys.first()) }
        }
        if (tr.isNotEmpty()) shown.add(LensView.Item(tr, b.l, b.t, b.r, b.b))
    }
    h.post {
        trAsking = false
        if (!trOn && !force) return@post
        if (shown.isEmpty() && fresh.isEmpty()) {
            if (failed > 0) {
                if (++trErrors >= 3 && trOn) { stopTranslate(); say(L.t("I couldn't get the translation pack. Connect to the internet once so I can download it, then ask again.", "ما قدرت أنزّل حزمة الترجمة. اتصل بالنت مرة وحدة عشان أنزّلها، وبعدها اطلب مني."), false) }
                else if (force) say(L.t("I couldn't translate it. The language pack may need the internet once.", "ما قدرت أترجمها. يمكن حزمة اللغة تحتاج النت مرة وحدة."), false)
            } else if (force) say(L.t("I can't find any text to translate on this screen.", "ما لقيت نص أترجمه على هالشاشة."), false)
            if (style == 2) hideLens()
            return@post
        }
        trErrors = 0
        if (hidden) return@post
        if (style == 2) { showLens(shown); trLensRound++; if (fresh.isNotEmpty()) { logTranslation(fresh.joinToString("\n")); upgradeLens(usable.map { it.scaled(k) }) } }
        else if (fresh.isNotEmpty()) { val rough = fresh.joinToString("\n"); showTranslation(rough, log = false); polishWithBrain(freshOriginals, rough) }
    }
}

/**
 * The phone's translator draws first because it is instant; then her brain translates the whole screen in one request, with every line as
 * context, and the better words replace the rough ones. They are cached, so the next pass shows them straight away.
 */
internal fun CapriService.upgradeLens(blocks: List<Lens.Block>) {
    if (prefs.getI("translateEngine", 0) == 2 || !prefs.getB("translatePolish", true) || trPolishing || trFromBlocked || brain.isLocal() || !brain.anyReady()) return
    trPolishing = true
    val mine = trLensRound
    val target = trTarget
    val regions = blocks.map { Manga.Region(it.l, it.t, it.r, it.b, it.text) }
    val dm = resources.displayMetrics
    val w = maxOf(dm.widthPixels, regions.maxOf { it.r }); val h0 = maxOf(dm.heightPixels, regions.maxOf { it.b })
    val system = Manga.system(target, prefs.getI("translateDialect", 0))
    val question = Manga.ask(regions, w, h0, false, Manga.memoryLine(prefs.getS("translateGlossary", ""), ""), trContext.lines())
    bg("translate-upgrade", this) {
        val better = HashMap<Int, String>()
        try {
            Manga.apply(regions, Manga.parseAnswer(brain.completeBlocking(system, question, null)), w, h0)
            regions.forEachIndexed { i, r ->
                if (r.kind == "skip") better[i] = ""
                else if (r.out.isNotBlank()) better[i] = if (target == "Arabic") ArabicFix.polish(r.out) else r.out
            }
        } catch (e: Exception) { Swallow.note(e) }
        h.post {
            trPolishing = false
            if (better.isEmpty() || target != trTarget) return@post
            // the originals are the keys: the answer replaced region texts with its own reading of them
            synchronized(trCache) { for ((i, t) in better) trCache[Translate.key(blocks[i].text)] = t }
            if (mine != trLensRound || lensView == null) return@post
            showLens(blocks.mapIndexedNotNull { i, b ->
                val t = better[i] ?: synchronized(trCache) { trCache[Translate.key(b.text)] }
                if (t.isNullOrEmpty()) null else LensView.Item(t, b.l, b.t, b.r, b.b)
            })
        }
    }
}
