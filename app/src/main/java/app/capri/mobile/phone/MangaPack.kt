package app.capri.mobile

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// The offline comic models: fetched once from Hugging Face, kept on the phone, used with no internet afterwards.
object MangaPack {
    class Part(val file: String, val url: String, val minBytes: Long, val mb: Int)

    private const val DETECTOR = "https://huggingface.co/ogkalu/comic-text-and-bubble-detector/resolve/main/"
    private const val READER = "https://huggingface.co/yifever/manga-ocr/resolve/main/"

    /** Finds bubbles and lettering on any comic page. */
    val detector = listOf(Part("bubbles.onnx", DETECTOR + "detector-v4-s_int8.onnx", 5_000_000, 11))
    /** Reads Japanese manga lettering, vertical and small text included. */
    val japanese = listOf(
        Part("ja-encoder.onnx", READER + "onnx/encoder_model_quantized.onnx", 40_000_000, 87),
        Part("ja-decoder.onnx", READER + "onnx/decoder_model_quantized.onnx", 10_000_000, 25),
        Part("ja-vocab.txt", READER + "vocab.txt", 10_000, 1))

    fun dir(ctx: Context) = File(ctx.filesDir, "mangapack").also { it.mkdirs() }
    fun file(ctx: Context, p: Part) = File(dir(ctx), p.file)
    fun has(ctx: Context, parts: List<Part>) = parts.all { file(ctx, it).length() >= it.minBytes }
    fun mb(parts: List<Part>) = parts.sumOf { it.mb }
    fun remove(ctx: Context) { MangaModels.close(); dir(ctx).deleteRecursively() }

    /** Downloads what is missing, continuing half files. Null = done, else why not. Blocks. */
    fun download(ctx: Context, parts: List<Part>, progress: (String) -> Unit): String? {
        for ((n, p) in parts.withIndex()) {
            val done = file(ctx, p)
            if (done.length() >= p.minBytes) continue
            val part = File(dir(ctx), p.file + ".part")
            var why = ""
            for (attempt in 1..5) {
                why = try { fetch(LocalTune.addressFor(p.url, attempt), part, p) { pc -> progress("${n + 1}/${parts.size} \u00B7 $pc%") } ?: "" }
                catch (e: Exception) { Swallow.note(e); e.message ?: "download failed" }
                if (why.isEmpty()) break
                Thread.sleep(1500L * attempt)
            }
            if (why.isNotEmpty()) return why
            if (part.length() < p.minBytes || !part.renameTo(done)) { part.delete(); return "the downloaded file is not the model" }
        }
        return null
    }

    private fun fetch(address: String, part: File, p: Part, percent: (Int) -> Unit): String? {
        var url = URL(address)
        var have = part.length()
        for (hop in 0..6) {
            val c = url.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false; c.connectTimeout = 20000; c.readTimeout = 45000
            c.setRequestProperty("Accept-Encoding", "identity")
            LocalTune.rangeHeader(have)?.let { c.setRequestProperty("Range", it) }
            val code = c.responseCode
            if (code in 301..308) { url = URL(url, c.getHeaderField("Location")); c.disconnect(); continue }
            if (code == 416) { part.delete(); return "starting over" }
            if (code != 200 && code != 206) return "HTTP $code"
            if (code == 200) have = 0
            val total = have + c.contentLengthLong
            var got = have
            var last = -1
            c.inputStream.use { input ->
                java.io.FileOutputStream(part, code == 206).use { out ->
                    val buf = ByteArray(128 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); got += n
                        if (total > 0) { val pc = (got * 100 / total).toInt(); if (pc != last) { last = pc; percent(pc) } }
                        if (got > 400_000_000L) return "file too big"
                    }
                }
            }
            return if (total > 0 && got < total) "the connection dropped" else null
        }
        return "too many redirects"
    }
}
