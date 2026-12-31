package app.capri.mobile

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.DeadObjectException
import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeoutException
import java.util.concurrent.TimeUnit

// Capri's handle on the sandbox. One request at a time; it blocks, so call from a worker thread, never from the main one.
object ExtClient {
    private var binder: IBinder? = null
    private var link: ServiceConnection? = null
    private var loaded = ""
    /** The latest check a site asked for, for screens whose failure arrives without its reason (a picture that didn't come). */
    @Volatile var lastCheck: SitePass.Needed? = null
    private val waiter = Executors.newCachedThreadPool()

    private fun connect(ctx: Context): IBinder {
        binder?.takeIf { it.isBinderAlive }?.let { return it }
        drop(ctx)
        val latch = CountDownLatch(1)
        val c = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) { binder = service; latch.countDown() }
            override fun onServiceDisconnected(name: ComponentName?) { binder = null }
        }
        link = c
        if (!ctx.bindService(Intent(ctx, ExtSandboxService::class.java), c, Context.BIND_AUTO_CREATE)) throw Exception("the sandbox did not start")
        if (!latch.await(15, TimeUnit.SECONDS)) throw Exception("the sandbox did not start")
        return binder ?: throw Exception("the sandbox did not start")
    }

    private fun drop(ctx: Context) {
        link?.let { try { ctx.unbindService(it) } catch (e: Exception) { Swallow.note(e) } }
        link = null; binder = null; loaded = ""
    }

    /** Returns the sandbox's answer; throws with its words when it says something went wrong. */
    @Synchronized
    fun ask(context: Context, pkg: String, header: String): ExtWire {
        val ctx = context.applicationContext
        val ext = ExtStore.installed(ctx).firstOrNull { it.pkg == pkg } ?: throw Exception(L.t("That extension was removed.", "هالإضافة انحذفت."))
        val key = "$pkg:${ext.code}"
        NetDns.fallback = Prefs(ctx).getB("mangaDns", true)
        // the person's choices for this extension go along; the sandbox takes them when it loads the source
        val kept = ExtStore.settings(ctx, pkg)
        val asked = if (kept.isEmpty()) header else header.dropLast(1) + ",\"saved\":" + kept + "}"
        repeat(3) { attempt ->
            // another extension, or a newer version: start an empty room
            if (loaded.isNotEmpty() && loaded != key) { drop(ctx); Thread.sleep(400) }
            val way = connect(ctx)
            val broker = ExtBroker(pass = { SitePass.find(ctx, pkg, it) })
            // the sandbox is not trusted to keep its own time: the wait for it happens on a thread that can be left behind
            val job = waiter.submit<ExtWire?> { exchange(way, pkg, key, ext, asked, broker) }
            try {
                val answer = job.get(130, TimeUnit.SECONDS)
                if (answer != null) {
                    loaded = key
                    val said = ModJson.readObject(answer.header)
                    val failed = said?.get("error") as? String
                    // a check page often shows up as an empty list rather than an error
                    val empty = listOf("items", "chapters", "pages").any { (said?.get(it) as? List<*>)?.isEmpty() == true }
                    broker.challenged?.let { if (failed != null || empty) { val need = SitePass.Needed(it, pkg); lastCheck = need; throw need } }
                    failed?.let { throw Exception(ExtTrouble.words(it)) }
                    return answer
                }
                drop(ctx); Thread.sleep(500)          // it was holding another extension and is ending itself
            } catch (e: TimeoutException) {
                end(way); drop(ctx)
                throw Exception(L.t("The extension stopped or took too long.", "الإضافة وقفت أو طولت هواي."))
            } catch (e: ExecutionException) {
                drop(ctx)
                if (attempt > 0 || e.cause !is DeadObjectException) throw Exception(L.t("The extension stopped or took too long.", "الإضافة وقفت أو طولت هواي."))
                Thread.sleep(500)
            } finally { broker.closed = true }
        }
        throw Exception(L.t("The sandbox did not answer.", "المكان المعزول ما ردّ."))
    }

    private fun exchange(way: IBinder, pkg: String, key: String, ext: ExtStore.Installed, header: String, broker: ExtBroker): ExtWire? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            ParcelFileDescriptor.open(ext.file, ParcelFileDescriptor.MODE_READ_ONLY).use { apk ->
                data.writeString(pkg); data.writeString(key); data.writeString(ext.classes); data.writeString(header)
                data.writeStrongBinder(broker)
                data.writeInt(1); apk.writeToParcel(data, 0)
                way.transact(ExtSandboxService.ASK, data, reply, 0)
                if (reply.readInt() != 1) return null
                val pipe = ParcelFileDescriptor.CREATOR.createFromParcel(reply)
                return ParcelFileDescriptor.AutoCloseInputStream(pipe).use { ExtWire.read(it) }
            }
        } finally { data.recycle(); reply.recycle() }
    }

    private fun end(way: IBinder) {
        val data = Parcel.obtain()
        try { way.transact(ExtSandboxService.END, data, null, IBinder.FLAG_ONEWAY) } catch (e: Exception) { Swallow.note(e) } finally { data.recycle() }
    }

    /** Called when an extension's file changes or goes: the running room holds the old one. */
    @Synchronized
    fun forget(context: Context) { if (loaded.isNotEmpty()) { binder?.let { end(it) }; drop(context.applicationContext) } }
}
