package app.capri.mobile

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/** one static track per sound, made the first time it is heard */
class ChessSoundPlayer {
    private val tracks = HashMap<ChessSounds.Kind, AudioTrack>()

    fun play(k: ChessSounds.Kind) {
        try {
            val t = tracks.getOrPut(k) {
                val s = ChessSounds.samples(k)
                AudioTrack(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    AudioFormat.Builder().setSampleRate(ChessSounds.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                    s.size * 2, AudioTrack.MODE_STATIC, 0).also { it.write(s, 0, s.size) }
            }
            t.stop(); t.reloadStaticData(); t.play()
        } catch (e: Throwable) { Swallow.note(e) }
    }

    fun release() { for (t in tracks.values) try { t.release() } catch (e: Throwable) { Swallow.note(e) }; tracks.clear() }
}
