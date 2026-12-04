package app.capri.mobile

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentifier
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.TextRecognizerOptionsInterface
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.TimeUnit

/**
 * The on-phone translator behind Lens: Google's ML Kit reads the words in a picture (Latin, Japanese, Korean, Chinese models ship inside the app)
 * and translates them with a small language pack (about 30 MB each, downloaded once, then it works with no internet and no brain). Everything here
 * blocks, so call it from a worker thread. Any failure gives null or an empty list and the caller falls back to her brain.
 */
object OfflineTranslate {
    private val readers = HashMap<Int, TextRecognizer>()
    private val translators = HashMap<String, Translator>()
    private val ready = HashSet<String>()
    @Volatile private var identifier: LanguageIdentifier? = null

    private fun reader(kind: Int): TextRecognizer = synchronized(readers) {
        readers.getOrPut(kind) {
            val o: TextRecognizerOptionsInterface = when (kind) {
                1 -> JapaneseTextRecognizerOptions.Builder().build()
                2 -> KoreanTextRecognizerOptions.Builder().build()
                3 -> ChineseTextRecognizerOptions.Builder().build()
                else -> TextRecognizerOptions.DEFAULT_OPTIONS
            }
            TextRecognition.getClient(o)
        }
    }

    /** The text blocks of [bmp] read by reader [kind] (0 Latin, 1 Japanese, 2 Korean, 3 Chinese), in bitmap pixels. */
    fun recognize(bmp: Bitmap, kind: Int): List<Lens.Block> {
        return try {
            val text = Tasks.await(reader(kind).process(InputImage.fromBitmap(bmp, 0)), 8, TimeUnit.SECONDS)
            val out = ArrayList<Lens.Block>()
            for (b in text.textBlocks) {
                val r = b.boundingBox ?: continue
                val t = b.text.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
                if (t.isNotEmpty()) out.add(Lens.Block(t, r.left, r.top, r.right, r.bottom))
            }
            out
        } catch (e: Throwable) { emptyList() }
    }

    /** The language of Latin-script text ("en", "fr"...), or null when the detector cannot tell. */
    fun identify(text: String): String? {
        return try {
            val id = identifier ?: synchronized(this) { identifier ?: LanguageIdentification.getClient().also { identifier = it } }
            val tag = Tasks.await(id.identifyLanguage(text), 3, TimeUnit.SECONDS)
            if (tag == "und" || tag.isNullOrBlank()) null else tag
        } catch (e: Throwable) { null }
    }

    private fun translator(src: String, tgt: String): Translator = synchronized(translators) {
        translators.getOrPut("$src>$tgt") { Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(tgt).build()) }
    }

    fun isReady(src: String, tgt: String) = synchronized(ready) { "$src>$tgt" in ready }

    /** Makes sure the language pack for src -> tgt is on the phone (downloads it the first time; needs internet once). false = it could not. */
    fun prepare(src: String, tgt: String, seconds: Long = 120): Boolean {
        if (src == tgt) return true
        if (isReady(src, tgt)) return true
        return try {
            Tasks.await(translator(src, tgt).downloadModelIfNeeded(DownloadConditions.Builder().build()), seconds, TimeUnit.SECONDS)
            synchronized(ready) { ready.add("$src>$tgt") }
            true
        } catch (e: Throwable) { false }
    }

    /** [text] from [src] into [tgt], or null when the pack is missing or something failed. */
    fun translate(text: String, src: String, tgt: String): String? {
        if (src == tgt) return text
        if (!prepare(src, tgt)) return null
        return try { Tasks.await(translator(src, tgt).translate(text), 10, TimeUnit.SECONDS)?.trim()?.ifEmpty { null }?.let { if (tgt == "ar") ArabicFix.polish(it) else it } } catch (e: Throwable) { null }
    }

    /** What language a piece of screen text is in: the alphabet when it settles it, else the detector, else [fallback]. */
    fun sourceOf(text: String, fallback: String): String =
        Lens.tagFor(Lens.script(text)) ?: Lens.pickSource(text, if (text.length >= 40) identify(text) else null, fallback)

    fun close() {
        synchronized(readers) { readers.values.forEach { try { it.close() } catch (e: Throwable) { Swallow.note(e) } }; readers.clear() }
        synchronized(translators) { translators.values.forEach { try { it.close() } catch (e: Throwable) { Swallow.note(e) } }; translators.clear() }
        try { identifier?.close() } catch (e: Throwable) { Swallow.note(e) }
        identifier = null
        synchronized(ready) { ready.clear() }
    }
}
