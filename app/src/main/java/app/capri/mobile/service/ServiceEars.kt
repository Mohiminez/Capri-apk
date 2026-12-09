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

// Listening and the wake word
// Moved out of CapriService.kt; these are extensions of the service so the file stays readable.

internal fun CapriService.startListening(dictate: Boolean = false) {
    stopWake()
    userListening = true
    userListeningAt = System.currentTimeMillis()
    poke()
    if (!dictate) chime("listen")
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
        say(L.t("I need the microphone permission. Open the Capri app.", "أحتاج صلاحية المايك. افتح تطبيق كابري."), false)
        return
    }
    refreshMicType()
    speakId++
    Voice.stop()
    tts?.stop()
    talking = false
    dictating = dictate
    if (dictate) showBubble(L.t("Dictating... say what to type.", "أسمعك... قل وش أكتب."), 12_000L, false)
    else showBubble(L.t("Listening...", "أسمعك..."), 12_000L, false)
    settle()

    // Her own ears (Whisper-style server) when chosen: better for Arabic dialects.
    if (prefs.getI("sttEngine", 0) == 1) {
        if (cloudListening) return
        cloudListening = true
        bg("job", this) {
            try {
                val txt = Ears.listen(this, prefs) { }
                h.post { heard(txt) }
            } catch (e: Throwable) {
                h.post { cloudListening = false; convoActive = false; say(L.t("Hearing problem: ", "مشكلة بالسمع: ") + (e.message ?: ""), false) }
            }
        }
        return
    }

    if (!SpeechRecognizer.isRecognitionAvailable(this)) {
        say(L.t("This phone has no speech recognizer. Pick her own ears in the Capri app.", "الجوال ما فيه تعرّف على الصوت. فعّل «أذنها الخاصة» من التطبيق."), false)
        return
    }
    recognizer?.destroy()
    val myToken = ++listenToken
    val r = SpeechRecognizer.createSpeechRecognizer(this)
    var partial = ""
    val retries = listenRetries
    r.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { if (!dictate) showBubble(L.t("Hearing you...", "أسمعك..."), 15_000L, false) }
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onError(error: Int) {
            if (recognizer !== r) return
            // she heard something but the recogniser gave up: use what she had
            if (partial.isNotBlank() && Listen.silent(error)) { listenRetries = 0; heard(partial); return }
            if (Listen.retryable(error) && retries < 2) {
                listenRetries = retries + 1
                h.postDelayed({ if (listenToken == myToken && !talking && !busy) startListening(dictate) }, 700)
                return
            }
            listenRetries = 0
            missed(error)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            if (recognizer !== r) return
            val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
            if (p.isBlank()) return
            partial = p
            if (!dictate) showBubble(p, 15_000L, false)   // she shows what she is hearing, live
        }
        override fun onResults(results: Bundle?) {
            if (recognizer !== r) return
            listenRetries = 0
            heard(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: partial.ifBlank { null })
        }
    })
    recognizer = r
    try {
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // let you pause and think: don't cut in after a short gap
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 4000L)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, SpeechLang.resolve(prefs.getS(SpeechLang.PREF, ""), L.locale(prefs).toLanguageTag())))
    } catch (e: Throwable) {
        CrashLog.record(this, e, "start listening")
        missed(Listen.CLIENT)
    }
}

internal fun CapriService.startWake() {
    refreshMicType()
    stopWake()
    val r = SpeechRecognizer.createSpeechRecognizer(this)
    wake = r
    wakeActive = true
    r.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onError(error: Int) {
            // silence and "no match" are normal while waiting; anything else backs off so it never spins the battery
            // an offline model that isn't installed: fall back to the normal recogniser instead of failing forever
            if (error == Listen.LANG_UNSUPPORTED || error == Listen.LANG_UNAVAILABLE) wakeOffline = false
            if (Listen.silent(error)) wakeFails = 0 else wakeFails = minOf(wakeFails + 1, 8)
            wakeNextAt = System.currentTimeMillis() + 300L + wakeFails * 1500L
            h.post { if (wake === r) stopWake() }
        }
        override fun onPartialResults(partialResults: Bundle?) { check(partialResults, false) }
        override fun onResults(results: Bundle?) {
            wakeFails = 0
            if (!check(results, true)) h.post { if (wake === r) stopWake() }
        }
        private fun check(b: Bundle?, final: Boolean): Boolean {
            val text = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return false
            val rest = Listen.afterName(text) ?: return false
            wakeCommit?.let { h.removeCallbacks(it) }
            if (final) {
                h.post { if (wake === r) { stopWake(); onWake(rest) } }
                return true
            }
            // she doesn't wait for the end of the sentence: once her name is heard and you pause a moment, she answers
            wakeRest = rest
            val c = Runnable { if (wake === r) { stopWake(); onWake(wakeRest) } }
            wakeCommit = c
            h.postDelayed(c, 1100L)
            return false
        }
    })
    try {
        muteBeep(true)
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, wakeOffline)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, SpeechLang.resolve(prefs.getS(SpeechLang.PREF, ""), L.locale(prefs).toLanguageTag())))
    } catch (e: Throwable) {
        wakeFails = minOf(wakeFails + 1, 8)
        wakeNextAt = System.currentTimeMillis() + 3000L
        stopWake()
    }
}
