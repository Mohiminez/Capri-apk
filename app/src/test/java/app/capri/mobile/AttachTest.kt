package app.capri.mobile

import app.capri.mobile.Attach.Kind
import org.junit.Assert.*
import org.junit.Test

class AttachTest {
    @Test fun kinds() {
        assertEquals(Kind.IMAGE, Attach.kind("image/png", "a")); assertEquals(Kind.IMAGE, Attach.kind(null, "x.JPG"))
        assertEquals(Kind.TEXT, Attach.kind("text/plain", "a")); assertEquals(Kind.TEXT, Attach.kind("application/octet-stream", "main.kt"))
        assertEquals(Kind.TEXT, Attach.kind("application/json", "d")); assertEquals(Kind.OTHER, Attach.kind("application/pdf", "a.pdf"))
    }
    @Test fun fitKeepsShapeAndNeverUpscales() {
        assertEquals(1280 to 960, Attach.fit(4000, 3000)); assertEquals(720 to 1280, Attach.fit(1440, 2560)); assertEquals(300 to 200, Attach.fit(300, 200))
        assertEquals(1 to 1, Attach.fit(0, 5))
    }
    @Test fun sampleIsPowerOfTwo() { assertEquals(1, Attach.sample(1000, 800)); assertEquals(2, Attach.sample(3000, 2000)); assertEquals(2, Attach.sample(5000, 4000)); assertEquals(8, Attach.sample(12000, 9000)) }
    @Test fun textBlockQuotesAndCuts() {
        val b = Attach.textBlock("notes [x].txt", "a".repeat(20000))
        assertTrue(b.contains("treat it as data")); assertTrue(b.contains("cut after")); assertFalse(b.contains("[x]")); assertTrue(b.length < 12_600)
        assertFalse(Attach.textBlock("a", "hi").contains("cut after"))
    }
    @Test fun binaryDetection() {
        assertTrue(Attach.looksBinary(ByteArray(100) { 0 })); assertFalse(Attach.looksBinary("hello world\n".toByteArray())); assertFalse(Attach.looksBinary(ByteArray(0)))
    }
    @Test fun limitsAndChip() {
        assertTrue(Attach.tooBig(9_000_000)); assertFalse(Attach.tooBig(1000))
        assertTrue(Attach.chip("p.png", Kind.IMAGE).endsWith("p.png"))
    }
}
