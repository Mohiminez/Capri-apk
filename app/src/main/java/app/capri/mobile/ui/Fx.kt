package app.capri.mobile

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import android.widget.TextView

/** The small moving touches that give the app her Night City look: a glitch when something appears, typed lines, a heartbeat. All skipped under Calm mode / Remove animations. */
object Fx {
    /** A quick RGB-split style jitter, then settles. */
    fun glitch(v: View, dp: Float, delayMs: Long = 0L, ms: Long = 260L) {
        if (!UiKit.motionOk(v.context)) return
        try {
            val a = ValueAnimator.ofFloat(0f, 1f)
            a.duration = ms; a.startDelay = delayMs
            a.addUpdateListener { x ->
                val (dx, al) = FxMath.glitch(x.animatedFraction)
                v.translationX = dx * dp; v.alpha = al
            }
            a.addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(an: android.animation.Animator) { v.translationX = 0f; v.alpha = 1f }
                override fun onAnimationCancel(an: android.animation.Animator) { v.translationX = 0f; v.alpha = 1f }
            })
            a.start()
        } catch (e: Throwable) { v.translationX = 0f; v.alpha = 1f }
    }

    /** Types [text] into [tv] letter by letter (the previous typing of the same view is cancelled). */
    fun type(tv: TextView, text: String) {
        (tv.getTag(R_TYPE) as? ValueAnimator)?.cancel()
        if (!UiKit.motionOk(tv.context) || text.length < 2) { tv.text = text; return }
        try {
            val a = ValueAnimator.ofFloat(0f, 1f)
            a.duration = FxMath.typeMs(text.length)
            a.addUpdateListener { x -> tv.text = text.substring(0, FxMath.typed(text.length, x.animatedFraction)) }
            a.addListener(object : android.animation.AnimatorListenerAdapter() { override fun onAnimationEnd(an: android.animation.Animator) { tv.text = text } })
            tv.setTag(R_TYPE, a)
            a.start()
        } catch (e: Throwable) { tv.text = text }
    }

    /** A slow pulse, like a heartbeat, for the "awake" light. Stops by itself when the view goes away. */
    fun heartbeat(v: View, on: Boolean) {
        (v.getTag(R_BEAT) as? ObjectAnimator)?.cancel()
        v.setTag(R_BEAT, null)
        v.alpha = 1f
        if (!on || !UiKit.motionOk(v.context)) return
        try {
            val a = ObjectAnimator.ofFloat(v, View.ALPHA, 1f, 0.4f)
            a.duration = 1100; a.repeatCount = ValueAnimator.INFINITE; a.repeatMode = ValueAnimator.REVERSE
            v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(x: View) {}
                override fun onViewDetachedFromWindow(x: View) { a.cancel() }
            })
            v.setTag(R_BEAT, a)
            a.start()
        } catch (e: Throwable) { v.alpha = 1f }
    }

    private val R_TYPE = 0x7f0a0001.toInt()
    private val R_BEAT = 0x7f0a0002.toInt()
}
