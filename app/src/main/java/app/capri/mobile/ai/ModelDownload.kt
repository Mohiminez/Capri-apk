package app.capri.mobile

import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.os.Build
import android.os.IBinder
import android.widget.Toast

/** What the model download is doing right now, readable from any screen. Listeners are called from a background thread: post to the UI thread. */
object DlState {
    @Volatile var name = ""
    @Volatile var phase = "idle"          // idle, downloading, checking, done, error
    @Volatile var percent = 0
    @Volatile var error: String? = null
    private val ls = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    fun listen(f: () -> Unit) { if (!ls.contains(f)) ls.add(f) }
    fun unlisten(f: () -> Unit) { ls.remove(f) }
    fun fire() { for (f in ls) try { f() } catch (e: Throwable) { Swallow.note(e) } }
    val busy: Boolean get() = phase == "downloading" || phase == "checking"
}

/** Downloads a model in a foreground service, so it keeps going when the app is closed and shows its progress in a notification. */
class ModelDownloadService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    private fun channel() {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(NotificationChannel("capri_download", "Capri downloads", NotificationManager.IMPORTANCE_LOW))
    }

    private fun note(title: String, text: String, pct: Int, ongoing: Boolean): Notification {
        val open = PendingIntent.getActivity(this, 5, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(this, "capri_download").setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text).setContentIntent(open).setOngoing(ongoing)
        if (ongoing) b.setProgress(100, pct.coerceIn(0, 100), pct <= 0)
        return b.build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val name = intent?.getStringExtra("name") ?: return START_NOT_STICKY
        val url = intent.getStringExtra("url") ?: return START_NOT_STICKY
        L.init(Prefs(this))
        channel()
        val first = note(L.t("Downloading the AI model", "جاري تنزيل موديل الذكاء"), name, 0, true)
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(77, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(77, first)
        } catch (e: Throwable) { stopSelf(); return START_NOT_STICKY }
        if (DlState.busy) return START_NOT_STICKY            // already running: this was a second tap
        DlState.name = name; DlState.phase = "downloading"; DlState.percent = 0; DlState.error = null; DlState.fire()
        val app = applicationContext
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        Thread {
            val prefs = Prefs(app)
            var lastNote = 0L
            val err = try {
                LocalLlm.download(app, url, name, prefs.getSecret("hfToken"), { ph -> DlState.phase = ph; DlState.fire() }) { p ->
                    DlState.percent = p; DlState.fire()
                    val now = System.currentTimeMillis()
                    if (now - lastNote > 1000) {
                        lastNote = now
                        val checking = DlState.phase == "checking"
                        nm.notify(77, note(if (checking) L.t("Checking the file", "أتأكد من الملف") else L.t("Downloading the AI model", "جاري تنزيل موديل الذكاء"), "$name  $p%", p, true))
                    }
                }
            } catch (e: Throwable) { e.message ?: "download failed" }
            if (err == null) {
                prefs.putS("localModel", name); prefs.putI("provider", Providers.LOCAL)
                DlState.phase = "done"; DlState.percent = 100; DlState.error = null
                nm.notify(78, note(L.t("The AI model is ready", "موديل الذكاء جاهز"), L.t("She can now think on your phone, even offline.", "الحين تقدر تفكر على جوالك حتى بدون نت."), 100, false).also { })
            } else {
                DlState.phase = "error"; DlState.error = err
                nm.notify(78, note(L.t("The download stopped", "التنزيل وقف"), L.t("Open Capri and press download again: it continues from where it stopped.", "افتح كابري واضغط تنزيل مرة ثانية: يكمل من حيث وقف."), 0, false))
            }
            DlState.fire()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }.start()
        return START_REDELIVER_INTENT
    }

    companion object {
        fun start(ctx: Context, name: String, url: String) {
            ctx.startForegroundService(Intent(ctx, ModelDownloadService::class.java).putExtra("name", name).putExtra("url", url))
        }
    }
}

object ModelDl {
    /** The checks before a big download: can this phone run it, is there room, are we on mobile data? Then starts it in the background. */
    fun begin(a: Activity, name: String, url: String, sizeMb: Int, onDeclined: () -> Unit = {}) {
        val ar = L.ar
        fun t(en: String, arabic: String) = if (ar) arabic else en
        fun say(msg: String) { try { AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert).setMessage(msg).setPositiveButton("OK", null).setOnDismissListener { onDeclined() }.show() } catch (e: Throwable) { Toast.makeText(a, msg, Toast.LENGTH_LONG).show(); onDeclined() } }
        if (DlState.busy) { Toast.makeText(a, t("A download is already running (see the notification).", "في تنزيل شغال (شوف الإشعار)."), Toast.LENGTH_LONG).show(); onDeclined(); return }
        val cap = LocalTune.capability(LocalLlm.totalMb(a), Build.SUPPORTED_ABIS.toList(), Build.VERSION.SDK_INT)
        if (cap.fit == LocalTune.Fit.NO) { say(t(cap.en, cap.ar)); return }
        if (sizeMb > 0) {
            val free = try { android.os.StatFs(LocalLlm.dir(a).path).availableBytes } catch (e: Exception) { Long.MAX_VALUE }
            val need = LocalTune.spaceNeededBytes(sizeMb * 1_000_000L, LocalLlm.partial(a, name))
            if (free < need) { say(t("Not enough storage: about ${need / 1_000_000} MB free are needed and you have ${free / 1_000_000} MB. Delete something and try again.", "المساحة ما تكفي: تحتاج حوالي ${need / 1_000_000} ميجا فاضية وعندك ${free / 1_000_000} ميجا. امسح شي وجرب مرة ثانية.")); return }
        }
        val metered = try { (a.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).isActiveNetworkMetered } catch (e: Throwable) { false }
        fun go() { ModelDownloadService.start(a, name, url) }
        if (metered) {
            try {
                AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(t("You're on mobile data", "أنت على بيانات الجوال"))
                    .setMessage(t("This download is " + (if (sizeMb > 0) "about $sizeMb MB" else "large") + ". It is much better on Wi-Fi, and it continues where it stopped if you switch.", "التنزيل " + (if (sizeMb > 0) "حوالي $sizeMb ميجا" else "كبير") + ". الأحسن على الواي فاي، ويكمل من حيث وقف لو غيّرت."))
                    .setPositiveButton(t("DOWNLOAD NOW", "نزّل الحين")) { _, _ -> go() }
                    .setNegativeButton(t("WAIT FOR WI-FI", "أنتظر الواي فاي")) { _, _ -> onDeclined() }
                    .setOnCancelListener { onDeclined() }
                    .show()
            } catch (e: Throwable) { go() }
        } else go()
    }
}
