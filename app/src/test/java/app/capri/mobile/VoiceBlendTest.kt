package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceBlendTest {
    @Test fun weightsAddUpToOne() { for (r in VoiceBlend.recipes) assertEquals(1f, r.parts.map { it.second }.sum(), 0.0001f) }

    @Test fun mixIsWeighted() {
        val v = VoiceBlend.mix(VoiceBlend.of("capri")!!) { floatArrayOf(if (it == "af_heart") 1f else 0f, 2f) }!!
        assertEquals(0.45f, v[0], 0.0001f); assertEquals(2f, v[1], 0.0001f)
        assertNull(VoiceBlend.mix(VoiceBlend.of("capri")!!) { if (it == "af_bella") null else floatArrayOf(1f) })
    }

    @Test fun blendsAreListedOnlyWhenTheirPartsExist() {
        assertEquals("capri", VoiceBlend.names(listOf("af_bella", "af_heart", "af_nicole")).first())
        assertEquals(listOf("af_heart"), VoiceBlend.names(listOf("af_heart")))
    }

    @Test fun slangWinsOverTheDictionary() { assertEquals("ʧˈum", KokoroText.word(emptyMap(), "Choom")); assertTrue("eddies" in VoiceBlend.slang) }
}
