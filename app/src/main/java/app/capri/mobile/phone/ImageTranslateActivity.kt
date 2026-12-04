package app.capri.mobile

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Share a picture to "Translate picture with Capri" (a screenshot of a chat, a menu, a sign, a manga page, a game screen) and get it back with every
 * piece of text replaced by its translation, drawn right where the original was. All on the phone: the words are read with ML Kit and translated with
 * the offline language pack. The result can be saved to Pictures/Capri or shared.
 */
class ImageTranslateActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private lateinit var status: TextView
    private lateinit var image: ImageView
    private lateinit var save: Button
    private lateinit var share: Button
    private var result: Bitmap? = null
    private var savedUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.init(prefs)
        val d = resources.displayMetrics.density
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF08080E.toInt()); setPadding((12 * d).toInt(), (24 * d).toInt(), (12 * d).toInt(), (12 * d).toInt()) }
        status = TextView(this).apply { setTextColor(0xFFFFFFFF.toInt()); textSize = 14f; text = L.t("Reading the picture...", "أقرأ الصورة...") }
        image = ImageView(this).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        save = Button(this).apply { text = L.t("SAVE", "احفظ"); isEnabled = false; setOnClickListener { saveIt(false) } }
        share = Button(this).apply { text = L.t("SHARE", "شارك"); isEnabled = false; setOnClickListener { saveIt(true) } }
        val close = Button(this).apply { text = L.t("CLOSE", "سكّر"); setOnClickListener { finish() } }
        for (b in listOf(save, share, close)) row.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(status); root.addView(image, LinearLayout.LayoutParams(-1, 0, 1f)); root.addView(row)
        setContentView(root)

        @Suppress("DEPRECATION")
        val uri: Uri? = try { intent.getParcelableExtra(Intent.EXTRA_STREAM) } catch (e: Exception) { null } ?: intent.data
        if (uri == null) { status.text = L.t("No picture came with it.", "ما وصلت صورة."); return }
        val app = applicationContext
        bg("image-translate", app) { try { work(uri) } catch (e: Throwable) { CrashLog.record(app, e, "translating a picture"); ui { status.text = L.t("Something went wrong with this picture.", "صار خطأ مع هالصورة.") } } }
    }

    private fun ui(f: () -> Unit) = runOnUiThread { if (!isFinishing) f() }

    private fun decode(uri: Uri): Bitmap? {
        val max = 2200
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var sample = 1
        while (o.outWidth / sample > max * 2 || o.outHeight / sample > max * 2) sample *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val raw = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
        val big = maxOf(raw.width, raw.height)
        return if (big > max) { val k = max.toFloat() / big; Bitmap.createScaledBitmap(raw, (raw.width * k).toInt(), (raw.height * k).toInt(), true) } else raw
    }

    private fun work(uri: Uri) {
        val bmp = decode(uri)
        if (bmp == null) { ui { status.text = L.t("I couldn't open this picture.", "ما قدرت أفتح هالصورة.") }; return }
        ui { image.setImageBitmap(bmp) }
        val tgtName = prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }
        val tgt = Lens.tag(tgtName)
        if (tgt == null) { ui { status.text = L.t("The on-phone translator doesn't have $tgtName. Pick another language in the Capri settings.", "مترجم الجوال ما عنده $tgtName. اختر لغة ثانية من إعدادات كابري.") }; return }
        val from = prefs.getS("translateFrom", "")
        var blocks: List<Lens.Block> = emptyList()
        for (k in Lens.readers(from, 0)) { val b = OfflineTranslate.recognize(bmp, k); if (Lens.enough(b)) { blocks = b; break } }
        val usable = Lens.merge(blocks).filter { Lens.worth(it.text) }.take(40)
        if (usable.isEmpty()) { ui { status.text = L.t("I can't find any text in this picture.", "ما لقيت نص بهالصورة.") }; return }
        val fallback = Lens.tag(from) ?: "en"
        val glossary = Glossary.parse(prefs.getS("translateGlossary", ""))
        val items = ArrayList<LensView.Item>()
        for ((i, b) in usable.withIndex()) {
            ui { status.text = L.t("Translating ${i + 1} of ${usable.size}...", "أترجم ${i + 1} من ${usable.size}...") + if (i == 0 && !OfflineTranslate.isReady(OfflineTranslate.sourceOf(b.text, fallback), tgt)) "\n" + L.t("Getting the language pack, one time only (needs internet)...", "أنزّل حزمة اللغة، مرة وحدة بس (تحتاج نت)...") else "" }
            val src = OfflineTranslate.sourceOf(b.text, fallback)
            if (src == tgt || Lens.alreadyTarget(b.text, tgt)) continue
            val tr = TransMemory.translate(this, b.text, src, tgt, prefs.getS("translateGlossary", "").hashCode()) {
                if (glossary.isEmpty()) OfflineTranslate.translate(b.text, src, tgt) else Glossary.join(Glossary.split(b.text, glossary)) { OfflineTranslate.translate(it, src, tgt) }
            }
            if (tr != null) items.add(LensView.Item(tr, b.l, b.t, b.r, b.b))
        }
        if (items.isEmpty()) { ui { status.text = L.t("Nothing needed translating, or the language pack couldn't be downloaded.", "ما في شي يحتاج ترجمة، أو ما انحملت حزمة اللغة.") }; return }
        val out = bmp.copy(Bitmap.Config.ARGB_8888, true)
        val unit = out.width / 360f                                 // a 360 dp wide phone: 1 dp = this many pixels of the picture
        LensDraw.draw(Canvas(out), items, Themes.accent(prefs), unit, unit)
        result = out
        TransMemory.save(this)
        ui { image.setImageBitmap(out); status.text = L.t("Translated into $tgtName: ${items.size} texts.", "انترجمت إلى $tgtName: ${items.size} نص."); save.isEnabled = true; share.isEnabled = true }
    }

    private fun saveIt(thenShare: Boolean) {
        val bmp = result ?: return
        try {
            var uri = savedUri
            if (uri == null) {
                if (Build.VERSION.SDK_INT < 29) { Toast.makeText(this, L.t("Saving needs Android 10 or newer.", "الحفظ يحتاج أندرويد 10 أو أحدث."), Toast.LENGTH_LONG).show(); return }
                val cv = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "capri_translated_" + System.currentTimeMillis() + ".png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Capri")
                }
                uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: throw IllegalStateException("no uri")
                contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                savedUri = uri
                if (!thenShare) Toast.makeText(this, L.t("Saved in Pictures/Capri", "انحفظت في Pictures/Capri"), Toast.LENGTH_LONG).show()
            } else if (!thenShare) Toast.makeText(this, L.t("Already saved in Pictures/Capri", "محفوظة من قبل في Pictures/Capri"), Toast.LENGTH_SHORT).show()
            if (thenShare) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), L.t("Share the translated picture", "شارك الصورة المترجمة")))
        } catch (e: Exception) { Toast.makeText(this, L.t("Couldn't save the picture.", "ما قدرت أحفظ الصورة."), Toast.LENGTH_LONG).show() }
    }
}
