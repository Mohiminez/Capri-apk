package app.capri.mobile

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.LongBuffer

// Runs the offline comic models. Every failure gives null, and the translator falls back to the built-in reader.
object MangaModels {
    private val env by lazy { OrtEnvironment.getEnvironment() }
    private var detector: OrtSession? = null
    private var encoder: OrtSession? = null
    private var decoder: OrtSession? = null
    private var vocab: List<String> = emptyList()
    @Volatile var lastError = ""

    private fun open(ctx: Context, p: MangaPack.Part): OrtSession {
        val o = OrtSession.SessionOptions()
        o.setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
        return env.createSession(MangaPack.file(ctx, p).path, o)
    }

    // planes of [size] x [size], each channel value passed through [scale]
    private fun pixels(bmp: Bitmap, size: Int, grey: Boolean, scale: (Int) -> Float): FloatBuffer {
        val small = Bitmap.createScaledBitmap(bmp, size, size, true)
        val px = IntArray(size * size); small.getPixels(px, 0, size, 0, 0, size, size)
        if (small !== bmp) small.recycle()
        val out = FloatArray(3 * size * size)
        for (i in px.indices) {
            val c = px[i]
            val l = if (grey) Cleaner.light(c) else 0
            out[i] = scale(if (grey) l else c shr 16 and 255)
            out[size * size + i] = scale(if (grey) l else c shr 8 and 255)
            out[2 * size * size + i] = scale(if (grey) l else c and 255)
        }
        return FloatBuffer.wrap(out)
    }

    /** Bubbles and text boxes of a page, in its own pixels. Null when the detector is missing or failed. */
    @Synchronized
    fun detect(ctx: Context, bmp: Bitmap): List<MangaVision.Found>? {
        if (!MangaPack.has(ctx, MangaPack.detector)) return null
        return try {
            val s = detector ?: open(ctx, MangaPack.detector[0]).also { detector = it }
            val made = ArrayList<OnnxTensor>()
            try {
                val inputs = HashMap<String, OnnxTensor>()
                for (name in s.inputNames) {
                    val t = if ("size" in name) {
                        val wh = longArrayOf(bmp.width.toLong(), bmp.height.toLong())
                        if ((s.inputInfo[name]?.info as? TensorInfo)?.type == OnnxJavaType.INT32) OnnxTensor.createTensor(env, IntBuffer.wrap(intArrayOf(bmp.width, bmp.height)), longArrayOf(1, 2))
                        else OnnxTensor.createTensor(env, LongBuffer.wrap(wh), longArrayOf(1, 2))
                    } else OnnxTensor.createTensor(env, pixels(bmp, 640, false) { it / 255f }, longArrayOf(1, 3, 640, 640))
                    made.add(t); inputs[name] = t
                }
                s.run(inputs).use { r ->
                    val names = s.outputNames.toList()
                    fun value(n: String) = r[names.indexOf(n)].value
                    val labels = when (val v = (value("labels") as Array<*>)[0]) { is LongArray -> IntArray(v.size) { v[it].toInt() }; is IntArray -> v; else -> throw Exception("labels") }
                    val boxes = ((value("boxes") as Array<*>)[0] as Array<*>).map { it as FloatArray }
                    val scores = (value("scores") as Array<*>)[0] as FloatArray
                    MangaVision.keep(labels, boxes, scores, bmp.width, bmp.height)
                }
            } finally { made.forEach { it.close() } }
        } catch (e: Throwable) { Swallow.note(e); lastError = "detector: " + e.message; null }
    }

    /** The Japanese text of one cut-out text box. Null when the reader is missing or failed. */
    @Synchronized
    fun readJapanese(ctx: Context, crop: Bitmap): String? {
        if (!MangaPack.has(ctx, MangaPack.japanese)) return null
        return try {
            val enc = encoder ?: open(ctx, MangaPack.japanese[0]).also { encoder = it }
            val dec = decoder ?: open(ctx, MangaPack.japanese[1]).also { decoder = it }
            if (vocab.isEmpty()) vocab = MangaPack.file(ctx, MangaPack.japanese[2]).readLines()
            OnnxTensor.createTensor(env, pixels(crop, 224, true) { (it / 255f - 0.5f) / 0.5f }, longArrayOf(1, 3, 224, 224)).use { picture ->
                enc.run(mapOf(enc.inputNames.first() to picture)).use { seen ->
                    val hidden = seen[0] as OnnxTensor
                    val ids = arrayListOf(2L)                  // [CLS] starts, [SEP] ends
                    val out = ArrayList<Int>()
                    while (out.size < 120) {
                        val next = OnnxTensor.createTensor(env, LongBuffer.wrap(ids.toLongArray()), longArrayOf(1, ids.size.toLong())).use { t ->
                            dec.run(mapOf("input_ids" to t, "encoder_hidden_states" to hidden)).use { r ->
                                val steps = (r[0].value as Array<*>)[0] as Array<*>
                                MangaVision.best(steps[steps.size - 1] as FloatArray)
                            }
                        }
                        if (next == 3) break
                        ids.add(next.toLong()); out.add(next)
                        if (MangaVision.looping(out)) break
                    }
                    MangaVision.decode(out, vocab).ifEmpty { null }
                }
            }
        } catch (e: Throwable) { Swallow.note(e); lastError = "reader: " + e.message; null }
    }

    @Synchronized
    fun close() {
        for (s in listOf(detector, encoder, decoder)) try { s?.close() } catch (e: Throwable) { Swallow.note(e) }
        detector = null; encoder = null; decoder = null; vocab = emptyList()
    }
}
