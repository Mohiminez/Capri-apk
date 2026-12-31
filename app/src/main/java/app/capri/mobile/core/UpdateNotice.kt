package app.capri.mobile

import android.app.Activity
import android.app.AlertDialog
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
import android.net.Uri

// Tells the person, without being asked, that a newer build is out, with its download link: a window when the app is opened and a
// notification when it is not. It can be switched off (More, or the window's own button for one version).
object UpdateNotice {
    private const val JOB = 4107
    private const val NOTE = 41
    private const val EVERY = 3 * 60 * 60_000L
    @Volatile private var shown = ""
    @Volatile private var asking = false

    fun on(prefs: Prefs) = prefs.getB("autoUpdate", true)

    private fun keep(prefs: Prefs, i: Updater.Info?) {
        prefs.putS("updateFound", if (i == null) "" else listOf(i.version, i.build.toString(), i.page, i.apk.orEmpty(), i.notes).joinToString("\u0001"))
    }

    /** The last answer, while it is still newer than what is installed. */
    private fun known(ctx: Context, prefs: Prefs): Updater.Info? {
        val p = prefs.getS("updateFound", "").split('\u0001')
        if (p.size < 5) return null
        val info = Updater.Info(p[0], p[2], p[3].ifEmpty { null }, p[4], p[1].toIntOrNull() ?: 0)
        return info.takeIf { Updater.isNewer(it.version, Updater.current(ctx), it.build, Updater.build(ctx)) }
    }

    fun link(i: Updater.Info) = i.apk ?: i.page

    fun onOpen(a: Activity) {
        val prefs = Prefs(a)
        if (!on(prefs) || asking) return
        val app = a.applicationContext
        asking = true
        bg("update-open", app) {
            try {
                if (System.currentTimeMillis() - prefs.getL("updateAsked", 0L) > EVERY) {
                    // a failed request keeps the earlier answer
                    Updater.check(app)?.let { keep(prefs, it) }
                    prefs.putL("updateAsked", System.currentTimeMillis())
                }
                val info = known(app, prefs) ?: return@bg
                a.runOnUiThread { show(a, prefs, info) }
            } finally { asking = false }
        }
    }

    private fun show(a: Activity, prefs: Prefs, info: Updater.Info) {
        if (a.isFinishing || a.isDestroyed || shown == info.id || prefs.getS("updateSkip", "") == info.id) return
        shown = info.id
        try {
            AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("A new version of Capri is out", "نزل تحديث جديد لكابري"))
                .setMessage((if (info.notes.isNotEmpty()) info.notes.take(900) + "\n\n" else "") + L.t("Download it and install it over this one: your things stay.\n\n", "نزّله وثبّته فوق الحالي: كل أشيائك تبقى.\n\n") + link(info))
                .setPositiveButton(L.t("Download", "تنزيل")) { _, _ -> try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link(info)))) } catch (e: Exception) { Swallow.note(e) } }
                .setNeutralButton(L.t("Skip this one", "تجاوز هذا")) { _, _ -> prefs.putS("updateSkip", info.id) }
                .setNegativeButton(L.t("Later", "لاحقاً"), null).show()
        } catch (e: Exception) { Swallow.note(e) }
    }

    /** Looks a couple of times a day even when the app stays closed. */
    fun schedule(ctx: Context) {
        try {
            val jobs = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (jobs.getPendingJob(JOB) != null) return
            jobs.schedule(JobInfo.Builder(JOB, ComponentName(ctx, UpdateJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(12 * 60 * 60_000L).setPersisted(true).build())
        } catch (e: Exception) { Swallow.note(e) }
    }

    /** Called off the main thread. One notification for each new build. */
    fun background(ctx: Context) {
        val prefs = Prefs(ctx)
        if (!on(prefs)) return
        val info = Updater.check(ctx) ?: return
        keep(prefs, info)
        if (prefs.getS("updateNotified", "") == info.id || prefs.getS("updateSkip", "") == info.id) return
        L.init(prefs)
        try {
            val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!manager.areNotificationsEnabled()) return
            manager.createNotificationChannel(NotificationChannel("capri_update", "App updates", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(ctx, NOTE, Intent(Intent.ACTION_VIEW, Uri.parse(link(info))), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val text = L.t("Tap to download it. Install it over this one.", "اضغط حتى تنزّله، وثبّته فوق الحالي.")
            manager.notify(NOTE, Notification.Builder(ctx, "capri_update").setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(L.t("A new version of Capri is out", "نزل تحديث جديد لكابري")).setContentText(text).setContentIntent(open).setAutoCancel(true).build())
            prefs.putS("updateNotified", info.id)
        } catch (e: Exception) { Swallow.note(e) }
    }
}

class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val app = applicationContext
        bg("update-job", app) { try { UpdateNotice.background(app) } finally { jobFinished(params, false) } }
        return true
    }
    override fun onStopJob(params: JobParameters?) = false
}
