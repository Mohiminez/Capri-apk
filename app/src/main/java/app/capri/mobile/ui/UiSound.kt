package app.capri.mobile

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool

/** The interface sounds (from the desktop app). Quiet on silent or vibrate, and off with the SOUND switch. */
object UiSound {
    const val PRESS = "ui-press"
    const val OPEN = "mf-open"
    const val OFF = "switch-off"
    const val SAVED = "saved"
    const val DENIED = "denied"
    const val NOTIFY = "notify"
    val all = listOf(PRESS, OPEN, OFF, SAVED, DENIED, NOTIFY)

    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()

    fun play(ctx: Context, name: String) {
        try {
            if (!Prefs(ctx).getB("uiSounds", true) || Prefs(ctx).getB("quiet", false)) return
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            val p = pool ?: load(ctx.applicationContext)
            ids[name]?.let { p.play(it, 0.5f, 0.5f, 0, 0, 1f) }
        } catch (e: Throwable) { Swallow.note(e) }
    }

    /** the first tap after start is silent: the pool is still loading */
    private fun load(app: Context): SoundPool {
        val p = SoundPool.Builder().setMaxStreams(3)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        pool = p
        for (n in all) app.assets.openFd("sfx/$n.wav").use { ids[n] = p.load(it, 1) }
        return p
    }
}
