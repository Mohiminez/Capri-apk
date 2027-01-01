package app.capri.mobile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Translates whole chapters in the background, with a notification showing how far it got. Finished pages open instantly in the reader. */
class MangaWorkService : Service() {
    class Job(val series: String, val chapter: String, val translate: Boolean = true)

    companion object {
        private val queue = ArrayList<Job>()
        @Volatile var current: Job? = null
        @Volatile var progress = ""
        @Volatile private var round = 0

        fun waiting(series: String, chapter: String) = synchronized(queue) { queue.any { it.series == series && it.chapter == chapter } } ||
            current?.let { it.series == series && it.chapter == chapter } == true

        fun add(ctx: Context, series: String, chapters: List<String>, translate: Boolean = true) {
            synchronized(queue) { for (c in chapters) if (!waiting(series, c)) queue.add(Job(series, c, translate)) }
            val i = Intent(ctx, MangaWorkService::class.java)
            try { if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i) } catch (e: Exception) { Swallow.note(e) }
        }

        fun stop() { synchronized(queue) { queue.clear() }; round++ }
        fun queued(): List<Job> = synchronized(queue) { queue.toList() }
        fun drop(job: Job) { synchronized(queue) { queue.remove(job) } }
    }

    private var working = false

    override fun onBind(intent: Intent?): IBinder? = null

    private fun note(text: String): Notification {
        val stop = PendingIntent.getService(this, 1, Intent(this, MangaWorkService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = PendingIntent.getActivity(this, 2, Intent(this, ShelfActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION")
        return Notification.Builder(this, "capri_manga").setSmallIcon(R.drawable.ic_stat).setContentTitle(L.t("Manga", "المانجا"))
            .setContentText(text).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open).addAction(0, L.t("Stop", "وقف"), stop).build()
    }

    private fun show(text: String) {
        progress = text
        try { (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(31, note(text)) } catch (e: Exception) { Swallow.note(e) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        L.init(Prefs(this))
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(NotificationChannel("capri_manga", "Manga translation", NotificationManager.IMPORTANCE_LOW))
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(31, note("..."), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(31, note("..."))
        } catch (e: Exception) { Swallow.note(e); stopSelf(); return START_NOT_STICKY }
        if (intent?.action == "stop") stop()
        if (!working) {
            working = true
            bg("manga-work", applicationContext) {
                try { run() } finally { current = null; progress = ""; android.os.Handler(mainLooper).post { finished() } }
            }
        }
        return START_NOT_STICKY
    }

    // on the main thread, like onStartCommand, so a chapter added at the last moment is not left behind
    private fun finished() {
        if (synchronized(queue) { queue.isNotEmpty() }) {
            bg("manga-work", applicationContext) { try { run() } finally { current = null; progress = ""; android.os.Handler(mainLooper).post { finished() } } }
            return
        }
        working = false
        @Suppress("DEPRECATION")
        stopForeground(true)
        stopSelf()
    }

    private fun run() {
        val mine = round
        val app = applicationContext
        val prefs = Prefs(app)
        var failed = 0
        var check: SitePass.Needed? = null
        var last: Job? = null
        var engine: MangaEngine? = null
        while (mine == round) {
            val job = synchronized(queue) { if (queue.isEmpty()) null else queue.removeAt(0) } ?: break
            current = job
            try {
                val s = ShelfStore.load(app, job.series) ?: continue
                val label = s.title + " " + Shelf.label(s.chapters.firstOrNull { it.id == job.chapter }?.number ?: -1.0)
                val files = ShelfStore.ensurePages(app, job.series, job.chapter) { n, of -> show("$label \u00B7 " + L.t("downloading $n/$of", "تنزيل $n/$of")) }
                if (files.isEmpty()) { failed++; continue }
                if (!job.translate) { last = job; continue }
                // names and context carry over within a series only
                if (engine == null || last?.series != job.series) engine = MangaEngine(app, prefs, ShelfStore.book(app, s)) { mine == round }
                last = job
                val done = ShelfStore.done(app, job.series, job.chapter)
                val setup = MangaCache.settings(app, prefs)
                var bad = 0
                for ((n, f) in files.withIndex()) {
                    if (mine != round) return
                    show("$label \u00B7 " + L.t("page ${n + 1}/${files.size}", "صفحة ${n + 1}/${files.size}"))
                    try {
                        val key = MangaCache.key(f, setup)
                        if (MangaCache.lines(done, key) != null) continue
                        val bmp = MangaCache.decode(f) ?: throw Exception("not a picture")
                        val out = engine.translate(bmp)
                        if (mine != round) return
                        if (out.problem.isEmpty()) MangaCache.store(done, key, out.picture, out.lines, out.regions) else bad++
                        out.picture.recycle(); bmp.recycle()
                    } catch (e: Throwable) { Swallow.note(e); bad++ }
                }
                if (bad == 0) ShelfStore.edit(app, job.series) { x -> x.chapters.firstOrNull { it.id == job.chapter }?.translated = true } else failed++
            } catch (e: Throwable) { Swallow.note(e); failed++; if (e is SitePass.Needed) check = e }
        }
        if (mine == round && (last != null || check != null)) {
            val text = check?.message.orEmpty().ifEmpty { if (failed == 0) L.t("Ready to read.", "جاهزة للقراءة.") else L.t("Finished, but $failed chapter(s) have pages left. Start again to complete them.", "خلصت، بس $failed فصل بيه صفحات ناقصة. شغّلها مرة ثانية تكمل.") }
            try {
                (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(32, Notification.Builder(this, "capri_manga").setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle("Capri").setContentText(text).setStyle(Notification.BigTextStyle().bigText(text)).setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(this, 2, Intent(this, ShelfActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build())
            } catch (e: Exception) { Swallow.note(e) }
        }
    }
}
