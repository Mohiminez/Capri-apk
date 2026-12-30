package app.capri.mobile

import android.app.Activity
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView

/** Small interface helpers shared by the settings app: they respect "remove animations", feel the same everywhere, and work on any screen size. */
object UiKit {
    fun sideInset(widthPx: Int, density: Float, maxDp: Int = 680) = UiMath.sideInset(widthPx, density, maxDp)
    fun snackMs(text: String) = UiMath.snackMs(text)
    fun fontFactor(level: Int) = UiMath.fontFactor(level)
    fun nextScale(level: Int) = UiMath.nextScale(level)

    /** False when the person turned animations off in the system settings (accessibility "remove animations"). */
    fun motionOk(ctx: Context): Boolean = try {
        val p = Prefs(ctx)
        UiMath.motion(p.getI("motionMode", 0), Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f, p.getB("calmUi", false))
    } catch (e: Exception) { true }

    /** The split-colour jitters: off in the LIGHT and OFF motion settings. */
    fun glitchOk(ctx: Context): Boolean = motionOk(ctx) && try { Prefs(ctx).getI("motionMode", 0) != UiMath.LIGHT } catch (e: Exception) { true }

    /** A button that dips a little under the finger and ticks on release, like a real key. */
    fun press(v: View) {
        val ok = motionOk(v.context)
        val ticks = try { Prefs(v.context).getB("touchTicks", true) } catch (e: Exception) { true }
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (ok) view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(70).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (ok) view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    if (e.actionMasked == MotionEvent.ACTION_UP && ticks) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (e.actionMasked == MotionEvent.ACTION_UP) UiSound.play(view.context, UiSound.PRESS)
                }
            }
            false
        }
    }

    /** A text box whose edge lights up while you type in it. */
    fun focusRing(e: EditText, dp: Int, idle: Int, lit: Int, fill: Int, radiusDp: Int = 10) {
        fun paint(on: Boolean) { e.background = GradientDrawable().apply { cornerRadius = (radiusDp * dp / 1f); setColor(fill); setStroke(if (on) (2 * dp) else dp, if (on) lit else idle) } }
        paint(false)
        e.setOnFocusChangeListener { _, has -> paint(has) }
    }

    private var snack: TextView? = null

    /** One themed message at the bottom (replaces the system toast, which ignores the app's look), read aloud by TalkBack, tap to dismiss. */
    fun snack(a: Activity, msg: String, dp: Int, bg: android.graphics.drawable.Drawable?, ink: Int): Boolean {
        return try {
            val root = a.window.decorView as? FrameLayout ?: return false
            snack?.let { old -> (old.parent as? ViewGroup)?.removeView(old) }
            val tv = TextView(a)
            tv.text = msg
            tv.setTextColor(ink)
            tv.textSize = 14f
            tv.maxLines = 6
            tv.setPadding(18 * dp, 12 * dp, 18 * dp, 12 * dp)
            tv.background = bg
            tv.elevation = 12f * dp
            tv.gravity = Gravity.CENTER_VERTICAL
            val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            lp.setMargins(16 * dp, 0, 16 * dp, 92 * dp)
            root.addView(tv, lp)
            snack = tv
            tv.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            tv.announceForAccessibility(msg)
            val ok = motionOk(a)
            if (ok) { tv.alpha = 0f; tv.translationY = 14f * dp; tv.animate().alpha(1f).translationY(0f).setDuration(160).start() }
            fun gone() { if (ok) tv.animate().alpha(0f).setDuration(180).withEndAction { (tv.parent as? ViewGroup)?.removeView(tv); if (snack === tv) snack = null }.start() else { (tv.parent as? ViewGroup)?.removeView(tv); if (snack === tv) snack = null } }
            tv.setOnClickListener { gone() }
            tv.postDelayed({ if (tv.parent != null) gone() }, snackMs(msg))
            true
        } catch (e: Throwable) { false }
    }
}
