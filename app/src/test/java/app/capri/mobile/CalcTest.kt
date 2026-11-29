package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class CalcTest {
    private fun a(s: String) = Calc.answer(s, false, Random(1))

    @Test fun sums() {
        assertEquals("= 4", a("2+2")); assertEquals("= 4", a("what is 2 plus 2?")); assertEquals("= 14", a("2 + 3 * 4"))
        assertEquals("= 20", a("(2+3)*4")); assertEquals("= 8", a("2^3")); assertEquals("= 0.333333", a("what's 1/3"))
        assertEquals("= 0.3", a("0.1 + 0.2")); assertEquals("= 6", a("calculate 12 divided by 2")); assertEquals("= 12", a("3 times 4"))
        assertEquals("= 3", a("sqrt(9)")); assertEquals("= 5", a("square root of 25")); assertEquals("= 1000000", a("1,000 * 1,000"))
        assertEquals("= 24", Calc.answer("٢٠ + ٤", true)); assertEquals("= 6", Calc.answer("احسب ٣ ضرب ٢", true))
    }

    @Test fun notSums() {
        assertNull(a("555-1234")); assertNull(a("2024-11-29")); assertNull(a("open 2 apps")); assertNull(a("hello there")); assertNull(a("2+")); assertNull(a(""))
        assertNull(a("tell me a story about 5 dragons and 3 knights")); assertNull(a("x"))
        assertEquals("= 5", a("what is 8-3")); assertNull(a("pick up the phone and call mom")); assertNull(a("choose pizza or burgers"))
        assertTrue(a("what is 1/0")!!.contains("zero"))
    }

    @Test fun percent() {
        assertEquals("= 36", a("15% of 240")); assertEquals("= 50", a("what is 20 percent of 250")); assertEquals("= 36", Calc.answer("١٥٪ من ٢٤٠", true))
        assertEquals("= 25%", a("what percent is 50 of 200")); assertEquals("= 115", a("add 15% to 100")); assertEquals("= 85", a("take off 15% from 100"))
    }

    @Test fun units() {
        assertEquals("= 8.04672", a("5 miles to km")); assertEquals("= 100", a("convert 212 f to c")); assertEquals("= 37", a("98.6 fahrenheit in celsius").let { it!!.replace("= 37.0", "= 37") })
        assertEquals("= 2", a("2000 g to kg")); assertEquals("= 1", a("1024 mb to gb")); assertEquals("= 90", a("1.5 hours to minutes"))
        assertEquals("= 1000", a("1 km to m")); assertNull(a("5 km to kg")); assertNull(a("5 apples to oranges"))
    }

    @Test fun chance() {
        val r3 = Random(3); for (i in 1..20) { val r = Calc.answer("roll a dice", false, r3)!!; assertTrue(r, Regex("You rolled [1-6]\\.").matches(r)) }
        assertTrue(Regex("You rolled \\d+ \\(d20\\)\\.").matches(Calc.answer("roll a d20", false, Random(3))!!))
        val r0 = Random(7); val h = (1..40).map { Calc.answer("flip a coin", false, r0)!! }.toSet(); assertEquals(setOf("Heads.", "Tails."), h)
        val r2 = Random(5); for (i in 1..30) { val n = Calc.answer("pick a number between 5 and 8", false, r2)!!.removePrefix("Number: ").toInt(); assertTrue(n in 5..8) }
        val r1 = Random(9); val c = (1..30).map { Calc.answer("choose between pizza or burgers", false, r1)!! }.toSet(); assertEquals(setOf("I pick: pizza", "I pick: burgers"), c)
        assertTrue(Calc.answer("ارمي النرد", true, Random(1))!!.startsWith("طلع"))
    }
}
