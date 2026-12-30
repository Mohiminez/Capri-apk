package app.capri.mobile

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Points kept in the pref "points". */
object PointsStore {
    private fun day() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun state(ctx: Context): Points.State {
        val s = Points.read(Prefs(ctx).getS("points", ""))
        return if (s.day == day()) s else s.copy(day = day(), counts = emptyMap(), paid = emptyMap())
    }

    @Synchronized
    fun event(ctx: Context, id: String) {
        try { val p = Prefs(ctx); p.putS("points", Points.write(Points.event(Points.read(p.getS("points", "")), id, day()))) } catch (e: Throwable) { Swallow.note(e) }
    }

    @Synchronized
    fun buyGold(ctx: Context): Boolean {
        val before = state(ctx)
        val after = Points.buyGold(before)
        if (after == before) return false
        Prefs(ctx).putS("points", Points.write(after))
        return true
    }
}
