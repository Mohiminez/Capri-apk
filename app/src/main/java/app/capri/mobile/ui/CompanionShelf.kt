package app.capri.mobile

import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

// The shelf: look at a character (picture, what it is like, how it greets) before putting it on, as on the desktop.

/** Her standing figure (the first idle frame) or Johnny's portrait. Companion packs have no body of their own on the phone. */
internal fun MainActivity.standingPicture(id: String): Bitmap? = try {
    if (id == Characters.JOHNNY_ID) assets.open("looks/johnny/portrait.webp").use { BitmapFactory.decodeStream(it) }
    else assets.open("sprites/idle.webp").use { BitmapFactory.decodeStream(it) }?.let { sheet ->
        Bitmap.createBitmap(sheet, 0, 0, minOf(116, sheet.width), minOf(384, sheet.height))
    }
} catch (e: Throwable) { Swallow.note(e); null }

internal fun MainActivity.shelfPreview(id: String, name: String, about: String, pack: Companions.Pack?, wear: () -> Unit) {
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.setPadding(dp(18), dp(8), dp(18), dp(8))
    standingPicture(id)?.let { picture ->
        val v = ImageView(this)
        v.setImageBitmap(picture)
        v.adjustViewBounds = true
        v.scaleType = ImageView.ScaleType.FIT_CENTER
        v.contentDescription = t("$name, standing preview", "$name، معاينة")
        box.addView(v, LinearLayout.LayoutParams(-1, dp(220)))
    }
    body(box, about, 14f, Night.white)
    if (pack != null) {
        if (pack.author.isNotEmpty()) note(box, t("By ", "من ") + pack.author)
        if (pack.id != Characters.JOHNNY_ID) note(box, t("On the phone this character looks like Capri.", "على الجوال شكل هالشخصية مثل كابري."))
        if (pack.wake.isNotEmpty()) note(box, t("Also answers to: ", "تصحى بعد على: ") + pack.wake.joinToString(t(", ", "، ")))
        for (g in pack.greetings) body(box, "\u201C$g\u201D", 13f, Night.alpha(Night.white, 210))
        note(box, pack.personality.replace("{name}", pack.name).take(600) + if (pack.personality.length > 600) "\u2026" else "")
    }
    val scroll = ScrollView(this)
    scroll.addView(box)
    darkDialog(AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(name)
        .setView(scroll)
        .setPositiveButton(t("USE THIS CHARACTER", "استعمل هالشخصية")) { _, _ -> wear() }
        .setNegativeButton(t("BACK", "رجوع"), null)
        .create())
}
