package app.capri.mobile

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

// A source's search filters (genres, order, status...) as plain data: written inside the sandbox, chosen on Capri's side, and put back
// on a fresh list from the source.
object Filters {
    class Node(val type: String, val name: String, val values: List<String>, var state: Any?, val children: List<Node> = emptyList())

    private fun q(s: String) = Shelf.quote(s)
    private fun list(items: List<String>) = "[" + items.joinToString(",") { q(it) } + "]"

    fun write(filters: FilterList): String = "[" + filters.list.take(300).joinToString(",") { write(it) } + "]"

    private fun write(f: Any?): String {
        if (f !is Filter<*>) return "{\"type\":\"other\",\"name\":\"\"}"
        val name = "\"name\":" + q(f.name)
        return "{" + when (f) {
            is Filter.Header -> "\"type\":\"header\",$name"
            is Filter.Separator -> "\"type\":\"separator\",$name"
            is Filter.Select<*> -> "\"type\":\"select\",$name,\"values\":" + list(f.values.take(500).map { it.toString() }) + ",\"state\":" + f.state
            is Filter.Text -> "\"type\":\"text\",$name,\"state\":" + q(f.state)
            is Filter.CheckBox -> "\"type\":\"check\",$name,\"state\":" + f.state
            is Filter.TriState -> "\"type\":\"tri\",$name,\"state\":" + f.state
            is Filter.Group<*> -> "\"type\":\"group\",$name,\"children\":[" + f.state.take(500).joinToString(",") { write(it) } + "]"
            is Filter.Sort -> "\"type\":\"sort\",$name,\"values\":" + list(f.values.toList()) + ",\"state\":" + (f.state?.let { "[" + it.index + "," + it.ascending + "]" } ?: "null")
        } + "}"
    }

    fun read(items: List<*>): List<Node> = items.take(500).mapNotNull { it as? Map<*, *> }.map { m ->
        val type = m["type"] as? String ?: "other"
        val state: Any? = when (val s = m["state"]) {
            is Double -> s.toInt()
            is List<*> -> (s.getOrNull(0) as? Double)?.let { it.toInt() to (s.getOrNull(1) == true) }
            else -> s
        }
        Node(type, (m["name"] as? String).orEmpty().take(200), (m["values"] as? List<*>).orEmpty().filterIsInstance<String>().map { it.take(200) }, state,
            read((m["children"] as? List<*>).orEmpty()))
    }

    /** Only the choices, in the list's own order. */
    fun states(nodes: List<Node>): String = "[" + nodes.joinToString(",") { n -> if (n.type == "group") states(n.children) else chosen(n.state) } + "]"

    private fun chosen(s: Any?): String = when (s) {
        is Int, is Boolean -> s.toString()
        is String -> q(s)
        is Pair<*, *> -> "[" + s.first + "," + s.second + "]"
        else -> "null"
    }

    /** Puts chosen states on the source's own objects; anything that no longer fits is left as the source had it. */
    @Suppress("UNCHECKED_CAST")
    fun apply(filters: List<Any?>, states: List<*>) {
        for ((i, f) in filters.withIndex()) {
            if (i >= states.size) return
            val v = states[i]
            try {
                when (f) {
                    is Filter.Select<*> -> (v as? Double)?.toInt()?.takeIf { it in f.values.indices }?.let { f.state = it }
                    is Filter.Text -> (v as? String)?.let { f.state = it }
                    is Filter.CheckBox -> (v as? Boolean)?.let { f.state = it }
                    is Filter.TriState -> (v as? Double)?.toInt()?.takeIf { it in 0..2 }?.let { f.state = it }
                    is Filter.Group<*> -> (v as? List<*>)?.let { apply(f.state, it) }
                    is Filter.Sort -> (v as? List<*>)?.let { s ->
                        val at = (s.getOrNull(0) as? Double)?.toInt() ?: return@let
                        if (at in f.values.indices) f.state = Filter.Sort.Selection(at, s.getOrNull(1) == true)
                    }
                    else -> {}
                }
            } catch (e: Exception) { Swallow.note(e) }
        }
    }
}
