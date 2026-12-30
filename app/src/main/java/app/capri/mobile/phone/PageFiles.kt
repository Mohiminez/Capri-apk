package app.capri.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.util.zip.ZipInputStream

// Turns what you hand her (pictures, a CBZ/ZIP, a PDF) into numbered page files in a folder.
object PageFiles {
    const val MAX_PAGES = 250
    const val MAX_FILE = 25_000_000
    private const val MAX_TOTAL = 300_000_000L

    private fun natural(s: String) = Regex("\\d+").replace(s.lowercase()) { it.value.padStart(8, '0') }

    /** Adds the pages of [u] to [out]. Call from a worker thread. */
    fun add(ctx: Context, u: Uri, d: File, out: MutableList<File>) {
        val head = ByteArray(4)
        ctx.contentResolver.openInputStream(u)?.use { it.read(head) }
        when {
            head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() -> unzip(ctx, u, d, out)
            head[0] == '%'.code.toByte() && head[1] == 'P'.code.toByte() -> pdf(ctx, u, d, out)
            else -> ctx.contentResolver.openInputStream(u)?.use { input -> val f = File(d, "p%04d".format(out.size)); f.writeBytes(Zips.readCapped(input, MAX_FILE)); out.add(f) }
        }
    }

    private fun unzip(ctx: Context, u: Uri, d: File, out: MutableList<File>) {
        val found = ArrayList<Pair<String, File>>()
        var total = 0L
        val start = out.size
        ctx.contentResolver.openInputStream(u)?.use { input ->
            ZipInputStream(input).use { z ->
                while (found.size < MAX_PAGES && total < MAX_TOTAL) {
                    val e = z.nextEntry ?: break
                    val n = e.name.lowercase()
                    if (e.isDirectory || n.substringAfterLast('.') !in setOf("jpg", "jpeg", "png", "webp") || "__macosx" in n) continue
                    // the entry's name is only used for sorting, never as a path
                    val f = File(d, "z${start}_${found.size}")
                    val bytes = Zips.readCapped(z, MAX_FILE); total += bytes.size; f.writeBytes(bytes)
                    found.add(e.name to f)
                }
            }
        }
        found.sortedBy { natural(it.first) }.forEach { out.add(it.second) }
    }

    private fun pdf(ctx: Context, u: Uri, d: File, out: MutableList<File>) {
        val copy = File(d, "doc.pdf")
        ctx.contentResolver.openInputStream(u)?.use { input -> copy.writeBytes(Zips.readCapped(input, MAX_TOTAL.toInt())) }
        ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { r ->
                for (k in 0 until minOf(r.pageCount, MAX_PAGES)) {
                    r.openPage(k).use { page ->
                        val w = 1400
                        val h = (w.toLong() * page.height / maxOf(1, page.width)).toInt().coerceIn(1, 6000)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(0xFFFFFFFF.toInt())
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val f = File(d, "d%04d".format(out.size))
                        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                        bmp.recycle(); out.add(f)
                    }
                }
            }
        }
        copy.delete()
    }
}
