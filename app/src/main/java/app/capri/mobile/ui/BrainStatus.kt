package app.capri.mobile

/** The one-line "which brain is she using" readout for the Home screen. Pure, so it is unit tested. */
object BrainStatus {
    enum class State { READY, NEEDS_KEY, MODEL_MISSING, OFF }
    class Line(val state: State, val title: String, val detail: String)

    fun of(noAi: Boolean, isLocal: Boolean, providerName: String, model: String, hasKey: Boolean, localInstalled: Boolean, ar: Boolean): Line {
        val short = providerName.substringBefore(" (").trim()
        return when {
            noAi -> Line(State.OFF, if (ar) "بدون ذكاء اصطناعي" else "No AI mode", if (ar) "تجاوب بالأوامر والأجوبة الفورية بس" else "Commands and instant answers only")
            isLocal && localInstalled -> Line(State.READY, if (ar) "على الجوال" else "On this phone", model.ifBlank { if (ar) "موديل محلي" else "local model" })
            isLocal -> Line(State.MODEL_MISSING, if (ar) "على الجوال" else "On this phone", if (ar) "ما نزّلت موديل بعد" else "no model downloaded yet")
            hasKey -> Line(State.READY, short, model.ifBlank { "" })
            else -> Line(State.NEEDS_KEY, short, if (ar) "ينقصه مفتاح" else "needs a key")
        }
    }
}
