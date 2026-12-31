package app.capri.mobile

import android.app.Application
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.os.Process
import dalvik.system.InMemoryDexClassLoader
import eu.kanade.tachiyomi.source.Source
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * The closed room. The manifest makes this an isolated process: Android gives it its own user id, no permissions, no network and none of
 * Capri's files. It receives the extension's APK as an open file and a single way out, the broker, which checks every address. One
 * extension per process: asked for another, it ends itself and a fresh one is started.
 */
class ExtSandboxService : Service() {
    private var loaded = ""
    private var sources: List<Source> = emptyList()
    @Volatile private var broker: IBinder? = null
    private val worker = Executors.newCachedThreadPool()

    override fun onBind(intent: Intent?): IBinder = door

    // OkHttp is normally set up by a helper Android does not run in an isolated process; without it, any site that sets a cookie for its
    // whole domain would fail. Asked by name because only the phone's build of OkHttp has it.
    override fun onCreate() {
        super.onCreate()
        try {
            val ok = Class.forName("okhttp3.OkHttp")
            ok.getMethod("initialize", android.content.Context::class.java).invoke(ok.getField("INSTANCE").get(null), applicationContext)
        } catch (e: Exception) { Swallow.note(e) }
    }

    private val door = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code == END) { Process.killProcess(Process.myPid()); return true }
            if (code != ASK || reply == null) return super.onTransact(code, data, reply, flags)
            val pkg = data.readString().orEmpty()
            val key = data.readString().orEmpty()        // package and version
            val classes = data.readString().orEmpty()
            val header = data.readString().orEmpty()
            val way = data.readStrongBinder()
            val apk = if (data.readInt() == 1) ParcelFileDescriptor.CREATOR.createFromParcel(data) else null
            val answer = synchronized(this@ExtSandboxService) {
                if (loaded.isNotEmpty() && loaded != key) null else try {
                    broker = way
                    // loading runs the extension's code too, so it is inside the timed job: a source stuck in a loop must not hold Capri forever
                    val job = worker.submit<ExtWire> {
                        if (loaded.isEmpty()) {
                            ExtHost.prepare(applicationContext as? Application) { ask(it) }
                            ExtHost.restore(header)          // before the sources are made: some read their settings at once
                            sources = ExtHost.load(open(apk!!), pkg, classes)
                            loaded = key
                        }
                        ExtHost.answer(sources, ExtWire(header))
                    }
                    job.get(100, TimeUnit.SECONDS)
                } catch (e: java.util.concurrent.TimeoutException) {
                    Process.killProcess(Process.myPid()); null
                } catch (e: Throwable) {
                    ExtWire("{\"error\":" + Shelf.quote((e.javaClass.simpleName + ": " + (e.message ?: "")).take(300)) + "}")
                }
            }
            try { apk?.close() } catch (e: Exception) { Swallow.note(e) }
            if (answer == null) { reply.writeInt(0); worker.execute { Thread.sleep(200); Process.killProcess(Process.myPid()) }; return true }
            val pipe = ParcelFileDescriptor.createPipe()
            worker.execute { try { ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { answer.write(it) } } catch (e: Exception) { Swallow.note(e) } }
            reply.writeInt(1)
            pipe[0].writeToParcel(reply, android.os.Parcelable.PARCELABLE_WRITE_RETURN_VALUE)
            return true
        }
    }

    /** The file is the clean copy Capri made at install: only the checked code and the extension's own text files. */
    private fun open(apk: ParcelFileDescriptor): ClassLoader {
        val dex = sortedMapOf<String, ByteBuffer>()
        val files = HashMap<String, ByteArray>()
        var total = 0L
        ZipInputStream(FileInputStream(apk.fileDescriptor).buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val bytes = Zips.readCapped(zip, ExtPack.MAX_ENTRY, true)
                total += bytes.size
                require(total <= ExtPack.MAX_TOTAL) { "extension too big" }
                if (ExtPack.isDex(e.name)) dex[e.name] = ByteBuffer.wrap(bytes) else files[e.name] = bytes
            }
        }
        require(dex.isNotEmpty()) { "no code in this extension" }
        val parent = Resources(files, classLoader)
        if (Build.VERSION.SDK_INT >= 27) return InMemoryDexClassLoader(dex.values.toTypedArray(), parent)
        require(dex.size == 1) { "this extension needs Android 8.1 or newer" }
        return InMemoryDexClassLoader(dex.values.first(), parent)
    }

    /** Extensions read their translations with getResourceAsStream, which a dex loaded from memory cannot answer. */
    private class Resources(private val files: Map<String, ByteArray>, parent: ClassLoader?) : ClassLoader(parent) {
        override fun findResource(name: String): URL? {
            val bytes = files[name] ?: return null
            return URL(null, "extension:$name", object : URLStreamHandler() {
                override fun openConnection(u: URL) = object : URLConnection(u) {
                    override fun connect() {}
                    override fun getInputStream() = ByteArrayInputStream(bytes)
                }
            })
        }
    }

    private fun ask(request: ExtWire): ExtWire {
        val way = broker ?: throw java.io.IOException("no way out")
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            require(request.body.size <= MAX_SEND) { "request too big" }
            data.writeString(request.header); data.writeByteArray(request.body)
            if (!way.transact(ASK, data, reply, 0)) throw java.io.IOException("Capri did not answer")
            val pipe = ParcelFileDescriptor.CREATOR.createFromParcel(reply)
            return ParcelFileDescriptor.AutoCloseInputStream(pipe).use { ExtWire.read(it) }
        } finally { data.recycle(); reply.recycle() }
    }

    companion object {
        const val ASK = IBinder.FIRST_CALL_TRANSACTION
        const val END = IBinder.FIRST_CALL_TRANSACTION + 1
        const val MAX_SEND = 256 * 1024
    }
}
