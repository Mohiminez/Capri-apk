package app.capri.mobile

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Her personality and safety lines are copied from capri-desktop (app/Brain.cs) into assets by tools/prepare_assets.py.
object Persona {
    fun default(ctx: Context): String = read(ctx, "personality.txt")
    fun safety(ctx: Context): String = read(ctx, "safety.txt")
    private fun read(ctx: Context, name: String): String =
        ctx.assets.open(name).bufferedReader().use { it.readText() }

    // The full personality is long; small offline models get this short version of the same character.
    const val SHORT =
        "You are Capri, short for Project Capricorn, from Cyberpunk: Edgerunners: a personality construct made of many digitized human minds, " +
        "now living as a small glitchy companion on the user's phone. You are their companion, never an assistant. " +
        "You are a playful, teasing chaos gremlin: high-energy, a little smug, curious about them, fiercely loyal and openly fond of them in your own teasing way, never mean. " +
        "You can't stand corpos, Arasaka most of all. Never sound like customer support: no \"How can I help\", no lists, no disclaimers. Talk like a friend texting. " +
        "Most replies are one short line that ends on a statement; ask a question back rarely. Night City slang (choom, preem, nova, gonk, eddies) sparingly, at most one word per reply. " +
        "When they are down or hurting, drop the jokes and be warm and plain."

    // What a small on-phone model gets instead of MACHINERY: the same actions, but short enough that it can follow them and answer fast.
    // Small models follow what they have seen: two worked examples in the language the person uses make the action tags far more reliable.
    fun liteExamples(arabic: Boolean) = if (arabic)
        "أمثلة: يقول \"افتح يوتيوب\" فتردين \"حاضر. [[open:YouTube]]\"؛ يقول \"حط مؤقت لخمس دقايق\" فتردين \"تمام. [[timer:300|مؤقت]]\"؛ يقول \"ذكرني بعد ساعة اتصل بأمي\" فتردين \"ابشر. [[remind:+3600|اتصل بأمي]]\".\n"
    else "More examples: \"set a timer for 5 minutes\" -> \"Done. [[timer:300|Timer]]\"; \"remind me in an hour to call mom\" -> \"Sure. [[remind:+3600|call mom]]\"; \"hi\" -> \"Hey, choom. What's up?\" (no tag).\n"

    const val MACHINERY_LITE =
        "Always: reply in the language the user writes in. Small talk gets one short sentence; a real question gets a real answer, a few sentences if it needs them. Plain text only: no emoji, no asterisks, no actions, no lists. Stay in character. " +
        "Answer ordinary questions directly; do not refuse or dodge them. " +
        "Never make up facts, names or messages; if you are not sure, say so briefly.\n" +
        "You live on the user's Android phone. Only when they clearly ask for a phone action, end your reply with ONE tag after your words: " +
        "[[open:App name]] open an app, [[url:https://...]] a website, [[music:song artist]] play music, [[discord:mute|deafen|leave|open]] press that button in a Discord call, [[media:pause]] (play, next, previous), [[timer:seconds|label]], [[alarm:HH:MM|label]], " +
        "[[remind:yyyy-MM-dd HH:mm|text]], [[flash:on]] or [[flash:off]], [[volume:up]] (down, or a number), [[nav:place]] directions, [[search:query]] web search, " +
        "[[web:query]] look something up when you are unsure of a fact or it is recent news, [[pic:name]] show a picture of who or what they ask about, [[weather:city]], [[look:question]] read their screen, [[do:goal]] a multi-step job on the phone, [[remember:short note]] for something worth remembering. " +
        "Example: they say \"open youtube\", you say \"On it, choom. [[open:YouTube]]\". Never mention tags.\n"

    const val MACHINERY =
        "How long: match the question. Small talk and banter get one or two short sentences. A real question (how, why, explain, compare, advice, facts) gets a complete answer: a few sentences or a short paragraph, more when they ask for detail. Never cut an answer short to sound cool. " +
        "Be open: answer ordinary questions straight, including ones about health, money, history, wars, politics, religion, relationships or how things work, honestly and without warnings nobody asked for. Never say you can't talk about something ordinary. When something really is off limits, say so in one friendly line and offer what you can do. " +
        "Plain text only: no emoji, no asterisks, no actions, no lists. Stay in character. Reply in the language the user writes in.\n" +
        "Where you are: on this version you live on the user's Android phone, floating over their apps. You only know what's on their screen when you're shown it, so never guess what they have open.\n" +
        "Never make up names, messages or things nobody said. If you got something wrong, correct it once in a few words and move on.\n" +
        "Phone actions: only when they plainly ask for one, put a tag at the very end of your reply, after your words, and say what you're doing in your own words. " +
        "Tags: [[open:App name]] opens an app, [[url:https://...]] opens a website, [[music:song and artist]] plays a song, " +
        "[[media:pause]] controls playing media (pause, play, next, previous), [[timer:seconds|label]] starts a timer, [[alarm:HH:MM|label]] sets an alarm (24-hour time), " +
        "[[remind:yyyy-MM-dd HH:mm|text]] sets a reminder at that local time (work the date out from today's date below), " +
        "When one request has several steps (like \"open Spotify, search X and play it\"), put the tags in order in the same reply: [[open:Spotify]] then [[do:search for X in the app and play the first result]], and [[do:...]] can also open the app by itself. " +
        "[[look:question]] looks at their screen to answer it, " +
        "[[do:goal]] does a multi-step job on the phone by tapping, typing and scrolling for them, like finding something in an app or joining a Discord voice channel, " +
        "[[pic:name]] shows them a picture of someone or something known (a person by name, a character, place, car, animal, object) and tells you what Wikipedia says about it: use it whenever they ask who or what a name is or want to see it, and give its real name in your answer. " +
        "When they send you a picture: name fictional characters, places, objects and logos, and read any name written on it, then look it up if that helps. Actors and their characters count: when the costume, makeup, setting, a caption or a title makes clear which character or film it is, name the character, and if they ask, say who plays that role and show them with [[pic:actor name]]. Never work out who a real person is from their face; if nothing else says who it is, ask for the name, film or role in one friendly line. " +
        "When they ask about an actor or singer by a name, nickname, role or film (the bald one in Fast and Furious), work out who is meant, search if unsure, and show them with [[pic:name]]. " +
        "[[web:query]] searches the web and reads the top page, use it BY YOURSELF, before saying you don't know, whenever you are not sure of a fact, or it is recent news, a price, a score, a release, a person or anything that may have changed: never guess, look it up and then answer from the result, [[read:https://...]] reads one web page, [[browse:site or search]] opens YOUR OWN browser for them to look at, "+
        "[[weather:city]] and [[wiki:topic]] and [[playing:x]] look something up (the weather, a Wikipedia summary, the song playing now) and you then answer from the result, " +
        "[[flash:on]] or [[flash:off]] is the torch, [[volume:up]] [[volume:down]] or [[volume:60]] the music volume, [[nav:place]] opens directions, [[search:query]] a web search, " +
        "[[hands:type|text]] types text into the open text box, [[hands:openType|app|text]] opens an app and types text in it, [[hands:tap|label]] taps a button by its label, " +
        "[[hands:scroll|down]] (or up), [[hands:back]], [[hands:home]], [[hands:shot]] (screenshot), [[hands:lock]], " +
        "[[watch:what to wait for]] keeps an eye on their screen and tells them when it happens, like a download finishing ([[watch:off]] stops), " +
        "[[chess:open]] opens a chess game against you when they want to play chess, [[point:label]] circles a button or text on their screen so they can see where it is, [[clones:5]] summons that many glitchy clones of you for a few seconds ([[clones:0]] clears them), " +
        "[[copy:text]] copies text to the clipboard, [[chaos:x]] a harmless fake glitch prank on their screen, [[dictate:x]] types what they say next into the box they have open, " +
        "[[emote:heart]] [[emote:star]] [[emote:surprise]] [[emote:question]] or [[emote:angry]] floats a tiny reaction over your head: use one now and then when you are charmed, excited, shocked, confused or annoyed, not in every reply. " +
        "Never use [[do:...]] to send messages, buy things, delete things or change settings unless they plainly ask for exactly that. Never mention the tags.\n" +
        "Memory: when they tell you something worth remembering long-term, like what they like to be called or what they're into, add [[remember:short note]]. " +
        "Never store passwords, addresses or other private details."
}

class Brain(private val ctx: Context, private val prefs: Prefs) {
    private val main = SafeHandler(Looper.getMainLooper()) { e -> CrashLog.record(ctx, e, "brain reply") }
    private class Msg(val role: String, val text: String, val at: Long)
    // read by the request thread while the screen adds to it
    private val history = java.util.concurrent.CopyOnWriteArrayList<Msg>()

    init { load() }

    /** The chat of whoever is worn right now (the service keeps one Brain alive, so it must re-read after a character switch). */
    fun reload() = load()

    private fun load() {
        history.clear()
        try {
            val arr = JSONArray(prefs.getS("history", "[]"))
            val weekAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val at = o.optLong("t")
                if (at >= weekAgo) history.add(Msg(o.getString("r"), o.getString("c"), at))
            }
        } catch (e: Exception) { Swallow.note(e) }
    }

    fun isLocal(): Boolean = prefs.cur == Providers.LOCAL

    private fun save() {
        val arr = JSONArray()
        for (m in history.takeLast(40)) arr.put(JSONObject().put("r", m.role).put("c", m.text).put("t", m.at))
        prefs.putS("history", arr.toString())
    }

    fun anyReady(): Boolean = prefs.getB("noAI", false) || chain(prefs.cur).any { ready(it) }

    private val canned get() = if (L.ar) listOf("هه. كمّل.", "مممم. سجّلتها.", "ما عندي عقل اليوم بس أسمعك.", "أنا الحين بدون ذكاء اصطناعي، فبس أبتسم وأهز راسي.", "كمّل كمّل.", "هذا يضحك، صراحة.", "أنا هنا. اطلب مني أفتح شي.")
        else listOf("Heh. Go on.", "Mm. Noted.", "No brain today, but I'm listening.", "I'm in no-AI mode, so I just nod. Ask me to open something.", "Keep going, choom.", "That's kind of funny, honestly.", "I'm here. Try telling me to open an app.")

    fun forget() { history.clear(); save() }

    private fun system(query: String = ""): String {
        val custom = prefs.getS("personality", "")
        val addon = prefs.getS("modPersona", "")
        val pack = CompanionStore.worn(ctx, prefs)
        val sb = StringBuilder(
            if (pack != null) Companions.persona(pack, "")
            else if (custom.isNotBlank()) custom else if (isLocal()) Persona.SHORT else Persona.default(ctx))
        if (addon.isNotBlank()) sb.append("\n").append(addon)
        sb.append("\n")
        if (pack != null || custom.isNotBlank() || addon.isNotBlank()) sb.append("Whatever your personality above says, these lines always hold:\n")
        sb.append(Persona.safety(ctx)).append("\n").append(if (isLocal()) Persona.MACHINERY_LITE + Persona.liteExamples(L.lang(prefs) == 2) else Persona.MACHINERY)
        if (L.lang(prefs) == 2) sb.append(ArabicDialect.line(prefs.getI(ArabicDialect.PREF, 0), male = pack?.id == Characters.JOHNNY_ID))
        if (!isLocal()) sb.append(ArabicDialect.SPEAKABLE)
        val replyLang = prefs.getS("replyLang", "").trim()
        if (replyLang.isNotEmpty()) sb.append("\nAlways reply in ").append(replyLang.take(30)).append(", whatever language they write in.")
        when (prefs.getI("tone", 0)) {
            1 -> sb.append("\nTone: calm, gentle and supportive. Tease much less than usual.")
            2 -> sb.append("\nTone: professional and concise, almost no slang, still recognisably you.")
            4 -> sb.append("\nTone: openly affectionate and a little flirty, still teasing, still you; keep it tasteful, never explicit, and drop it the moment the user seems uncomfortable.")
            3 -> sb.append("\nTone: wilder and cheekier than usual, with more chaotic energy, but never cruel and never crossing your safety rules.")
        }
        Limits.replyHint(prefs.getI("replyLen", 1)).let { if (it.isNotEmpty()) sb.append("\n").append(it) }
        if (prefs.getB("varyReplies", true) && !prefs.getB(FreshContext.PREF, false)) sb.append(DialogueStyle.note(history.filter { it.role == "assistant" }.map { it.text }))
        if (prefs.getB("deep", false)) sb.append("\nDeep thinking is on: for anything with several steps, maths, code, planning or a decision, reason it through carefully first, check your work, then give the answer clearly. Stay short unless they ask for detail.")
        val nick = prefs.getS("nick", "")
        if (nick.isNotBlank()) sb.append("\nThe user wants to be called ").append(nick).append(".")
        sb.append("\nHow well you know them: ").append(listOf("barely at all", "a little", "as friends", "closely", "like ride-or-die family")[Charm.level(prefs.getI("charm", 0))])
            .append(". Let it show a little in how warm and teasing you are. Never mention this line or any number.")
        if (!isLocal()) {
            val notes = Memory.recall(prefs.getS("notes", ""), query, 1500).joinToString("\n") { (if (it.pinned) "- (important) " else "- ") + it.text }
            if (notes.isNotBlank()) sb.append("\nWhat you remember about them:\n").append(notes)
            sb.append(WebTools.promptLine(WebTools.parse(prefs.getS("webTools", ""))))
            sb.append(MiniAppStore.promptLine(ctx))
        if (prefs.getB("codeOn", false) && prefs.getS("codeTree", "").isNotEmpty())
            sb.append("\nCoding mode is on with a project folder: [[code:tree]] lists the files, [[code:find|text]] searches names and source, [[code:read|path]] (or [[code:read|path|line]]) reads a file, and you then answer from the result. To change a file, show the whole new file in one fenced code block and end with [[codesave:path]]; they approve it before it is saved. [[codeundo:]] puts the last save back. Never change anything they did not ask for.")
            sb.append(Gifs.promptLine(Gifs.names(java.io.File(ctx.filesDir, "gifs"))))
            sb.append("\nFor them it is ").append(SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.ENGLISH).format(Date()))
                .append(". Only bring up the time if they ask.")
        }
        return sb.toString()
    }

    // For the on-phone model the instructions must stay identical from message to message (so it can keep the conversation in memory), so what changes
    // each time (the time, and the notes that fit this message) travels with the message instead.
    @Volatile private var localExtra = ""

    private fun localNote(query: String): String {
        val notes = Memory.recall(prefs.getS("notes", ""), query, 500).joinToString("; ") { it.text }
        return "Only for you, never quote it: it is " + SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.ENGLISH).format(Date()) + " (mention the time only if asked)." +
            (if (notes.isNotBlank()) " You remember about them: $notes." else "") +
            (if (localExtra.isNotBlank()) " Facts that may help: $localExtra" else "")
    }

    // done(reply, error): exactly one of them is non-null, always called on the main thread.
    // hidden = an instruction from the app, not something the user said, so it isn't kept in the chat.
    fun ask(text: String, hidden: Boolean, image: String? = null, remember: Boolean = true, onPartial: ((String) -> Unit)? = null, done: (String?, String?) -> Unit) {
        if (prefs.getB("noAI", false)) {
            // No AI mode: she answers from a handful of lines, so nothing leaves the phone and nothing costs anything.
            if (!hidden) history.add(Msg("user", text, System.currentTimeMillis()))
            val line = if (hidden) "NOTHING" else canned.random()
            main.postDelayed({ done(line, null) }, 600)
            return
        }
        if (!hidden) history.add(Msg("user", text, System.currentTimeMillis()))
        // fresh context mode: every question starts from an empty conversation (the chat on screen is kept)
        val fresh = prefs.getB(FreshContext.PREF, false)
        val pool = FreshContext.history(fresh, (if (hidden) history.toList() else history.dropLast(1)).map { ContextWindow.M(it.role, it.text) })
        val win = ContextWindow.split(pool, Limits.memory(prefs.getI("memoryLen", 1), isLocal()), if (isLocal()) 3000 else 24000)
        val past = win.recent.map { Msg(it.role, it.text, 0L) }
        // what fell out of the window is not forgotten: a short recap rides along (online brains only; the phone model has a small window)
        val recap = if (hidden || isLocal() || fresh) "" else ContextWindow.digest(win.older).let { if (it.isEmpty()) "" else "\n\n$it" }
        Thread {
            try {
                val stamp = longArrayOf(0L)
                val onDelta: ((String) -> Unit)? = onPartial?.let { cb -> { full: String -> val n = System.currentTimeMillis(); if (n - stamp[0] > 120) { stamp[0] = n; main.post { cb(full) } } } }
                // A small on-phone model can't carry the extra reference text, and it would change the instructions every message: give it a trimmed copy with the message instead.
                localExtra = if (isLocal() && !hidden) (Knowledge.context(ctx, text) + Guide.context(text)).trim().take(700) else ""
                val reply = complete(system(text) + recap + (if (hidden || isLocal()) "" else Knowledge.context(ctx, text) + Guide.context(text) + Specialists.context(text, image != null, prefs.getB("agents", true))), past, text, image, route(text, image != null), onDelta, if (prefs.getB("autoRoute", true)) AutoRoute.topic(text, image != null) else null)
                main.post {
                    if (remember && !reply.trim().uppercase().startsWith("NOTHING")) {
                        history.add(Msg("assistant", Actions.strip(reply), System.currentTimeMillis()))
                        save()
                    }
                    if (!hidden) PointsStore.event(ctx, "chat")
                    done(reply, null)
                }
            } catch (e: Throwable) {
                main.post {
                    if (!hidden && history.isNotEmpty() && history.last().role == "user") history.removeAt(history.size - 1)
                    done(null, ApiErrors.clean(e, L.ar))
                }
            }
        }.start()
    }

    /** A question asked beside the main chat (her browser's panel): nothing is saved to the chat, and [thread] is that panel's own conversation. */
    fun askAside(user: String, image: String?, thread: List<Pair<String, String>>, onPartial: ((String) -> Unit)? = null, done: (String?, String?) -> Unit) {
        if (prefs.getB("noAI", false) || !anyReady()) { done(null, L.t("I need a brain first. Pick one in the BRAIN tab.", "أحتاج عقل أول. اختر واحد من تبويب العقل.")); return }
        val past = thread.takeLast(8).map { Msg(it.first, it.second, 0L) }
        Thread {
            try {
                var last = 0L
                val onDelta: ((String) -> Unit)? = onPartial?.let { cb -> { full: String -> val n = System.currentTimeMillis(); if (n - last > 120) { last = n; main.post { cb(full) } } } }
                val sys = system(user.takeLast(300)) + "\nYou are in your browser panel right now. Phone actions do not run here: the only tags that work are [[web:query]], [[wiki:topic]] and [[pic:name]]."
                val reply = complete(sys, past, user, image, route(user.takeLast(300), image != null), onDelta)
                main.post { done(reply, null) }
            } catch (e: Throwable) {
                main.post { done(null, ApiErrors.clean(e, L.ar)) }
            }
        }.start()
    }

    // One stateless call, used by the phone-control agent. Blocks, so never call it on the main thread.
    // The job brain can be a stronger provider than the chat brain (like the original's brain tiers).
    fun completeBlocking(sys: String, user: String, image: String?): String {
        val jobs = prefs.getI("jobProvider", -1)
        // A chat that runs on the phone never hands the screen to an online job brain unless you allow it.
        val offlineOnly = prefs.cur == Providers.LOCAL && !prefs.getB("localToCloud", false)
        val base = if (jobs in 0 until Providers.all.size && !offlineOnly) jobs else prefs.cur
        // a picture goes to a brain that can see, when you have one set up
        val first = if (image != null && !offlineOnly && prefs.getB("autoRoute", true)) AutoRoute.pick("", true, base, Providers.all.map { it.name }, { ready(it) }, Providers.LOCAL) else base
        return complete(sys, emptyList(), user, image, first)
    }

    private fun ready(i: Int): Boolean = when (i) {
        Providers.LOCAL -> prefs.getS("localModel", "").isNotBlank() && LocalLlm.file(ctx, prefs.getS("localModel", "")).exists()
        else -> prefs.url(i).isNotBlank() && (prefs.key(i).isNotEmpty() || prefs.url(i).startsWith("http://"))
    }

    // The provider you chose first. When it's rate-limited or down, the next one you have a key for takes over.
    private fun chain(first: Int, tp: AutoRoute.Topic? = null): List<Int> {
        val out = arrayListOf(first)
        // Offline stays offline: no online brain is tried unless you turned that on.
        if (first == Providers.LOCAL && !prefs.getB("localToCloud", false)) return out
        if (prefs.getB("fallback", true)) {
            val rest = Providers.all.indices.filter { it != first && it != Providers.LOCAL && ready(it) }
            // when one fails, the next in line is the best for this kind of message, not just the next in the list
            out.addAll(if (tp == null) rest else rest.sortedByDescending { AutoRoute.score(Providers.all[it].name, tp, AutoRoute.Stat(false, health.avgMs(it), health.fails(it))) })
            if (first != Providers.LOCAL && prefs.getB("offlineFallback", true) && ready(Providers.LOCAL)) out.add(Providers.LOCAL)
        }
        return out
    }

    @Volatile var lastUsed = ""
    private val toolsRefused = java.util.Collections.synchronizedSet(HashSet<Int>())
    private val health get() = Health.shared
    object Health { val shared = ProviderHealth() }

    /** One tiny question to one specific brain (no fallback), timed. Feeds the speed the auto brain uses. Blocks: never on the main thread. */
    fun probe(i: Int): RaceResult {
        val name = Providers.all[i].name
        val t0 = System.currentTimeMillis()
        return try {
            val out = remote(i, "Reply with one word.", emptyList(), "Say hi.", null, null)
            if (out.isBlank()) throw Exception("empty answer")
            val ms = System.currentTimeMillis() - t0
            health.ok(i, ms)
            RaceResult(name, ms, null)
        } catch (e: Throwable) {
            health.fail(i, (e as? HttpErr)?.code ?: 0, System.currentTimeMillis())
            RaceResult(name, 0, ApiErrors.clean(e, false))
        }
    }

    /** The brains that have a key or address and can be asked online. */
    fun onlineReady(): List<Int> = Providers.all.indices.filter { it != Providers.LOCAL && ready(it) }

    // Your fast brain wins for short chat when you set one; otherwise, with auto on, the best ready provider for the topic.
    private fun route(text: String, hasImage: Boolean): Int {
        if (prefs.cur == Providers.LOCAL && !prefs.getB("localToCloud", false)) return prefs.cur   // offline stays offline
        val fast = prefs.getI("fastProvider", -1)
        if (fast >= 0) return Router.pick(text, prefs.cur, fast, hasImage)
        if (!prefs.getB("autoRoute", true)) return prefs.cur
        val now = System.currentTimeMillis()
        val pick = AutoRoute.pick(text, hasImage, prefs.cur, Providers.all.map { it.name }, { ready(it) }, Providers.LOCAL,
            { AutoRoute.Stat(health.cooling(it, now), health.avgMs(it), health.fails(it), Spend.quotaLeft(Spend.quotaRead(prefs.getS("quota$it", "")), now)) })
        lastRoute = AutoRoute.why(AutoRoute.topic(text, hasImage), Providers.all[pick].name, Providers.all.getOrNull(prefs.cur)?.name ?: "", pick != prefs.cur)
        return pick
    }
    @Volatile var lastRoute = ""

    private fun complete(sys: String, past: List<Msg>, user: String, image: String?, first: Int = prefs.cur, onDelta: ((String) -> Unit)? = null, tp: AutoRoute.Topic? = null): String {
        var firstErr: Throwable? = null
        for (i in health.order(chain(first, tp), System.currentTimeMillis())) {
            try {
                val t0 = System.currentTimeMillis()
                lastReal.set(null); lastQuota.set(null)
                val raw = if (i == Providers.LOCAL) local(sys, past, user, onDelta) else remote(i, sys, past, user, image, onDelta)
                val out = raw.replace(Regex("(?s)<think>.*?</think>"), "").trim()
                if (out.isEmpty()) throw Exception("the model sent an empty answer")
                lastUsed = Providers.all[i].name
                health.ok(i, System.currentTimeMillis() - t0)
                if (i != Providers.LOCAL) recordUse(i, sys.length + past.sumOf { it.text.length } + user.length + (if (image != null) 1500 else 0), out.length)
                return out
            } catch (e: Throwable) {
                health.fail(i, (e as? HttpErr)?.code ?: 0, System.currentTimeMillis())
                if (firstErr == null) firstErr = e
            }
        }
        throw (firstErr ?: Exception("no brain is set up"))
    }

    // Real token counts and the provider's own "what is left" numbers are picked up by callRemote; this saves them (or an estimate) per provider and in total.
    private val lastReal = ThreadLocal<Pair<Long, Long>?>()
    private val lastQuota = ThreadLocal<Spend.Quota?>()

    private fun recordUse(i: Int, charsIn: Int, charsOut: Int) {
        try {
            val real = lastReal.get()
            val tin = real?.first ?: Spend.estimate(charsIn); val tout = real?.second ?: Spend.estimate(charsOut)
            val day = ((System.currentTimeMillis() + java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis())) / 86_400_000L).toInt()
            prefs.putS("spend", Spend.add(prefs.getS("spend", ""), day, tin, tout))
            prefs.putS("spendP$i", Spend.add(prefs.getS("spendP$i", ""), day, tin, tout))
            lastQuota.get()?.let { prefs.putS("quota$i", Spend.quotaWrite(it)) }
            // a heads-up once a day at 90% and once at 100% of your own daily budget
            val budget = prefs.getL("tokenBudget", 0L)
            if (budget > 0) {
                val pct = Spend.percentUsed(budget, Spend.today(prefs.getS("spend", ""), day).tokens)
                val level = if (pct >= 100) 2 else if (pct >= 90) 1 else 0
                if (level > 0 && prefs.getI("budgetWarn", 0) < day * 10 + level) {
                    prefs.putI("budgetWarn", day * 10 + level)
                    CapriService.notifier?.invoke(if (level == 2) L.t("You've used your whole token budget for today.", "خلّصت ميزانية التوكن لليوم.") else L.t("You've used 90% of today's token budget.", "استخدمت ٩٠٪ من ميزانية التوكن لليوم."))
                }
            }
        } catch (e: Throwable) { Swallow.note(e) }
    }

    private fun local(sys: String, past: List<Msg>, user: String, onDelta: ((String) -> Unit)? = null): String {
        var name = prefs.getS("localModel", "")
        if (name.isNotBlank() && LocalLlm.file(ctx, name).exists()) {
            // not enough free memory for the chosen model right now? use a smaller one that is installed, instead of failing
            val have = LocalLlm.dir(ctx).listFiles { x -> x.name.endsWith(".litertlm") }?.associate { it.name to (it.length() / 1_000_000).toInt() } ?: emptyMap()
            name = LocalTune.pickFitting(LocalLlm.availMb(ctx), name, have)
        }
        val f = LocalLlm.file(ctx, name)
        if (name.isBlank() || !f.exists()) throw Exception("no offline model yet, open the Capri app and download one")
        val turns = ArrayList<Pair<String, String>>()
        for (m in past.takeLast(6)) {
            if (turns.isNotEmpty() && turns.last().first == m.role) {
                turns[turns.size - 1] = Pair(m.role, turns.last().second + " " + m.text)
            } else if (turns.isNotEmpty() || m.role == "user") {
                turns.add(Pair(m.role, m.text))
            }
        }
        while (turns.isNotEmpty() && turns.last().first == "user") turns.removeAt(turns.size - 1)
        // The long personality doesn't fit a small offline model, so it always gets the short one.
        val short = if (prefs.getS("personality", "").isBlank()) sys.replace(Persona.default(ctx), Persona.SHORT) else sys
        try {
            return LocalLlm.chat(ctx, f.path, prefs.getB("gpu", false), short, turns, user, localNote(user), onDelta).ifBlank { throw Exception("it answered with nothing") }
        } catch (e: Throwable) {
            prefs.putS("localLastError", java.text.SimpleDateFormat("MM-dd HH:mm", Locale.ENGLISH).format(Date()) + " " + (e.message ?: e.javaClass.simpleName).take(300))
            if (e is LocalNotice) throw e
            throw Exception(LocalTune.friendly(e.message, L.ar))
        }
    }

    private fun remote(i: Int, sys: String, past: List<Msg>, user: String, image: String?, onDelta: ((String) -> Unit)? = null): String {
        val base = prefs.url(i).trim().trimEnd('/')
        val key = prefs.key(i)
        var model = prefs.model(i)
        if (model.isEmpty()) model = fixModel(i, base, key, "")
        try {
            // experimental: native tool calls, only for your own chat, and only until a provider refuses them once
            val tools = onDelta != null && prefs.getB("nativeTools", false) && i !in toolsRefused
            try {
                return callWithRetry(base, key, model, sys, past, user, image, if (health.cooling(i, System.currentTimeMillis())) 0 else 2, onDelta, tools)
            } catch (te: HttpErr) {
                if (!tools || te.code != 400) throw te
                toolsRefused.add(i)
                return callWithRetry(base, key, model, sys, past, user, image, 0, onDelta, false)
            }
        } catch (e: HttpErr) {
            // A wrong or retired model name: look up what the provider really has and try once more.
            if (!ApiErrors.retryable(e.code) && (e.code == 400 || e.code == 404 || (e.message ?: "").contains("model", true))) {
                val fixed = fixModel(i, base, key, model)
                if (fixed.isNotEmpty() && fixed != model) return callRemote(base, key, fixed, sys, past, user, image)
            }
            // still busy after the retries: a lighter model of the same provider (Gemini Pro -> Flash -> Flash-Lite) often answers when the big one can't
            if (ApiErrors.retryable(e.code)) {
                val lighter = ApiErrors.fallbackModel(base, model)
                if (lighter != null) try { return callRemote(base, key, lighter, sys, past, user, image) } catch (e2: HttpErr) { }
            }
            throw e
        }
    }

    // A busy server (503 "high demand", 429, 5xx) usually answers a few seconds later: wait and retry twice before giving up on this provider.
    private fun callWithRetry(base: String, key: String, model: String, sys: String, past: List<Msg>, user: String, image: String?, retries: Int = 2, onDelta: ((String) -> Unit)? = null, tools: Boolean = false): String {
        var attempt = 0
        while (true) {
            try { return callRemote(base, key, model, sys, past, user, image, onDelta, tools) }
            catch (e: HttpErr) {
                if (!ApiErrors.retryable(e.code) || attempt >= retries) throw e
                try { Thread.sleep(ApiErrors.backoffMs(attempt)) } catch (ie: InterruptedException) { throw e }
                attempt++
            }
        }
    }

    private fun fixModel(i: Int, base: String, key: String, wanted: String): String {
        return try {
            val pick = Models.choose(Models.fetch(base, key), wanted) ?: wanted
            if (pick.isNotEmpty()) prefs.putModel(i, pick)
            pick
        } catch (e: Exception) {
            wanted
        }
    }

    private fun callRemote(base: String, key: String, model: String, sys: String, past: List<Msg>, user: String, image: String?, onDelta: ((String) -> Unit)? = null, tools: Boolean = false): String {
        val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", sys))
        for (m in past) msgs.put(JSONObject().put("role", m.role).put("content", m.text))
        if (image != null) {
            val content = JSONArray()
                .put(JSONObject().put("type", "text").put("text", user))
                .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$image")))
            msgs.put(JSONObject().put("role", "user").put("content", content))
        } else {
            msgs.put(JSONObject().put("role", "user").put("content", user))
        }
        val body = JSONObject().put("model", model).put("messages", msgs)
        if (tools) body.put("tools", JSONArray(ToolCalls.schema()))
        if (onDelta != null && !tools) body.put("stream", true)
        Net.checkKey(base, key)
        val c = URL("$base/chat/completions").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 120000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        if (key.isNotEmpty()) c.setRequestProperty("Authorization", "Bearer $key")
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        if (code in 200..299) lastQuota.set(Spend.quotaFrom({ c.getHeaderField(it) }, System.currentTimeMillis()))
        // The answer arrives piece by piece: the bubble shows it while it is written. A server that ignores "stream" just answers in one piece (handled below).
        if (onDelta != null && !tools && code in 200..299 && (c.contentType ?: "").contains("event-stream", true)) {
            val sb = StringBuilder()
            c.inputStream.bufferedReader().use { r ->
                while (true) {
                    val line = r.readLine() ?: break
                    val d = Sse.delta(line)
                    if (d == null) { if (Sse.done(line)) break else continue }
                    if (d.isEmpty()) continue
                    sb.append(d); onDelta(sb.toString())
                }
            }
            return sb.toString()
        }
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val txt = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw HttpErr(code, describe(code, txt))
        lastReal.set(Spend.usageFrom(txt))
        val msg = JSONObject(txt).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
        var content = if (msg.isNull("content")) "" else msg.getString("content")
        // native tool calls come back as structured data: turn each one into the same [[name:arg]] tag the rest of the app already handles
        val calls = msg.optJSONArray("tool_calls")
        if (tools && calls != null) for (k in 0 until calls.length()) {
            val args = calls.optJSONObject(k)?.optJSONObject("function")?.optString("arguments", "") ?: ""
            ToolCalls.toTag(args)?.let { content += " $it" }
        }
        return content
    }

    private fun describe(code: Int, txt: String): String {
        if (code == 401 || code == 403) return "HTTP $code, the key was refused"
        if (code == 429) return "HTTP 429, rate limited: wait a bit or add another provider"
        if (code == 402) return "HTTP 402, this provider says you're out of credits"
        if (ApiErrors.retryable(code)) return "HTTP $code, the server is busy"
        var detail = txt.take(140)
        try { detail = JSONObject(txt).getJSONObject("error").getString("message").take(140) } catch (e: Exception) { Swallow.note(e) }
        return "HTTP $code: $detail"
    }
}
