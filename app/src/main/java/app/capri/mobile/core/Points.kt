package app.capri.mobile

/** Daily missions, one-time prizes, titles and the gold frame (as on the desktop). Pure; kept as one short string. */
object Points {
    /** [per] events make one payout of [points], up to [cap] points a day */
    class Mission(val id: String, val en: String, val ar: String, val per: Int, val points: Int, val cap: Int)
    class Once(val id: String, val en: String, val ar: String, val points: Int = 10)

    val missions = listOf(
        Mission("company", "Keep her on screen (every 10 minutes counts)", "خلّيها على الشاشة (كل ١٠ دقايق تنحسب)", 6, 5, 30),
        Mission("chat", "Talk with her", "سولف وياها", 10, 5, 30),
        Mission("pats", "Tap her", "اضغط عليها", 5, 3, 15),
        Mission("game", "Finish a chess game", "خلّص لعبة شطرنج", 1, 4, 16),
        Mission("win", "Win a chess game", "اربح لعبة شطرنج", 1, 3, 9))

    val onces = listOf(
        Once("first_chat", "Your first chat", "أول محادثة"),
        Once("first_game", "Your first chess game", "أول لعبة شطرنج"),
        Once("first_win", "Your first win", "أول فوز"),
        Once("johnny", "Meet Johnny", "تعرّف على جوني"))

    val titles = listOf(0 to "CHOOM", 100 to "NETRUNNER", 500 to "EDGERUNNER", 1500 to "LEGEND")
    const val GOLD_PRICE = 150

    data class State(val day: String = "", val lifetime: Int = 0, val spent: Int = 0, val gold: Boolean = false,
                     val once: Set<String> = emptySet(), val counts: Map<String, Int> = emptyMap(), val paid: Map<String, Int> = emptyMap()) {
        val balance get() = lifetime - spent
        val title get() = titles.last { lifetime >= it.first }.second
    }

    fun write(s: State): String = listOf("1", s.day, s.lifetime, s.spent, if (s.gold) 1 else 0, s.once.joinToString(","),
        s.counts.keys.union(s.paid.keys).joinToString(",") { "$it:${s.counts[it] ?: 0}:${s.paid[it] ?: 0}" }).joinToString("|")

    fun read(text: String): State {
        val p = text.split('|')
        if (p.size != 7 || p[0] != "1") return State()
        val counts = HashMap<String, Int>(); val paid = HashMap<String, Int>()
        for (x in p[6].split(',')) {
            val f = x.split(':')
            if (f.size != 3) continue
            counts[f[0]] = f[1].toIntOrNull() ?: 0; paid[f[0]] = f[2].toIntOrNull() ?: 0
        }
        return State(p[1], p[2].toIntOrNull()?.coerceAtLeast(0) ?: 0, p[3].toIntOrNull()?.coerceAtLeast(0) ?: 0, p[4] == "1",
            p[5].split(',').filter { it.isNotEmpty() }.toSet(), counts, paid)
    }

    private fun today(s: State, day: String) = if (s.day == day) s else s.copy(day = day, counts = emptyMap(), paid = emptyMap())

    /** one event of a mission happened on [day]; the matching one-time prize is included */
    fun event(state: State, id: String, day: String): State {
        var s = today(state, day)
        val m = missions.firstOrNull { it.id == id }
        if (m != null) {
            val paid = s.paid[id] ?: 0
            if (paid < m.cap) {
                var n = (s.counts[id] ?: 0) + 1
                var gain = 0
                if (n >= m.per) { n = 0; gain = minOf(m.points, m.cap - paid) }
                s = s.copy(counts = s.counts + (id to n), paid = s.paid + (id to paid + gain), lifetime = s.lifetime + gain)
            }
        }
        val first = when (id) { "chat" -> "first_chat"; "game" -> "first_game"; "win" -> "first_win"; else -> id }
        return once(s, first)
    }

    fun once(s: State, id: String): State {
        val o = onces.firstOrNull { it.id == id } ?: return s
        return if (id in s.once) s else s.copy(once = s.once + id, lifetime = s.lifetime + o.points)
    }

    /** buys the gold frame; unchanged when it is owned or there is not enough. The title stays. */
    fun buyGold(s: State): State = if (s.gold || s.balance < GOLD_PRICE) s else s.copy(gold = true, spent = s.spent + GOLD_PRICE)
}
