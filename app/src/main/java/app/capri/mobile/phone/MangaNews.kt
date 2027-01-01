package app.capri.mobile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent

// Looks for new chapters of the series you follow while the app is closed, and says so. Off until you switch it on (More).
object MangaNews {
    private const val JOB = 4108
    private const val NOTE = 43

    fun on(prefs: Prefs) = prefs.getB("mangaNews", false)

    fun schedule(ctx: Context) {
        try {
            val jobs = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (!on(Prefs(ctx))) { jobs.cancel(JOB); return }
            if (jobs.getPendingJob(JOB) != null) return
            jobs.schedule(JobInfo.Builder(JOB, ComponentName(ctx, MangaNewsJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setRequiresBatteryNotLow(true).setPeriodic(8 * 60 * 60_000L).setPersisted(true).build())
        } catch (e: Exception) { Swallow.note(e) }
    }

    /** Which to ask about this time: finished stories are left alone, and the one asked longest ago goes first. */
    fun turn(series: List<Shelf.Series>, asked: (String) -> Long, max: Int = 40): List<Shelf.Series> =
        series.filter { it.source != "files" && it.status != "completed" && it.status != "cancelled" }.sortedBy { asked(it.id) }.take(max)

    /** One line per series: "Title +3". */
    fun lines(found: List<Pair<String, Int>>): String = found.sortedByDescending { it.second }.take(8).joinToString("\n") { "${it.first.take(60)}  +${it.second}" } +
        (if (found.size > 8) "\n\u2026" else "")

    /** Called off the main thread. */
    fun check(ctx: Context, going: () -> Boolean) {
        val prefs = Prefs(ctx)
        if (!on(prefs)) return
        L.init(prefs)
        val found = ArrayList<Pair<String, Int>>()
        val began = System.currentTimeMillis()
        for (s in turn(ShelfStore.all(ctx), { prefs.getL("newsAt$it", 0L) })) {
            // Android allows a job about ten minutes
            if (!going() || System.currentTimeMillis() - began > 7 * 60_000L) break
            prefs.putL("newsAt" + s.id, System.currentTimeMillis())
            try {
                val before = s.chapters.size
                val now = ShelfStore.follow(ctx, s.source, s.ref, s.title, "") ?: continue
                if (now.chapters.size > before) found.add(now.title to now.chapters.size - before)
            } catch (e: Throwable) { Swallow.note(e) }
        }
        if (found.isEmpty()) return
        try {
            val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!manager.areNotificationsEnabled()) return
            manager.createNotificationChannel(NotificationChannel("capri_chapters", "New chapters", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(ctx, NOTE, Intent(ctx, ShelfActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val text = lines(found)
            manager.notify(NOTE, Notification.Builder(ctx, "capri_chapters").setSmallIcon(R.drawable.ic_stat).setContentTitle(L.t("New chapters", "فصول جديدة"))
                .setContentText(text.substringBefore('\n')).setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build())
        } catch (e: Exception) { Swallow.note(e) }
    }
}

class MangaNewsJob : JobService() {
    @Volatile private var going = true
    override fun onStartJob(params: JobParameters?): Boolean {
        going = true
        val app = applicationContext
        bg("manga-news", app) { try { MangaNews.check(app) { going } } finally { jobFinished(params, false) } }
        return true
    }
    override fun onStopJob(params: JobParameters?): Boolean { going = false; return false }
}
