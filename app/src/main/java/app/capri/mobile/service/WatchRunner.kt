package app.capri.mobile

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri

// Runs the website, topic and stock alerts (core/WebWatch.kt): while she is awake, one due watch per minute.

object WatchStore {
    @Synchronized
    fun load(ctx: Context): MutableList<WebWatch.Watch> = WebWatch.decode(Prefs(ctx).getS("webWatches", ""))

    @Synchronized
    private fun save(ctx: Context, list: List<WebWatch.Watch>) = Prefs(ctx).putS("webWatches", WebWatch.encode(list))

    @Synchronized
    fun add(ctx: Context, w: WebWatch.Watch): Boolean {
        val list = load(ctx)
        if (list.size >= WebWatch.MOST) return false
        list.add(w); save(ctx, list); return true
    }

    /** Writes a checked watch back, unless you removed or paused it while it was being read. */
    @Synchronized
    fun update(ctx: Context, w: WebWatch.Watch) {
        val list = load(ctx)
        val i = list.indexOfFirst { it.id == w.id }
        if (i < 0) return
        w.paused = list[i].paused
        list[i] = w; save(ctx, list)
    }

    @Synchronized
    fun remove(ctx: Context, id: String) = save(ctx, load(ctx).filter { it.id != id })

    @Synchronized
    fun pause(ctx: Context, id: String, paused: Boolean) {
        val list = load(ctx)
        list.firstOrNull { it.id == id }?.let { it.paused = paused; if (!paused) it.next = 0; save(ctx, list) }
    }
}

object WatchRunner {
    // one check at a time, timed or by hand, so two never write the same watch
    private val busy = java.util.concurrent.atomic.AtomicBoolean(false)
    fun claim() = busy.compareAndSet(false, true)
    fun release() = busy.set(false)

    /** One visit. Returns true when there is news. Blocks: never call on the main thread. */
    fun check(ctx: Context, w: WebWatch.Watch, brain: (String, String) -> String): Boolean {
        val now = System.currentTimeMillis()
        val found = try {
            when (w.kind) {
                "stock" -> {
                    val key = Secret.dec(w.key)
                    val data = ModJson.readObject(Tools.quoteText(w.url, key)) ?: throw WebWatch.Bad("Finnhub did not return a quote.")
                    WebWatch.quote(w, (data["c"] as? Number)?.toDouble() ?: 0.0, (data["t"] as? Number)?.toLong() ?: 0, now / 1000, now)
                }
                "page" -> {
                    val (body, html) = Tools.publicPage(w.url)
                    // without a condition the whole page is compared; the brain gets a shorter stretch
                    val text = WebWatch.clean(WebWatch.extract(body, html, w.focus), if (w.condition.isBlank()) WebWatch.TEXT_MOST else 4200)
                    if (text.isEmpty()) throw WebWatch.Bad("Focus text missing. Keeping the previous reading.")
                    if (w.condition.isBlank()) WebWatch.plainChange(w, text, now) else judge(w, listOf(w.url to text), brain, now)
                }
                else -> judge(w, search(w, brain), brain, now)
            }
        } catch (e: WebWatch.Bad) { w.result = e.message ?: ""; false }
        catch (e: Throwable) { Swallow.note(e); w.result = "Couldn't read it this time. Keeping the previous reading."; false }
        w.next = WebWatch.nextAfter(w, now)
        return found
    }

    private fun judge(w: WebWatch.Watch, sources: List<Pair<String, String>>, brain: (String, String) -> String, now: Long): Boolean {
        val current = sources.joinToString("\n") { it.second }
        if (w.baseline == current) { w.result = if (w.matched) "Still matches" else "No change"; return false }
        val parts = WebWatch.excerpts(sources)
        if (parts.isEmpty()) throw WebWatch.Bad("No readable sources this time.")
        return WebWatch.judged(w, current, parts, brain(WebWatch.JUDGE, WebWatch.question(w, parts)).trim(), now)
    }

    /** The search words come from your own words only: what a page says can never set the next query. */
    private fun search(w: WebWatch.Watch, brain: (String, String) -> String): List<Pair<String, String>> {
        if (w.query.isBlank()) {
            val q = WebWatch.clean(brain("Turn the user's watch into one short public web search query. Keep product names, locations and topics. " +
                "Omit notification instructions, schedules, private information and assumptions about the outcome. No URLs, explanations, or quotes.", w.condition), 121)
            if (q.length !in 2..120 || Regex("[:/\\\\@<>{}\\[\\]]").containsMatchIn(q)) throw WebWatch.Bad("Couldn't make a search from that. Write your own search words.")
            w.query = q
        }
        val out = ArrayList<Pair<String, String>>()
        try {
            val results = Tools.publicPage("https://html.duckduckgo.com/html/?q=" + Uri.encode(w.query)).first
            val links = Regex("class=\"result__a\"[^>]*href=\"([^\"]+)\"").findAll(results).map { m ->
                val h = m.groupValues[1].replace("&amp;", "&")
                Regex("[?&]uddg=([^&]+)").find(h)?.let { Uri.decode(it.groupValues[1]) } ?: h
            }.filter { it.startsWith("https://") && !it.contains("duckduckgo.com") }.distinct().take(3)
            for (link in links) {
                try {
                    val (body, html) = Tools.publicPage(link)
                    val text = WebWatch.extract(body, html, "")
                    if (text.length >= 30 && !Regex("(?i)verify you are human|enable javascript and cookies|access denied").containsMatchIn(text)) out.add(link to WebWatch.clean(text, 1900))
                } catch (e: Exception) { Swallow.note(e) }
                if (out.size == 2) break
            }
        } catch (e: Exception) { Swallow.note(e) }
        if (out.isEmpty()) {
            val feed = Tools.publicPage("https://news.google.com/rss/search?q=" + Uri.encode(w.query)).first
            for (item in Regex("(?s)<item>.*?</item>").findAll(feed).take(8)) {
                val title = Regex("(?s)<title>(.*?)</title>").find(item.value)?.groupValues?.get(1) ?: continue
                val link = Regex("<link>(https://[^<]+)</link>").find(item.value)?.groupValues?.get(1) ?: continue
                out.add(link to WebWatch.clean(WebWatch.extract(title, true, ""), 250))
            }
        }
        if (out.isEmpty()) throw WebWatch.Bad("No readable sources this time. Keeping the previous reading.")
        return out
    }

    /** The next due watch, checked off the main thread; tells you when there is news. */
    fun tick(svc: CapriService) {
        val w = WatchStore.load(svc).firstOrNull { !it.paused && it.next <= System.currentTimeMillis() } ?: return
        if (!claim()) return
        Thread {
            try {
                if (check(svc, w) { sys, user -> svc.brain.completeBlocking(sys, user, null) }) tell(svc, w)
                WatchStore.update(svc, w)
            } catch (e: Throwable) { Swallow.note(e) } finally { release() }
        }.start()
    }

    private fun tell(svc: CapriService, w: WebWatch.Watch) {
        val text = w.name + ": " + w.after
        val open = if (w.source.startsWith("https://")) Intent(Intent.ACTION_VIEW, Uri.parse(w.source)) else Intent(svc, MainActivity::class.java)
        val tap = PendingIntent.getActivity(svc, w.id.hashCode(), open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(svc, "capri_alerts").setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(L.t("Alert: ", "تنبيه: ") + w.name).setContentText(w.after).setStyle(Notification.BigTextStyle().bigText(w.after))
            .setContentIntent(tap).setAutoCancel(true).build()
        try { (svc.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(9000 + (w.id.hashCode() and 0xFFF), n) } catch (e: Exception) { Swallow.note(e) }
        svc.h.post { svc.say(L.t("Heads up. ", "انتبه. ") + text.take(200)) }
    }
}
