package app.capri.mobile

import android.app.Application
import android.content.Context
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.protobuf.ProtoBuf
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.addSingleton

// What runs inside the sandbox: sets up what extensions expect to find, and answers the questions Capri asks them.
object ExtHost {
    fun prepare(app: Application?, fetch: (ExtWire) -> ExtWire) {
        if (app != null) { Injekt.addSingleton<Application>(app); Injekt.addSingleton<Context>(app) }
        Injekt.addSingleton(NetworkHelper(app, fetch))
        Injekt.addSingleton(Json { ignoreUnknownKeys = true; explicitNulls = false })
        Injekt.addSingleton<ProtoBuf>(ProtoBuf)
    }

    /** [names] is the manifest's class list; a leading dot is short for the package. */
    fun load(loader: ClassLoader, pkg: String, names: String): List<Source> = names.split(';').map { it.trim() }.filter { it.isNotEmpty() }.flatMap {
        val name = if (it.startsWith(".")) pkg + it else it
        when (val made = Class.forName(name, false, loader).getDeclaredConstructor().newInstance()) {
            is Source -> listOf(made)
            is SourceFactory -> made.createSources()
            else -> throw IllegalStateException("not a source: $name")
        }
    }

    private fun q(s: String?) = Shelf.quote(s.orEmpty())
    private fun json(text: String?): JsonObject = try { Json.parseToJsonElement(text.orEmpty()) as? JsonObject ?: JsonObject(emptyMap()) } catch (e: Exception) { JsonObject(emptyMap()) }

    private fun manga(m: Map<String, Any?>) = SManga.create().apply {
        url = m["url"] as? String ?: ""; title = m["title"] as? String ?: ""; memo = json(m["memo"] as? String)
    }

    private fun mangaJson(x: SManga): String {
        fun or(read: () -> String?) = try { read() } catch (e: Exception) { null }
        return "{\"url\":" + q(or { x.url }) + ",\"title\":" + q(or { x.title }) + ",\"cover\":" + q(x.thumbnail_url) + ",\"about\":" + q(x.description) +
            ",\"author\":" + q(x.author) + ",\"status\":" + x.status + ",\"memo\":" + q(x.memo.toString()) + "}"
    }

    @Suppress("DEPRECATION")
    fun answer(sources: List<Source>, request: ExtWire): ExtWire = try {
        val m = ModJson.readObject(request.header) ?: throw IllegalArgumentException("bad request")
        val op = m["op"] as? String ?: ""
        if (op == "sources") ExtWire("{\"sources\":[" + sources.joinToString(",") { "{\"id\":" + q(it.id.toString()) + ",\"name\":" + q(it.name) + ",\"lang\":" + q(it.language) + "}" } + "]}")
        else {
            val source = sources.firstOrNull { it.id.toString() == m["source"] } ?: throw IllegalStateException("That source is not in this extension")
            runBlocking { run(source, op, m) }
        }
    } catch (e: Throwable) {
        ExtWire("{\"error\":" + q((e.javaClass.simpleName + ": " + (e.message ?: "")).take(300)) + "}")
    }

    @Suppress("DEPRECATION")
    private suspend fun run(source: Source, op: String, m: Map<String, Any?>): ExtWire {
        fun text(k: String) = m[k] as? String ?: ""
        return when (op) {
            "browse" -> {
                val page = (m["page"] as? Double)?.toInt() ?: 1
                val query = text("query")
                val found = if (query.isEmpty()) (if (m["latest"] == true) source.getLatestUpdates(page) else source.getPopularManga(page)) else source.getSearchManga(page, query, source.getFilterList())
                ExtWire("{\"next\":" + found.hasNextPage + ",\"items\":[" + found.mangas.joinToString(",") { mangaJson(it) } + "]}")
            }
            "series" -> {
                val asked = manga(m)
                val update = source.getMangaUpdate(asked, emptyList(), fetchDetails = true, fetchChapters = true)
                val details = update.manga()
                val chapters = update.chapters()
                // details may come back without what the listing already knew
                val title = try { details.title } catch (e: Exception) { asked.title }
                ExtWire("{\"title\":" + q(title.ifEmpty { asked.title }) + ",\"cover\":" + q(details.thumbnail_url) + ",\"about\":" + q(details.description) +
                    ",\"author\":" + q(details.author) + ",\"status\":" + details.status + ",\"chapters\":[" + chapters.take(5000).joinToString(",") { c ->
                        "{\"url\":" + q(c.url) + ",\"name\":" + q(c.name) + ",\"number\":" + ((c.number?.toDoubleOrNull() ?: c.chapter_number.toDouble()).takeIf { !it.isNaN() && !it.isInfinite() } ?: -1.0) +
                            ",\"date\":" + c.date_upload + ",\"memo\":" + q(c.memo.toString()) + "}"
                    } + "]}")
            }
            "pages" -> {
                val chapter = SChapter.create().apply { url = text("url"); name = text("name"); memo = json(text("memo")) }
                val pages = source.getPageList(chapter)
                ExtWire("{\"pages\":[" + pages.take(PageFiles.MAX_PAGES).mapIndexed { i, p -> "{\"index\":" + i + ",\"url\":" + q(p.url) + ",\"image\":" + q(p.imageUrl) + "}" }.joinToString(",") + "]}")
            }
            "image" -> {
                val http = source as? HttpSource ?: throw IllegalStateException("This source has no pictures to download")
                val page = Page((m["index"] as? Double)?.toInt() ?: 0, text("url"), text("image").ifEmpty { null }, null as android.net.Uri?)
                if (page.imageUrl == null) page.imageUrl = http.getImageUrl(page)
                http.getImage(page).use { ExtWire("{}", it.body.bytes()) }
            }
            "cover" -> {
                val http = source as? HttpSource ?: throw IllegalStateException("no cover")
                http.client.newCall(GET(text("url"), http.headers)).awaitSuccess().use { ExtWire("{}", it.body.bytes()) }
            }
            else -> throw IllegalArgumentException("unknown request")
        }
    }
}
