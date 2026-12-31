package app.capri.mobile

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

// Stores and installed extensions on disk. Extensions are not installed into Android: the APK file is kept in Capri's private folder and only
// opened inside the sandbox. It blocks: call from a worker thread.
object ExtStore {
    class Installed(val pkg: String, val name: String, val version: String, val code: Long, val classes: String, val file: File, val sources: List<ExtIndex.Src>)
    class Repo(val address: String, val name: String, val key: String, val list: List<ExtIndex.Ext>)

    private fun home(ctx: Context) = File(ctx.filesDir, "ext").also { it.mkdirs() }
    private fun repoFile(ctx: Context, address: String) = File(home(ctx), "repo-" + ShelfStore.idFor(address))
    fun apk(ctx: Context, pkg: String) = File(home(ctx), "$pkg.apk")

    fun repos(prefs: Prefs) = prefs.getS("mangaExtRepos", "").lines().filter { it.isNotBlank() }

    private fun unzip(b: ByteArray) = if (b.size > 2 && b[0] == 0x1f.toByte() && b[1] == 0x8b.toByte()) GZIPInputStream(b.inputStream()).use { Zips.readCapped(it, 32 * 1024 * 1024, true) } else b

    /** Reads a store from its address, following the pointers inside it. */
    fun read(ctx: Context, address: String): Repo {
        var at = githubRaw(address.trim())
        var name = ""
        var key = ""
        var listAt = ""
        repeat(4) {
            val bytes = unzip(ShelfStore.bytes(ctx, at))
            if (listAt.isNotEmpty()) return Repo(address, name, key, ExtIndex.parseList(bytes, at))
            val s = ExtIndex.parse(bytes, at)
            if (s.name.isNotEmpty()) name = s.name
            if (s.key.isNotEmpty()) key = s.key
            s.list?.let { return Repo(address, name, key, it) }
            if (!s.nextIsStore) listAt = s.next
            at = s.next
        }
        throw IllegalArgumentException("this store points around in circles")
    }

    /** A link to a file's page on GitHub is turned into the file itself. */
    fun githubRaw(a: String): String = Regex("https://github\\.com/([^/]+)/([^/]+)/(?:blob|raw)/(.+)").matchEntire(a)?.let { m -> "https://raw.githubusercontent.com/${m.groupValues[1]}/${m.groupValues[2]}/${m.groupValues[3]}" } ?: a

    fun add(ctx: Context, prefs: Prefs, address: String): Int {
        val r = read(ctx, address)
        require(r.key.isNotEmpty()) { "this store does not say who signs its extensions" }
        save(ctx, r)
        prefs.putS("mangaExtRepos", (repos(prefs) - address + address).joinToString("\n"))
        return r.list.count { ExtIndex.supported(it) }
    }

    fun remove(ctx: Context, prefs: Prefs, address: String) { repoFile(ctx, address).delete(); prefs.putS("mangaExtRepos", (repos(prefs) - address).joinToString("\n")) }

    private fun save(ctx: Context, r: Repo) {
        fun q(s: String) = Shelf.quote(s)
        repoFile(ctx, r.address).writeText("{\"name\":" + q(r.name) + ",\"signingKey\":" + q(r.key) + ",\"extensions\":[" + r.list.joinToString(",") { e ->
            "{\"name\":" + q(e.name) + ",\"packageName\":" + q(e.pkg) + ",\"resources\":{\"apkUrl\":" + q(e.apk) + ",\"iconUrl\":" + q(e.icon) + "},\"extensionLib\":" + q(e.lib) + ",\"versionCode\":\"" + e.code +
                "\",\"versionName\":" + q(e.version) + ",\"contentWarning\":" + q(if (e.adult) "NSFW" else "SAFE") + ",\"sources\":[" +
                e.sources.joinToString(",") { "{\"id\":" + q(it.id) + ",\"name\":" + q(it.name) + ",\"language\":" + q(it.lang) + "}" } + "]}"
        } + "]}")
    }

    /** The store as it was last read, without the network. */
    fun cached(ctx: Context, address: String): Repo? {
        val f = repoFile(ctx, address).takeIf { it.isFile } ?: return null
        val s = ExtIndex.parse(f.readBytes(), "https://saved.invalid/")
        return Repo(address, s.name, s.key, s.list.orEmpty())
    }

    fun installed(ctx: Context): List<Installed> = home(ctx).listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull { f ->
        val m = ModJson.readObject(f.readText()) ?: return@mapNotNull null
        val pkg = f.name.removeSuffix(".json")
        val file = apk(ctx, pkg).takeIf { it.isFile } ?: return@mapNotNull null
        val sources = (m["sources"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map { ExtIndex.Src(it["id"] as? String ?: "", it["name"] as? String ?: "", it["lang"] as? String ?: "") }
        Installed(pkg, m["name"] as? String ?: pkg, m["version"] as? String ?: "", (m["code"] as? Double)?.toLong() ?: 0, m["classes"] as? String ?: return@mapNotNull null, file, sources)
    }.sortedBy { it.name.lowercase() }

    /** The settings a person chose for an extension's sources, as the sandbox wrote them. */
    private fun settingsFile(ctx: Context, pkg: String) = File(home(ctx), "$pkg.settings")
    fun settings(ctx: Context, pkg: String): String = settingsFile(ctx, pkg).takeIf { it.isFile && it.length() < MAX_SETTINGS }?.readText() ?: ""
    @Synchronized
    fun keepSettings(ctx: Context, pkg: String, file: String, entries: String) {
        val all = LinkedHashMap<String, String>()
        (ModJson.readObject(settings(ctx, pkg)) ?: emptyMap()).forEach { (name, v) -> all[name] = json(v) }
        (ModJson.readObject(entries) ?: return).forEach { (name, v) -> if (name == file) all[name] = json(v) }
        val text = "{" + all.entries.joinToString(",") { Shelf.quote(it.key) + ":" + it.value } + "}"
        if (text.length < MAX_SETTINGS) settingsFile(ctx, pkg).writeText(text)
    }
    fun json(v: Any?): String = when (v) {
        is Map<*, *> -> "{" + v.entries.joinToString(",") { Shelf.quote(it.key.toString()) + ":" + json(it.value) } + "}"
        is List<*> -> "[" + v.joinToString(",") { json(it) } + "]"
        is String -> Shelf.quote(v)
        null -> "null"
        else -> v.toString()
    }
    private const val MAX_SETTINGS = 200_000

    fun uninstall(ctx: Context, pkg: String) { settingsFile(ctx, pkg).delete(); ExtClient.forget(ctx); SitePass.forget(ctx, pkg); ExtSeries.forgetAbout(); apk(ctx, pkg).delete(); File(home(ctx), "$pkg.json").delete() }

    private fun signer(ctx: Context, pkg: String) = File(home(ctx), "$pkg.json").takeIf { it.isFile }?.let { ModJson.readObject(it.readText())?.get("signer") as? String }

    /** Downloads, then accepts only a package signed with the store's own key, of the expected name, built for the library we provide. */
    @Synchronized
    fun install(ctx: Context, repo: Repo, e: ExtIndex.Ext) {
        val to = apk(ctx, e.pkg)
        val info = File(home(ctx), "${e.pkg}.json")
        val oldApk = File(home(ctx), "${e.pkg}.apk.old")
        var oldInfo: String? = null
        val part = File.createTempFile("download", ".part", home(ctx))
        val packed = File.createTempFile("packed", ".part", home(ctx))
        try {
            part.writeBytes(ShelfStore.bytes(ctx, e.apk))
            @Suppress("DEPRECATION")
            // some Android versions answer only the old question for a file that is not installed, so both are asked
            val flags = PackageManager.GET_META_DATA or PackageManager.GET_SIGNATURES or (if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0)
            val found = ctx.packageManager.getPackageArchiveInfo(part.path, flags) ?: throw Exception(L.t("That file is not an app package.", "هذا الملف مو حزمة تطبيق."))
            if (found.packageName != e.pkg) throw Exception(L.t("The package name is not the one in the store.", "اسم الحزمة مو نفسه بالمستودع."))
            @Suppress("DEPRECATION")
            val signers = if (Build.VERSION.SDK_INT >= 28) found.signingInfo?.apkContentsSigners ?: found.signatures else found.signatures
            val prints = signers.orEmpty().map { s -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) } }
            if (prints.none { it.equals(repo.key.replace(":", ""), true) }) throw Exception(L.t("It is not signed by this store's key, so I didn't install it.", "مو موقّعة بمفتاح هالمستودع، فما نزّلتها."))
            val meta = found.applicationInfo?.metaData
            val lib = meta?.getFloat("tachiyomix.extensionLib")?.takeIf { it != 0f }?.toString() ?: found.versionName?.substringBeforeLast('.')
            if (lib != "1.6") throw Exception(L.t("It needs extension library $lib; Capri has 1.6.", "تحتاج مكتبة إضافات $lib، وكابري عندها 1.6."))
            val classes = meta?.getString("tachiyomi.extension.class") ?: throw Exception(L.t("No source in this package.", "ما في مصدر بهالحزمة."))
            val print = prints.sorted().joinToString(",")
            signer(ctx, e.pkg)?.let { before -> if (before != print) throw Exception(L.t("This update is signed by someone else than the one you installed. Remove it first if you trust the new one.", "هالتحديث موقّع من غير اللي نزّلته أول. احذفها أول إذا تثق بالجديد.")) }
            ExtPack.clean(part, packed)
            ExtClient.forget(ctx); ExtSeries.forgetAbout()
            // the working version is kept until the new one has proved itself
            oldInfo = info.takeIf { it.isFile }?.readText()
            oldApk.delete()
            if (to.isFile && !to.renameTo(oldApk)) throw Exception("rename failed")
            if (!packed.renameTo(to)) { oldApk.renameTo(to); throw Exception("rename failed") }
            info.writeText("{\"name\":" + Shelf.quote(e.name) + ",\"version\":" + Shelf.quote(found.versionName.orEmpty()) + ",\"code\":" + e.code + ",\"classes\":" + Shelf.quote(classes) + ",\"signer\":" + Shelf.quote(print) + "}")
        } finally { part.delete(); packed.delete() }
        // opening it in the sandbox is the proof that it works here; one that does not is not kept
        try {
            val answer = ExtClient.ask(ctx, e.pkg, "{\"op\":\"sources\"}")
            val sources = ModJson.readObject(answer.header)?.get("sources") as? List<*> ?: throw Exception("no sources")
            info.writeText(info.readText().trimEnd().removeSuffix("}") + ",\"sources\":[" + sources.mapNotNull { it as? Map<*, *> }.take(200).joinToString(",") {
                "{\"id\":" + Shelf.quote(it["id"] as? String ?: "") + ",\"name\":" + Shelf.quote(it["name"] as? String ?: "") + ",\"lang\":" + Shelf.quote(it["lang"] as? String ?: "") + "}"
            } + "]}")
            oldApk.delete()
        } catch (x: Throwable) {
            uninstall(ctx, e.pkg)
            val before = oldInfo
            if (before != null && oldApk.renameTo(to)) info.writeText(before)
            throw Exception(L.t("It was downloaded but would not open here: ", "تنزلت بس ما انفتحت هنا: ") + x.message)
        }
    }
}
