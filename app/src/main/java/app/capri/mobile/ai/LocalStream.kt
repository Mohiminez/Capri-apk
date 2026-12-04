package app.capri.mobile

import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Streaming for the on-phone model: she starts speaking as the first words are produced instead of after the whole answer, and a stuck answer
 * is cancelled after a time limit instead of hanging forever. The engine's callback API is reached by reflection, so if a given engine version
 * doesn't have it, [run] returns null and the caller uses the ordinary one-shot call: nothing can break because of this.
 */
object LocalStream {
    class Result(val text: String, val timedOut: Boolean, val cancelled: Boolean = false)

    @Volatile private var stopFlag = false
    /** the person said stop: end the answer that is being written right now */
    fun stopNow() { stopFlag = true }

    /** Calls target.sendMessageAsync(text, callback[, extraContext]) and gathers what the callback delivers. null = this engine has no such call. */
    fun run(target: Any, text: String, extra: Map<String, Any>, onText: ((String) -> Unit)?, timeoutMs: Long): Result? {
        val m = target.javaClass.methods.firstOrNull { me ->
            me.name == "sendMessageAsync" && me.parameterTypes.size >= 2 && me.parameterTypes[0].isAssignableFrom(String::class.java) &&
                me.parameterTypes[1].isInterface && me.parameterTypes.drop(2).all { Map::class.java.isAssignableFrom(it) }
        } ?: return null
        val cbType = m.parameterTypes[1]
        stopFlag = false
        val sb = StringBuilder()
        val done = CountDownLatch(1)
        var error: Throwable? = null
        val handler = InvocationHandler { proxy, method, args ->
            val n = method.name
            when {
                n == "toString" -> "LocalStream.callback"
                n == "hashCode" -> System.identityHashCode(proxy)
                n == "equals" -> proxy === args?.getOrNull(0)
                n.contains("Done", true) || n.contains("Complete", true) || n.contains("Finish", true) -> { done.countDown(); null }
                n.contains("Error", true) || n.contains("Fail", true) -> { error = args?.getOrNull(0) as? Throwable ?: Exception("stream error"); done.countDown(); null }
                args != null && args.size == 1 -> {
                    val chunk = args[0]?.toString() ?: ""
                    synchronized(sb) {
                        // a chunk is normally only the new words; some engines send everything so far: handle both
                        if (sb.isNotEmpty() && chunk.length > sb.length && chunk.startsWith(sb.toString())) { sb.setLength(0); sb.append(chunk) } else sb.append(chunk)
                        onText?.invoke(sb.toString())
                    }
                    null
                }
                else -> null
            }
        }
        val cb = Proxy.newProxyInstance(cbType.classLoader, arrayOf(cbType), handler)
        val extras = m.parameterTypes.drop(2).map { extra }
        try { m.invoke(target, *(listOf<Any?>(text, cb) + extras).toTypedArray()) } catch (e: Throwable) { return null }   // not the call we expected: use the one-shot call instead
        var timedOut = false
        var cancelled = false
        val limit = System.currentTimeMillis() + timeoutMs
        while (!done.await(150, TimeUnit.MILLISECONDS)) {
            if (stopFlag) { cancelled = true; break }
            if (System.currentTimeMillis() >= limit) { timedOut = true; break }
        }
        if (timedOut || cancelled) {
            try { target.javaClass.methods.firstOrNull { it.name == "cancelProcess" && it.parameterTypes.isEmpty() }?.invoke(target) } catch (e: Throwable) { Swallow.note(e) }
            done.await(4, TimeUnit.SECONDS)
        }
        val err = error
        val got = synchronized(sb) { sb.toString() }
        if (err != null && got.isBlank() && !timedOut) throw err
        return Result(got, timedOut || cancelled, cancelled)
    }
}
