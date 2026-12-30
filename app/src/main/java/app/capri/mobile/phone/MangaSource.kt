package app.capri.mobile

import java.net.URLEncoder

/**
 * Where manga comes from besides your files. MangaDex through its public API, and "sources" from a repository you add: a source is only DATA
 * (addresses and CSS selectors), never code, so adding one cannot give a stranger your phone. Pure, unit tested.
 */
object MangaSource {
    class Found(val title: String, val ref: String, val cover: String)

    // ---- MangaDex ----
    private const val API = "https://api.mangadex.org"
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

    fun searchUrl(q: String) = "$API/manga?limit=30&includes[]=cover_art&contentRating[]=safe&contentRating[]=suggestive&order[" +
        (if (q.isBlank()) "followedCount]=desc" else "relevance]=desc&title=" + enc(q.trim()))

    fun infoUrl(id: String) = "$API/manga/$id?includes[]=author"

    class Info(val about: String, val author: String, val status: String)

    fun parseInfo(json: String): Info {
        val d = map(ModJson.readObject(json)?.get("data"))
        val a = map(d["attributes"])
        val about = map(a["description"]).let { (it["ar"] ?: it["en"] ?: it.values.firstOrNull()) as? String }.orEmpty()
        val author = list(d["relationships"]).filter { it["type"] == "author" }.mapNotNull { map(it["attributes"])["name"] as? String }.joinToString(", ")
        return Info(about.substringBefore("\n---").trim().take(1500), author.take(120), a["status"] as? String ?: "")
    }

    fun feedUrl(id: String, lang: String, offset: Int) = "$API/manga/$id/feed?limit=500&offset=$offset&translatedLanguage[]=${enc(lang)}&order[chapter]=asc&includes[]=scanlation_group&includeExternalUrl=0"

    fun pagesUrl(chapterId: String) = "$API/at-home/server/$chapterId"

    private fun list(v: Any?) = (v as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
    private fun map(v: Any?) = v as? Map<*, *> ?: emptyMap<Any, Any>()

    fun parseSearch(json: String): List<Found> = list(ModJson.readObject(json)?.get("data")).mapNotNull { m ->
        val id = (m["id"] as? String)?.takeIf { uuid.matches(it) } ?: return@mapNotNull null
        val titles = map(map(m["attributes"])["title"])
        val title = (titles["en"] ?: titles["ja-ro"] ?: titles.values.firstOrNull()) as? String ?: return@mapNotNull null
        val file = list(m["relationships"]).firstOrNull { it["type"] == "cover_art" }?.let { map(it["attributes"])["fileName"] as? String }
        Found(title, id, if (file == null || '/' in file) "" else "https://uploads.mangadex.org/covers/$id/$file.512.jpg")
    }

    fun parseFeed(json: String): List<Shelf.Chapter> = list(ModJson.readObject(json)?.get("data")).mapNotNull { m ->
        val id = (m["id"] as? String)?.takeIf { uuid.matches(it) } ?: return@mapNotNull null
        val a = map(m["attributes"])
        if (a["externalUrl"] != null || (a["pages"] as? Double ?: 0.0) < 1) return@mapNotNull null
        val number = (a["chapter"] as? String)?.toDoubleOrNull() ?: -1.0
        val group = list(m["relationships"]).firstOrNull { it["type"] == "scanlation_group" }?.let { map(it["attributes"])["name"] as? String }
        val name = listOfNotNull((a["title"] as? String)?.takeIf { it.isNotBlank() }, group?.let { "[$it]" }).joinToString(" ")
        Shelf.Chapter(id, name, number, id)
    }

    /** How many results the whole feed has, to know whether to ask for more. */
    fun total(json: String) = (ModJson.readObject(json)?.get("total") as? Double)?.toInt() ?: 0

    fun parsePages(json: String): List<String> {
        val m = ModJson.readObject(json) ?: return emptyList()
        val base = (m["baseUrl"] as? String)?.takeIf { it.startsWith("https://") } ?: return emptyList()
        val c = map(m["chapter"]); val hash = c["hash"] as? String ?: return emptyList()
        return (c["data"] as? List<*>).orEmpty().filterIsInstance<String>().filter { '/' !in it }.map { "$base/data/$hash/$it" }
    }

    // ---- sources from a repository ----

    class Def(val id: String, val name: String, val lang: String, val base: String, val search: String,
              val item: String, val itemTitle: String, val itemCover: String,
              val chapter: String, val page: String, val seriesTitle: String, val seriesCover: String)

    /** {"name": "...", "sources": [{...}]}. Entries with anything missing or odd are left out. */
    fun parseRepo(json: String): List<Def> = list(ModJson.readObject(json)?.get("sources")).take(200).mapNotNull { m ->
        fun s(k: String) = (m[k] as? String)?.trim().orEmpty().take(300)
        val id = s("id"); val base = s("base").trimEnd('/')
        val okId = id.length in 1..40 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' } && id !in setOf("files", "mangadex", "web")
        if (!okId || !(base.startsWith("https://") || base.startsWith("http://")) || s("item").isEmpty() || s("chapter").isEmpty() || s("page").isEmpty()) return@mapNotNull null
        val search = s("search")
        if (!search.startsWith("/") && !search.startsWith("$base/")) return@mapNotNull null
        Def(id, s("name").ifEmpty { id }, s("lang"), base, search, s("item"), s("itemTitle"), s("itemCover"), s("chapter"), s("page"), s("seriesTitle"), s("seriesCover"))
    }

    fun searchAddress(d: Def, q: String) = (if (d.search.startsWith("/")) d.base + d.search else d.search).replace("{q}", enc(q.trim()))

    // the page scripts: selectors go in as quoted strings, so a source cannot smuggle script in
    private const val HELP = "function abs(u){try{return u?new URL(u.trim(),location.href).href:''}catch(e){return ''}}" +
        "function img(e){if(!e)return '';return abs(e.getAttribute('data-src')||e.getAttribute('data-lazy-src')||e.getAttribute('data-original')||e.getAttribute('content')||e.getAttribute('src'))}" +
        "function txt(e){return e?(e.getAttribute('content')||e.textContent||'').replace(/\\s+/g,' ').trim():''}" +
        "function pick(r,s){return s?r.querySelector(s):r}"

    private fun wrap(body: String) = "(function(){try{$HELP$body}catch(e){return '{}'}})()"

    fun searchJs(d: Def) = wrap("var out=[];document.querySelectorAll(${Shelf.quote(d.item)}).forEach(function(n){" +
        "var a=n.matches('a[href]')?n:n.querySelector('a[href]');if(!a||out.length>=60)return;" +
        "out.push({title:txt(pick(n,${Shelf.quote(d.itemTitle)}))||a.getAttribute('title')||txt(a),url:abs(a.getAttribute('href'))," +
        "cover:img(${if (d.itemCover.isEmpty()) "n.querySelector('img')" else "n.querySelector(" + Shelf.quote(d.itemCover) + ")"})})});return JSON.stringify({items:out})")

    /** Title, cover and chapter links of a series page. Without a source definition the links that look like chapters are taken. */
    fun seriesJs(d: Def?): String {
        val title = d?.seriesTitle?.takeIf { it.isNotEmpty() }
        val cover = d?.seriesCover?.takeIf { it.isNotEmpty() }
        val links = if (d != null) "var as=document.querySelectorAll(${Shelf.quote(d.chapter)});" else "var as=document.querySelectorAll('a[href]');"
        val test = if (d != null) "" else "if(!/(chapter|chap|episode|\\/ch[-_\\/]?\\d|\\/ep[-_\\/]?\\d|الفصل|فصل|第|화)/i.test(n.getAttribute('href')+' '+txt(n)))return;if(!/\\d/.test(n.getAttribute('href')+txt(n)))return;"
        return wrap("var t=txt(" + (title?.let { "document.querySelector(" + Shelf.quote(it) + ")" } ?: "document.querySelector('meta[property=\"og:title\"]')||document.querySelector('h1')") + ")||document.title;" +
            "var c=img(" + (cover?.let { "document.querySelector(" + Shelf.quote(it) + ")" } ?: "document.querySelector('meta[property=\"og:image\"]')") + ");" +
            "var out=[],seen={};$links as.forEach(function(n){var a=n.matches('a[href]')?n:n.querySelector('a[href]');if(!a||out.length>=3000)return;n=a;$test" +
            "var u=abs(a.getAttribute('href')).split('#')[0];if(u.indexOf('http')!==0||u===location.href.split('#')[0]||seen[u])return;seen[u]=1;" +
            "out.push({url:u,name:txt(a).slice(0,120)})});return JSON.stringify({title:t,cover:c,chapters:out,about:txt(document.querySelector('meta[property=\"og:description\"]'))})")
    }

    fun pagesJs(d: Def?): String = wrap(
        (if (d != null) "var all=document.querySelectorAll(${Shelf.quote(d.page)});" else "var all=document.images;") +
            "var out=[],seen={};for(var i=0;i<all.length&&out.length<250;i++){var m=all[i];" +
            (if (d != null) "" else "var lazy=m.getAttribute('data-src')||m.getAttribute('data-lazy-src')||m.getAttribute('data-original');" +
                "if(!(m.naturalWidth>=400&&m.naturalHeight>=300)&&!(lazy&&m.naturalWidth<50)&&!(!m.naturalWidth&&m.getAttribute('loading')==='lazy'))continue;") +
            "var u=img(m);if(u.indexOf('http')===0&&!seen[u]){seen[u]=1;out.push(u)}}return JSON.stringify({pages:out})")

    fun parseItems(json: String): List<Found> = list(ModJson.readObject(json)?.get("items")).mapNotNull { m ->
        val url = (m["url"] as? String).orEmpty(); val title = (m["title"] as? String).orEmpty().trim()
        if (!url.startsWith("http") || title.isEmpty()) null else Found(title.take(150), url, (m["cover"] as? String).orEmpty())
    }

    class Page(val title: String, val cover: String, val chapters: List<Shelf.Chapter>, val about: String = "")

    fun parseSeries(json: String, id: (String) -> String): Page {
        val m = ModJson.readObject(json) ?: return Page("", "", emptyList())
        val chapters = list(m["chapters"]).mapNotNull { c ->
            val url = (c["url"] as? String).orEmpty(); val name = (c["name"] as? String).orEmpty().trim()
            if (!url.startsWith("http")) null else Shelf.Chapter(id(url), name, Shelf.chapterNumber(name, url), url)
        }
        return Page((m["title"] as? String).orEmpty().trim().take(150), (m["cover"] as? String).orEmpty(), chapters, (m["about"] as? String).orEmpty().trim().take(1500))
    }

    fun parsePageList(json: String): List<String> = (ModJson.readObject(json)?.get("pages") as? List<*>).orEmpty().filterIsInstance<String>().filter { it.startsWith("http") }
}
