package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class UiTranslateTest {
    private val es = UiTranslate.byCode("es")!!

    @Test fun moreThanFortyLanguagesWithUniqueCodes() {
        assertTrue(UiTranslate.languages.size >= 40); assertEquals(UiTranslate.languages.size, UiTranslate.languages.map { it.code }.toSet().size)
        assertTrue(UiTranslate.byCode("fa")!!.rtl); assertFalse(UiTranslate.byCode("fr")!!.rtl); assertNull(UiTranslate.byCode("xx"))
    }
    @Test fun listParsingUnescapes() {
        assertEquals(listOf("Hello", "A\nB", "C\\D"), UiTranslate.parseList("Hello\nA\\nB\n\nC\\\\D\nHello\n"))
    }
    @Test fun batchesRespectCountSizeAndSkipDone() {
        val all = (1..95).map { "string number $it" }
        val b = UiTranslate.batches(all, emptyMap())
        assertEquals(3, b.size); assertEquals(40, b[0].size); assertEquals(15, b[2].size)
        assertEquals(1, UiTranslate.batches(all, all.drop(5).associateWith { "x" }).size)
        val big = UiTranslate.batches(List(10) { "x".repeat(1000) }, emptyMap()); assertTrue(big.all { it.sumOf { s -> s.length } <= UiTranslate.MAX_CHARS })
    }
    @Test fun promptNumbersLinesAndKeepsBreaks() {
        val p = UiTranslate.prompt(es, listOf("SAVE", "Line one\nLine two"))
        assertTrue(p.contains("Spanish")); assertTrue(p.contains("1|SAVE")); assertTrue(p.contains("2|Line one" + UiTranslate.NL + "Line two"))
    }
    @Test fun parseTakesGoodLinesAndRejectsBadOnes() {
        val items = listOf("SAVE", "Open %s now", "Use [[open:x]]", "Cancel")
        val r = UiTranslate.parse("```\n1|GUARDAR\n2|Abrir ahora\n3|Usa [[open:x]]\n4|Cancelar\n9|fuera\nblabla\n```", items)
        assertEquals("GUARDAR", r["SAVE"]); assertNull(r["Open %s now"])            // lost %s
        assertEquals("Usa [[open:x]]", r["Use [[open:x]]"]); assertEquals("Cancelar", r["Cancel"]); assertEquals(3, r.size)
    }
    @Test fun lineBreakRoundTrips() {
        val r = UiTranslate.parse("1|Linea uno" + UiTranslate.NL + "Linea dos", listOf("Line one\nLine two"))
        assertEquals("Linea uno\nLinea dos", r["Line one\nLine two"])
    }
    @Test fun okChecksLengthAndBlank() {
        assertFalse(UiTranslate.ok("Save", "")); assertFalse(UiTranslate.ok("Save", "x".repeat(200))); assertFalse(UiTranslate.ok("A long sentence for the test", "a"))
        assertTrue(UiTranslate.ok("Save", "Guardar")); assertTrue(UiTranslate.ok("Hi {name}", "Hola {name}")); assertFalse(UiTranslate.ok("Hi {name}", "Hola {nombre}"))
    }
    @Test fun fileRoundTrip() {
        val m = mapOf("a\tb" to "c\nd", "x\\y" to "z")
        assertEquals(m, UiTranslate.decode(UiTranslate.encode(m))); assertTrue(UiTranslate.decode("").isEmpty())
    }
    @Test fun percent() { assertEquals(50, UiTranslate.percent(5, 10)); assertEquals(100, UiTranslate.percent(0, 0)) }
}
