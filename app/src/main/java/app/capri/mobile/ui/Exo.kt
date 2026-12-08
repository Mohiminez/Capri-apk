package app.capri.mobile

import android.content.res.AssetManager
import android.graphics.Typeface

/**
 * Exo 2 (SIL Open Font License, bundled in assets/fonts with its licence), the typeface CapriCore uses.
 * It is a variable font, so each weight is asked for by name; if the phone cannot make it, the old Barlow font is used instead.
 */
object Exo {
    const val FILE = "fonts/Exo2-Variable.ttf"
    fun clampWeight(w: Int) = w.coerceIn(100, 900)

    fun load(am: AssetManager, weight: Int, fallback: Typeface): Typeface = try {
        Typeface.Builder(am, FILE).setFontVariationSettings("'wght' " + clampWeight(weight)).build() ?: fallback
    } catch (e: Throwable) { Swallow.note(e); fallback }

    fun on(p: Prefs) = p.getB("exoFont", true)
}
