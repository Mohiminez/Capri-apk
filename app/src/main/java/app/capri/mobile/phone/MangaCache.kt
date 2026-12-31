package app.capri.mobile

import java.io.File
import java.security.MessageDigest

// Translated pages are kept, so opening a chapter again is instant and costs her brain nothing.
object MangaCache {
    private const val MAX_BYTES = 250_000_000L

    /** The same picture translated with the same settings. */
    fun key(source: File, settings: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        source.inputStream().use { input -> val buf = ByteArray(65536); while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        md.update(settings.toByteArray())
        return md.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")
    private fun unesc(s: String) = Regex("\\\\(.)").replace(s) { when (it.groupValues[1]) { "t" -> "\t"; "n" -> "\n"; else -> it.groupValues[1] } }

    fun picture(dir: File, key: String) = File(dir, "$key.jpg")

    /** The lines of a finished page, or null when it is not kept. */
    fun lines(dir: File, key: String): List<Pair<String, String>>? {
        val text = File(dir, "$key.txt")
        if (!text.isFile || !picture(dir, key).isFile) return null
        picture(dir, key).setLastModified(System.currentTimeMillis()); text.setLastModified(System.currentTimeMillis())
        return text.readText().lines().filter { '\t' in it }.map { unesc(it.substringBefore('\t')) to unesc(it.substringAfter('\t')) }
    }

    /** Call after [picture] was written; the lines file marks the page as complete. */
    fun finish(dir: File, key: String, lines: List<Pair<String, String>>) {
        File(dir, "$key.txt").writeText(lines.joinToString("\n") { esc(it.first) + "\t" + esc(it.second) })
    }

    private const val MAX_PIXELS = 24_000_000L      // a manhwa strip of 800 by 30,000 keeps its full size, so its words stay readable

    /** Everything that changes how a page comes out. The reader and the background translator must agree on it. */
    fun settings(ctx: android.content.Context, prefs: Prefs) = listOf("translateTo", "translateFrom", "translateGlossary").joinToString("|") { prefs.getS(it, "") } +
        "|" + prefs.getI("translateDialect", 0) + "|" + prefs.getI("mangaEngine", 0) + "|" + prefs.getS("mangaFixes", "") +
        "|" + MangaPack.has(ctx, MangaPack.detector) + MangaPack.has(ctx, MangaPack.japanese)

    /** A page picture at a size the phone can hold; width is what keeps letters readable, so a long strip stays long. */
    fun decode(f: File): android.graphics.Bitmap? {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(f.path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        var sample = 1
        while (o.outWidth / sample > 2200 || (o.outWidth.toLong() / sample) * (o.outHeight / sample) > MAX_PIXELS) sample *= 2
        return android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample; inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888; inMutable = true
        })
    }

    fun store(dir: File, key: String, page: android.graphics.Bitmap, lines: List<Pair<String, String>>) {
        picture(dir, key).outputStream().use { page.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
        finish(dir, key, lines)
    }

    /** Drops the longest unread pages when the folder grows too big. */
    fun trim(dir: File, max: Long = MAX_BYTES) {
        var total = 0L
        for (f in dir.listFiles().orEmpty().sortedByDescending { it.lastModified() }) { total += f.length(); if (total > max) f.delete() }
    }
}
