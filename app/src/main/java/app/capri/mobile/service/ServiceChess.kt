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

// The chess self-check
// Moved out of CapriService.kt; these are extensions of the service so the file stays readable.

// One tap that tests every link of the chain and says which one is broken.
internal fun CapriService.chessCheck() {
    say(L.t("Checking the chess chain. Keep the board on screen.", "أفحص كل خطوات الشطرنج. خلي الرقعة على الشاشة."), false)
    chessChip(L.t("[CHECK] Chess check...", "[CHECK] فحص الشطرنج..."))
    Thread({
        val sb = StringBuilder(); var firstBad: String? = null
        fun ok(good: Boolean, yes: String, no: String) { sb.append(if (good) "\u2713 " else "\u2717 ").append(if (good) yes else no).append('\n'); if (!good && firstBad == null) firstBad = no }
        try {
            ok(Settings.canDrawOverlays(this), L.t("Floating over apps is allowed", "الظهور فوق التطبيقات مسموح"), L.t("Floating over apps is NOT allowed (Settings > Apps > Capri)", "الظهور فوق التطبيقات غير مسموح (الإعدادات > التطبيقات > Capri)"))
            ok(Build.VERSION.SDK_INT >= 30, "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", L.t("Android is too old for screenshots (needs 11+)", "الأندرويد قديم للقطات الشاشة (يحتاج 11+)"))
            val acc = CapriAccess.instance
            ok(acc != null, L.t("Accessibility is ON", "صلاحية الوصول شغّالة"), L.t("Accessibility is OFF: Capri app > HANDS tab > turn it on", "صلاحية الوصول مطفية: تطبيق كابري > تبويب اليدين > شغّلها"))
            if (acc != null) {
                val sh = chessScreenImpl.shot()
                ok(sh != null, L.t("Screenshot works (${sh?.w}x${sh?.h})", "اللقطة تشتغل (${sh?.w}x${sh?.h})"), L.t("Screenshot FAILED: the phone refused it", "اللقطة فشلت: الجوال رفضها"))
                if (sh != null) {
                    val g = BoardVision.detect(sh.px, sh.w, sh.h)
                    ok(g != null, L.t("I can see a chess board (squares ${g?.cell?.toInt()} px)", "أشوف رقعة شطرنج (المربع ${g?.cell?.toInt()} بكسل)"), L.t("No chess board on the screen (open the game, whole board visible)", "ما فيه رقعة شطرنج على الشاشة (افتح اللعبة والرقعة كاملة ظاهرة)"))
                    if (g != null) {
                        val obs = BoardVision.read(sh.px, sh.w, sh.h, g)
                        val n = obs.count { it != 0 }
                        ok(n in 2..32, L.t("I count $n pieces", "أعد $n قطعة"), L.t("Piece count $n is odd: something covers the board", "عدد القطع $n غريب: شي يغطي الرقعة"))
                        val o = ChessTracker.orientationOfStart(obs)
                        sb.append("\u2022 ").append(if (o == null) L.t("Game is under way (not the opening position)", "اللعبة شغالة (مو بدايتها)") else if (o) L.t("Opening position, you are BLACK", "بداية اللعبة، انت الأسود") else L.t("Opening position, you are WHITE", "بداية اللعبة، انت الأبيض")).append('\n')
                    }
                }
            }
            val a = Engine.analyse(Chess.start(), 300, 8)
            ok(a != null, L.t("Engine: ${Engine.name} found a move (${a?.move?.let { Chess.name(it.from) + Chess.name(it.to) }})", "المحرك: ${Engine.name} لقى نقلة (${a?.move?.let { Chess.name(it.from) + Chess.name(it.to) }})"), L.t("The engine gave no move", "المحرك ما عطى نقلة"))
            sb.append("\u2022 ").append(L.t("Strong engine file: ", "ملف المحرك القوي: ")).append(Stockfish.netStatus(this)).append(L.t(" (tile STRONG ENGINE downloads it)", " (زر المحرك القوي ينزله)")).append('\n')
            Stockfish.lastError?.let { sb.append("\u2022 Stockfish: ").append(it.take(120)).append('\n') }
        } catch (e: Throwable) { sb.append("\u2717 ").append(e.toString().take(160)).append('\n'); if (firstBad == null) firstBad = e.toString() }
        val report = sb.toString()
        prefs.putS("chessReport", System.currentTimeMillis().toString() + "\n" + report)
        Diag.log("chesscheck", report.replace('\n', ' '))
        h.post { chessChip(null); say(firstBad?.let { L.t("Found it: ", "لقيت المشكلة: ") + it } ?: L.t("Everything in the chess chain works. Say: play chess for me.", "كل خطوات الشطرنج تمام. قل: العبي شطرنج بدالي."), false) }
    }, "chess-check").start()
}
