package app.capri.mobile

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import android.view.ContextThemeWrapper
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceDataStore
import androidx.preference.PreferenceManager
import androidx.preference.PreferenceScreen
import androidx.preference.TwoStatePreference
import eu.kanade.tachiyomi.source.ConfigurableSource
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
import uy.kohesive.injekt.api.get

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

    /** Puts back what the person chose, into the settings files the extension reads. */
    fun restore(header: String) {
        val saved = ModJson.readObject(header)?.get("saved") as? Map<*, *> ?: return
        val app = Injekt.get<Context>()
        for ((file, entries) in saved) {
            val edit = app.getSharedPreferences(file as? String ?: continue, Context.MODE_PRIVATE).edit()
            for ((key, typed) in entries as? Map<*, *> ?: continue) {
                val pair = typed as? List<*> ?: continue
                val v = pair.getOrNull(1)
                val k = key as? String ?: continue
                when (pair.getOrNull(0)) {
                    "s" -> (v as? String)?.let { edit.putString(k, it) }
                    "b" -> (v as? Boolean)?.let { edit.putBoolean(k, it) }
                    "i" -> (v as? Double)?.let { edit.putInt(k, it.toInt()) }
                    "l" -> (v as? String)?.toLongOrNull()?.let { edit.putLong(k, it) }
                    "f" -> (v as? Double)?.let { edit.putFloat(k, it.toFloat()) }
                    "S" -> (v as? List<*>)?.let { edit.putStringSet(k, it.filterIsInstance<String>().toMutableSet()) }
                }
            }
            edit.apply()
        }
    }

    /** A settings file written down with the kind of each value. */
    fun written(prefs: SharedPreferences): String = "{" + prefs.all.entries.mapNotNull { (k, v) ->
        val typed = when (v) {
            is String -> "[\"s\"," + q(v) + "]"
            is Boolean -> "[\"b\"," + v + "]"
            is Int -> "[\"i\"," + v + "]"
            is Long -> "[\"l\"," + q(v.toString()) + "]"
            is Float -> "[\"f\"," + v + "]"
            is Set<*> -> "[\"S\",[" + v.joinToString(",") { q(it.toString()) } + "]]"
            else -> null
        }
        typed?.let { q(k) + ":" + it }
    }.joinToString(",") + "}"

    /** The settings screen the extension describes, built but never shown: Capri draws its own from the list. */
    private fun screen(source: ConfigurableSource): PreferenceScreen {
        val context = ContextThemeWrapper(Injekt.get<Context>(), android.R.style.Theme_DeviceDefault)
        val values = source.getSourcePreferences()
        val manager = PreferenceManager(context)
        manager.preferenceDataStore = object : PreferenceDataStore() {
            override fun getString(key: String, d: String?) = values.getString(key, d)
            override fun getStringSet(key: String, d: MutableSet<String>?) = values.getStringSet(key, d)
            override fun getBoolean(key: String, d: Boolean) = values.getBoolean(key, d)
            override fun getInt(key: String, d: Int) = values.getInt(key, d)
            override fun getLong(key: String, d: Long) = values.getLong(key, d)
            override fun getFloat(key: String, d: Float) = values.getFloat(key, d)
            override fun putString(key: String, v: String?) { values.edit().putString(key, v).apply() }
            override fun putStringSet(key: String, v: MutableSet<String>?) { values.edit().putStringSet(key, v).apply() }
            override fun putBoolean(key: String, v: Boolean) { values.edit().putBoolean(key, v).apply() }
            override fun putInt(key: String, v: Int) { values.edit().putInt(key, v).apply() }
            override fun putLong(key: String, v: Long) { values.edit().putLong(key, v).apply() }
            override fun putFloat(key: String, v: Float) { values.edit().putFloat(key, v).apply() }
        }
        return manager.createPreferenceScreen(context).also { source.setupPreferenceScreen(it) }
    }

    private fun all(screen: PreferenceScreen) = (0 until screen.preferenceCount).map { screen.getPreference(it) }

    private fun setting(p: Preference): String? {
        fun list(items: Array<out CharSequence>?) = "[" + items.orEmpty().joinToString(",") { q(it.toString()) } + "]"
        val key = p.key ?: return null
        val rest = try {
            when (p) {
                is ListPreference -> "\"type\":\"list\",\"value\":" + q(p.value) + ",\"entries\":" + list(p.entries) + ",\"values\":" + list(p.entryValues)
                is MultiSelectListPreference -> "\"type\":\"many\",\"chosen\":[" + p.values.orEmpty().joinToString(",") { q(it) } + "],\"entries\":" + list(p.entries) + ",\"values\":" + list(p.entryValues)
                is EditTextPreference -> "\"type\":\"text\",\"value\":" + q(p.text)
                is TwoStatePreference -> "\"type\":\"switch\",\"on\":" + p.isChecked
                else -> return null
            }
        } catch (e: Throwable) { Swallow.note(e); return null }
        // a summary may hold a "%s" that stands for the current choice
        val summary = try { p.summary?.toString().orEmpty() } catch (e: Throwable) { "" }
        return "{\"key\":" + q(key) + ",\"title\":" + q(p.title?.toString()) + ",\"summary\":" + q(summary) + "," + rest + "}"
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
            // where the source lives and the headers its pictures are asked with; with a series, that series' own page
            "about" -> {
                val http = source as? HttpSource
                fun or(read: () -> String?) = try { read().orEmpty() } catch (e: Throwable) { "" }
                val heads = try { http?.headers?.let { h -> (0 until h.size).map { "[" + q(h.name(it)) + "," + q(h.value(it)) + "]" } }.orEmpty() } catch (e: Throwable) { emptyList() }
                val page = if (text("url").isEmpty()) "" else or { http?.getMangaUrl(manga(m)) }
                val latest = try { (source as? eu.kanade.tachiyomi.source.CatalogueSource)?.supportsLatest ?: source.supportsLatest } catch (e: Throwable) { true }
                ExtWire("{\"base\":" + q(or { http?.baseUrl }) + ",\"page\":" + q(page) + ",\"latest\":" + latest + ",\"headers\":[" + heads.joinToString(",") + "]}")
            }
            "settings" -> ExtWire("{\"items\":[" + ((source as? ConfigurableSource)?.let { s -> all(screen(s)).filter { it.isVisible }.mapNotNull { setting(it) } }.orEmpty()).joinToString(",") + "]}")
            "set" -> {
                val configurable = source as? ConfigurableSource ?: throw IllegalStateException("This source has no settings")
                val p = all(screen(configurable)).firstOrNull { it.key == text("key") } ?: throw IllegalStateException("That setting is gone")
                val store = configurable.getSourcePreferences()
                val value: Any = when (p) {
                    is MultiSelectListPreference -> (m["chosen"] as? List<*>).orEmpty().filterIsInstance<String>().toMutableSet()
                    is TwoStatePreference -> m["on"] == true
                    else -> text("value")
                }
                // the extension may check the value, and may refuse it. Many also show a short notice there, which needs a thread with a
                // message queue and has nowhere to appear in a closed room: that failing must not lose the choice
                val accepted = try { if (Looper.myLooper() == null) Looper.prepare(); p.callChangeListener(value) } catch (e: Throwable) { Swallow.note(e); true }
                if (accepted) {
                    val edit = store.edit()
                    @Suppress("UNCHECKED_CAST")
                    when (value) { is Boolean -> edit.putBoolean(p.key, value); is String -> edit.putString(p.key, value); else -> edit.putStringSet(p.key, value as MutableSet<String>) }
                    edit.apply()
                }
                val file = "source_" + source.id
                ExtWire("{\"file\":" + q(file) + ",\"saved\":{" + q(file) + ":" + written(store) + "}}")
            }
            "filters" -> ExtWire("{\"items\":" + Filters.write(source.getFilterList()) + "}")
            "browse" -> {
                val page = (m["page"] as? Double)?.toInt() ?: 1
                val query = text("query")
                val chosen = m["filters"] as? List<*>
                val found = if (chosen != null) source.getSearchManga(page, query, source.getFilterList().also { Filters.apply(it.list, chosen) })
                    else if (query.isEmpty()) (if (m["latest"] == true) source.getLatestUpdates(page) else source.getPopularManga(page)) else source.getSearchManga(page, query, source.getFilterList())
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
                    ",\"author\":" + q(details.author) + ",\"genre\":" + q(try { details.genres.joinToString(", ") } catch (e: Throwable) { "" }) + ",\"status\":" + details.status + ",\"chapters\":[" + chapters.take(5000).joinToString(",") { c ->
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
