package app.capri.mobile

/** The result of asking one brain one tiny question: how long it took, or why it failed. */
class RaceResult(val name: String, val ms: Long, val error: String?)

/** Ranks a speed test of all your brains and writes the lines you read. Pure and tested; the asking itself lives in Brain.probe. */
object BrainRace {
    fun rank(rs: List<RaceResult>): List<RaceResult> = rs.sortedWith(compareBy<RaceResult>({ it.error != null }, { it.ms }))

    fun lines(rs: List<RaceResult>, ar: Boolean): List<String> = rank(rs).mapIndexed { i, r ->
        if (r.error != null) "\u2716 ${r.name}: " + r.error.take(60)
        else (if (i == 0) "\u2605 " else "\u2714 ") + "${r.name}: " + (if (r.ms < 1000) "${r.ms} ms" else String.format(java.util.Locale.US, "%.1f s", r.ms / 1000.0)) + (if (i == 0) (if (ar) "  \u2190 الأسرع" else "  \u2190 fastest") else "")
    }

    fun summary(rs: List<RaceResult>, ar: Boolean): String {
        val ok = rank(rs).filter { it.error == null }
        return when {
            rs.isEmpty() -> if (ar) "ما عندك عقل أونلاين جاهز." else "No online brain is set up."
            ok.isEmpty() -> if (ar) "كل العقول فشلت: تأكد من الإنترنت والمفاتيح." else "Every brain failed: check the network and your keys."
            else -> lines(rs, ar).joinToString("\n")
        }
    }
}
