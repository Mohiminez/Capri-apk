package app.capri.mobile

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Installed companions on disk: filesDir/companions/<id>/{companion.json,personality.md}. */
object CompanionStore {
    private fun dir(ctx: android.content.Context) = File(ctx.filesDir, "companions").also { it.mkdirs() }

    fun installed(ctx: android.content.Context): List<Companions.Pack> =
        (dir(ctx).listFiles() ?: emptyArray()).sortedBy { it.name }.mapNotNull { d ->
            try { Companions.parse(File(d, "companion.json").readText(), File(d, "personality.md").readText()) } catch (e: Throwable) { null }
        }

    fun save(ctx: android.content.Context, p: Companions.Pack, json: String, personality: String) {
        val d = File(dir(ctx), p.id).also { it.mkdirs() }
        File(d, "companion.json").writeText(json); File(d, "personality.md").writeText(personality)
    }

    /** The pack as a shareable zip, or null if its files are gone. */
    fun zip(ctx: android.content.Context, id: String): ByteArray? = try {
        val d = File(dir(ctx), id); Companions.pack(File(d, "companion.json").readText(), File(d, "personality.md").readText())
    } catch (e: Throwable) { null }

    fun delete(ctx: android.content.Context, id: String) { if (Companions.slug(id) == id) File(dir(ctx), id).deleteRecursively() }

    /** Makes the worn companion's names wake her too. Call at start and whenever the choice changes. */
    fun applyWake(ctx: android.content.Context, prefs: Prefs) { Listen.extra = Companions.wakeRegex(worn(ctx, prefs)) }

    /** The one being worn, or null for Capri herself. */
    fun worn(ctx: android.content.Context, prefs: Prefs): Companions.Pack? {
        val id = prefs.getS("companion", "")
        if (id.isEmpty()) return null
        return installed(ctx).firstOrNull { it.id == id }
    }

    /** Installs a .capri-companion zip; returns the pack (not worn yet). */
    fun install(ctx: android.content.Context, input: InputStream): Companions.Pack {
        val bytes = try { Zips.readCapped(input, Companions.MAX_ZIP.toInt(), true) } catch (e: java.io.IOException) { throw Companions.Bad("That file is too big.") }
        val p = Companions.unpack(bytes.inputStream())
        // keep the original text so a re-export is identical
        var json = ""; var text = ""
        ZipInputStream(bytes.inputStream()).use { z ->
            while (true) { val e = z.nextEntry ?: break; val n = e.name.substringAfterLast('/')
                if (n == "companion.json") json = Zips.readCapped(z, 200_000).toString(Charsets.UTF_8) else if (n == "personality.md") text = Zips.readCapped(z, 200_000).toString(Charsets.UTF_8) }
        }
        save(ctx, p, json, text)
        return p
    }
}
