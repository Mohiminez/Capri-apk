package app.capri.mobile

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

/** Optional: with Shizuku running, set permissions up in one go and fall back to shell screenshots and taps. Never required. */
object ShizukuLink {
    const val PKG = "moe.shizuku.privileged.api"
    enum class State { NOT_INSTALLED, NOT_RUNNING, NEEDS_PERMISSION, READY }

    fun state(ctx: Context): State = try {
        if (Shizuku.pingBinder()) {
            if (!Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) State.READY else State.NEEDS_PERMISSION
        } else if (installed(ctx)) State.NOT_RUNNING else State.NOT_INSTALLED
    } catch (e: Throwable) { Swallow.note(e); State.NOT_RUNNING }

    private fun installed(ctx: Context) = try { ctx.packageManager.getPackageInfo(PKG, 0); true } catch (e: Exception) { false }

    fun ready(ctx: Context) = state(ctx) == State.READY

    fun request() { try { Shizuku.requestPermission(41) } catch (e: Throwable) { Swallow.note(e) } }

    fun open(ctx: Context) {
        try {
            val i = ctx.packageManager.getLaunchIntentForPackage(PKG) ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { Swallow.note(e) }
    }

    private fun start(cmd: String): Process {
        // newProcess is private in the library; it is the simplest way to run one command
        val m = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
        m.isAccessible = true
        return m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
    }

    /** true when the command ran and ended with 0. Call off the main thread. */
    fun run(cmd: String): Boolean = try {
        val p = start(cmd)
        p.inputStream.use { it.readBytes() }
        p.waitFor() == 0
    } catch (e: Throwable) { Swallow.note(e); false }

    fun screencap(): ByteArray? = try {
        val p = start("screencap -p")
        val b = p.inputStream.use { it.readBytes() }
        p.waitFor()
        b.takeIf { it.size > 100 }
    } catch (e: Throwable) { Swallow.note(e); null }

    fun tap(x: Int, y: Int) = run("input tap ${x.coerceAtLeast(0)} ${y.coerceAtLeast(0)}")
    fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, ms: Long) =
        run("input swipe ${x1.coerceAtLeast(0)} ${y1.coerceAtLeast(0)} ${x2.coerceAtLeast(0)} ${y2.coerceAtLeast(0)} ${ms.coerceIn(1, 10_000)}")

    fun steps(ctx: Context): List<ShizukuPlan.Step> {
        val declared = try { ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions?.toList() ?: emptyList() } catch (e: Exception) { emptyList() }
        return ShizukuPlan.steps(ctx.packageName, Build.VERSION.SDK_INT, declared, "app.capri.mobile.CapriNotifListener")
    }
}
