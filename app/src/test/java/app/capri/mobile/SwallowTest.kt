package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class SwallowTest {
    private fun boom(): Throwable = try { throw IllegalStateException("bad") } catch (e: Exception) { e }
    @Test fun countsByPlace() {
        Swallow.clear()
        val e = boom()
        Swallow.note(e); Swallow.note(e)
        assertEquals(2, Swallow.total())
        val r = Swallow.report()
        assertEquals(1, r.size)
        assertTrue(r[0].startsWith("2x ")); assertTrue(r[0].contains("IllegalStateException: bad"))
    }
    @Test fun neverThrowsAndClears() {
        Swallow.clear()
        Swallow.note(RuntimeException())
        assertEquals(1, Swallow.total())
        Swallow.clear(); assertEquals(0, Swallow.total()); assertTrue(Swallow.report().isEmpty())
    }
    @Test fun sortsByCount() {
        Swallow.clear()
        fun a(): Throwable = try { throw RuntimeException("a") } catch (e: Exception) { e }
        fun b(): Throwable = try { throw RuntimeException("b") } catch (e: Exception) { e }
        Swallow.note(a()); Swallow.note(b()); Swallow.note(b())
        assertTrue(Swallow.report()[0].startsWith("2x "))
    }
}
