package app.capri.mobile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** A card with the picture and name of what they asked about, over whatever they are doing. */
class PictureActivity : Activity() {
    companion object {
        fun show(ctx: Context, f: Lookup.Found, query: String) {
            try {
                ctx.startActivity(Intent(ctx, PictureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra("title", f.title).putExtra("about", f.about).putExtra("image", f.image).putExtra("page", f.page).putExtra("query", query))
            } catch (e: Exception) { Swallow.note(e) }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        L.init(Prefs(this)); Night.useFrom(Prefs(this))
        build(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); intent = i; build(i) }

    private fun build(i: Intent) {
        val title = i.getStringExtra("title") ?: return finish()
        val about = i.getStringExtra("about") ?: ""
        val image = i.getStringExtra("image") ?: ""
        val page = i.getStringExtra("page") ?: ""
        val query = i.getStringExtra("query")?.ifBlank { title } ?: title
        val card = LinearLayout(this); card.orientation = LinearLayout.VERTICAL; card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Night.ground); setStroke(dp(1), Night.cyan) }
        card.addView(TextView(this).apply { text = title; textSize = 20f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Night.white); setPadding(0, 0, 0, dp(10)) })
        if (image.isNotEmpty()) {
            val iv = ImageView(this); iv.adjustViewBounds = true; iv.scaleType = ImageView.ScaleType.FIT_CENTER; iv.maxHeight = (resources.displayMetrics.heightPixels * 0.45f).toInt()
            iv.minimumHeight = dp(160)
            card.addView(iv, LinearLayout.LayoutParams(-1, -2))
            bg("picture", this) {
                val bytes = Lookup.imageBytes(image)
                val bmp = bytes?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
                runOnUiThread { if (!isDestroyed && bmp != null) { iv.minimumHeight = 0; iv.setImageBitmap(bmp) } }
            }
        }
        if (about.isNotEmpty()) card.addView(TextView(this).apply { text = about; textSize = 14f; setTextColor(Night.white); setLineSpacing(0f, 1.15f); setPadding(0, dp(10), 0, 0) })
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL; row.setPadding(0, dp(12), 0, 0)
        fun button(label: String, go: () -> Unit) {
            val t = TextView(this); t.text = label; t.textSize = 12.5f; t.typeface = Typeface.DEFAULT_BOLD; t.gravity = Gravity.CENTER; t.setTextColor(Night.cyan)
            t.setPadding(dp(6), dp(11), dp(6), dp(11))
            t.background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Night.field); setStroke(dp(1), Night.rule) }
            t.setOnClickListener { go() }
            row.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        fun browse(target: String) { startActivity(Intent(this, BrowserActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("target", target)); finish() }
        button(L.t("MORE PICTURES", "صور أكثر")) { browse(BrowserKit.imagesUrl(Prefs(this).getI("browserEngine", 0), query)) }
        if (page.startsWith("https://")) button(L.t("READ", "اقرأ")) { browse(page) }
        button(L.t("CLOSE", "سكّر")) { finish() }
        card.addView(row)
        val scroll = ScrollView(this); scroll.isFillViewport = true
        val holder = LinearLayout(this); holder.gravity = Gravity.CENTER; holder.setPadding(dp(18), dp(30), dp(18), dp(30))
        holder.addView(card, LinearLayout.LayoutParams(-1, -2))
        holder.setOnClickListener { finish() }
        card.isClickable = true
        scroll.addView(holder, -1, -1)
        setContentView(scroll)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        window.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}
