package app.capri.mobile

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Playback effects from CapriCore's "Voice effects" (Clean, Subtle cybernetic, Radio link, Holographic room, Synthetic), rebuilt
 * for a phone: a band filter, soft drive, ring-modulated electronic timbre, echo and a small room, mixed with the clean voice
 * and limited. Same preset values as the PC version. It colours whatever voice you picked and imitates nobody.
 * Works on the voices made on the phone (Kokoro, Arabic); cloud voices arrive as MP3 and are left as they are.
 * Pure Kotlin: no Android classes.
 */
object VoiceFx {
    const val PREF = "voiceFx"

    /** Amounts as on the PC: intensity, reverb, delay, filter, glitch up to 200; mix and electronic up to 100; carrier 20..200 Hz. */
    class Settings(
        val key: String, val en: String, val ar: String,
        val intensity: Int = 40, val mix: Int = 25, val reverb: Int = 0, val delay: Int = 0, val filter: Int = 0,
        val glitch: Int = 0, val electronic: Int = 0, val carrierHz: Int = 60
    ) { val clean get() = key == "clean" }

    val presets: List<Settings> = listOf(
        Settings("clean", "Clean (no effects)", "نقي (بدون مؤثرات)"),
        Settings("cybernetic", "Subtle cybernetic", "سايبرنتيك خفيف", 145, 68, 28, 35, 58, 122, 20, 48),
        Settings("radio", "Radio link", "اتصال راديو", 92, 94, 0, 0, 151, 26),
        Settings("holographic", "Holographic room", "غرفة هولوغرام", 48, 60, 160, 125, 16, 0),
        Settings("synthetic", "Synthetic", "صناعي", 104, 87, 0, 0, 33, 0, 68, 84),
        Settings("halo", "Halo (hers)", "هالة (صوتها)", 60, 30, 40, 32, 0, 0, 14, 90),
        Settings("grit", "Grit (his)", "خشونة (صوته)", 118, 34, 16, 0, 62)
    )

    fun byKey(k: String): Settings = presets.firstOrNull { it.key == k } ?: presets[0]

    fun indexOf(k: String) = presets.indexOfFirst { it.key == k }.let { if (it < 0) 0 else it }

    /** Extra samples the echo and room need to ring out (at most two seconds, like the PC version). */
    fun tailSamples(s: Settings, rate: Int): Int =
        if (s.clean) 0 else (rate * (s.reverb / 200f * 1.4f + s.delay / 200f * 0.5f).coerceAtMost(2f)).toInt()

    fun process(x: FloatArray, rate: Int, s: Settings): FloatArray {
        if (s.clean || x.isEmpty()) return x
        val n = x.size + tailSamples(s, rate)
        var y = FloatArray(n).also { x.copyInto(it) }

        // band filter: the higher the amount, the thinner the voice (a radio keeps roughly 500 to 2800 Hz)
        if (s.filter > 0) {
            val f = (s.filter / 200f).coerceIn(0f, 1f)
            y = lowPass(highPass(y, rate, 60f + f * 440f), rate, 9000f - f * 6200f)
        }
        // electronic timbre: ring modulation against a low carrier
        if (s.electronic > 0) {
            val m = (s.electronic / 100f).coerceIn(0f, 1f) * 0.85f
            val w = 2.0 * PI * s.carrierHz.coerceIn(20, 200) / rate
            for (k in y.indices) y[k] = y[k] * (1 - m) + y[k] * sin(w * k).toFloat() * m
        }
        // drive: grit grows with intensity
        if (s.intensity > 100) {
            val g = 1f + (s.intensity - 100) / 100f * 2.5f
            val norm = tanh(g)
            for (k in y.indices) y[k] = tanh(y[k] * g) / norm
        }
        // echo
        if (s.delay > 0) {
            val d = (rate * 0.09f).toInt().coerceAtLeast(1)
            val fb = 0.15f + (s.delay / 200f) * 0.4f
            for (k in d until y.size) y[k] += y[k - d] * fb
        }
        // small room
        if (s.reverb > 0) y = room(y, rate, (s.reverb / 200f).coerceIn(0f, 1f))

        // mix with the clean voice, then keep the peaks in bounds
        val mix = (s.mix / 100f).coerceIn(0f, 1f)
        val out = FloatArray(n)
        for (k in 0 until n) out[k] = (if (k < x.size) x[k] else 0f) * (1 - mix) + y[k] * mix
        return limit(out)
    }

    private fun lowPass(x: FloatArray, rate: Int, hz: Float): FloatArray {
        val a = 1f - exp(-2.0 * PI * hz.coerceAtLeast(50f) / rate).toFloat()
        val y = FloatArray(x.size); var p = 0f
        for (k in x.indices) { p += a * (x[k] - p); y[k] = p }
        return y
    }

    private fun highPass(x: FloatArray, rate: Int, hz: Float): FloatArray {
        val lp = lowPass(x, rate, hz)
        return FloatArray(x.size) { x[it] - lp[it] }
    }

    // four combs and two all-passes (Schroeder), sized for the sample rate
    private fun room(x: FloatArray, rate: Int, amount: Float): FloatArray {
        val sc = rate / 44100f
        val combs = intArrayOf(1557, 1617, 1491, 1422).map { (it * sc).toInt().coerceAtLeast(8) }
        val fb = 0.62f + amount * 0.26f
        val wet = FloatArray(x.size)
        for (d in combs) {
            val buf = FloatArray(d); var i = 0
            for (k in x.indices) { val o = buf[i]; buf[i] = x[k] + o * fb; wet[k] += o * 0.25f; i = (i + 1) % d }
        }
        var y = wet
        for (d0 in intArrayOf(225, 556)) {
            val d = (d0 * sc).toInt().coerceAtLeast(4); val buf = FloatArray(d); var i = 0
            val z = FloatArray(y.size)
            for (k in y.indices) { val o = buf[i]; val v = y[k] + o * 0.5f; buf[i] = v; z[k] = o - v * 0.5f; i = (i + 1) % d }
            y = z
        }
        val level = 0.15f + amount * 0.85f
        return FloatArray(x.size) { x[it] + y[it] * level }
    }

    private fun limit(x: FloatArray): FloatArray {
        var peak = 0f
        for (v in x) peak = maxOf(peak, abs(v))
        if (peak <= 0.98f) return x
        val g = 0.98f / peak
        return FloatArray(x.size) { x[it] * g }
    }
}
