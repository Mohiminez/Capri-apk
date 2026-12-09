package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlongTest {
    @Test fun phrases() {
        for (s in listOf("watch this with me", "Watch along", "capri, watch this video with me", "watch along with me!", "let's watch this together", "شاهد معي", "شوفي معي", "تفرج معي", "خلنا نشوف هذا سوا"))
            assertEquals(s, true, Along.parse(s))
        for (s in listOf("stop watching along", "stop watching with me", "وقف المشاهدة", "بس التفرج"))
            assertEquals(s, false, Along.parse(s))
        for (s in listOf("watch the download for me", "stop watching", "what should I watch", "watch out", "tell me a story"))
            assertNull(Along.parse(s))
    }

    @Test fun memoryKeepsTheNewest() {
        val m = Along.Memory(3)
        for (i in 1..5) m.add("line $i")
        assertEquals(3, m.size); assertEquals("- line 3\n- line 4\n- line 5", m.text())
        m.add("   "); assertEquals(3, m.size); m.clear(); assertEquals("", m.text())
        m.add("x".repeat(500)); assertEquals(Along.MAX_LINE + 2, m.text().length)
    }

    @Test fun replies() {
        assertNull(Along.comment("NOTHING")); assertNull(Along.comment("  nothing happened ")); assertNull(Along.comment("")); assertNull(Along.comment(null))
        assertEquals("Ha, he fell!", Along.comment("\"Ha, he fell!\"\nsecond line"))
        assertEquals(Along.MAX_LINE, Along.comment("y".repeat(400))!!.length)
    }

    @Test fun promptAndPacing() {
        val p = Along.prompt("- Ha, he fell!", "SCREEN TEXT", false, false)
        assertTrue(p.contains("SCREEN TEXT") && p.contains("do not repeat") && p.contains("NOTHING"))
        assertFalse(Along.prompt("", "S", true, true).contains("S\n"))
        assertTrue(Along.prompt("", "x", false, true).contains("picture"))
        assertFalse(Along.canSpeak(10_000, 0)); assertTrue(Along.canSpeak(31_000, 0))
        assertTrue(Along.expired(91 * 60_000L, 0)); assertFalse(Along.expired(60 * 60_000L, 0))
    }

    @Test fun sceneLineIsParsedAndNeverSpoken() {
        val r = "NOTHING\nSCENE: A man is cooking pasta in a kitchen."
        assertNull(Along.comment(r)); assertEquals("A man is cooking pasta in a kitchen.", Along.scene(r))
        assertEquals("Wow!", Along.comment("Wow!\nSCENE: a goal is scored")); assertNull(Along.comment("SCENE: only a scene"))
        assertNull(Along.scene("Wow!")); assertNull(Along.scene("SCENE: x"))
    }
    @Test fun unchangedPictureNeedsNoModel() {
        val a = IntArray(144) { 100 }
        assertFalse(Along.pictureChanged(a, IntArray(144) { 103 })); assertTrue(Along.pictureChanged(a, IntArray(144) { 160 }))
        assertTrue(Along.pictureChanged(null, a)); assertEquals(100, Along.lumaDiff(a, IntArray(5)))
        assertEquals(Along.textSig("Score 1:0  12:31"), Along.textSig("Score 2:0 12:32"))
        assertTrue(Along.textSig("Goal!") != Along.textSig("Penalty"))
    }
    @Test fun sceneGoesStaleThenDisappears() {
        assertEquals(0, Along.sceneState(30_000)); assertEquals(1, Along.sceneState(75_000)); assertEquals(2, Along.sceneState(95_000))
        assertTrue(Along.sceneContext("a goal", 10_000).contains("right now")); assertTrue(Along.sceneContext("a goal", 70_000).contains("moment ago"))
        assertEquals("", Along.sceneContext("a goal", 100_000)); assertEquals("", Along.sceneContext("", 1))
    }
    @Test fun quietAfterYouAndSettings() {
        assertTrue(Along.quietAfterYou(15_000, 8_000)); assertFalse(Along.quietAfterYou(30_000, 8_000))
        assertEquals(15, Along.lookSeconds(0)); assertEquals(300, Along.lookSeconds(999)); assertEquals(10, Along.lookSeconds(3))
        assertEquals(30, Along.gapSeconds(0)); assertEquals(90, Along.maxMinutes(0)); assertEquals(180, Along.maxMinutes(500))
        assertFalse(Along.canSpeak(20_000, 0, 30)); assertTrue(Along.canSpeak(20_000, 0, 10)); assertTrue(Along.expired(6 * 60_000L, 0, 5))
    }
    @Test fun lessOfThat() {
        assertTrue(Along.parseLess("Less of that!")); assertTrue(Along.parseLess("قللي من هالنوع")); assertFalse(Along.parseLess("less"))
        val m = Along.Memory(); m.add("Nice goal"); m.dislike(m.last()); assertTrue(m.dislikes().contains("Nice goal")); m.clear(); assertEquals("", m.dislikes())
    }
    @Test fun promptCarriesMediaAndDislikes() {
        val p = Along.prompt("", "txt", false, false, "Song X by Y", "- Nice goal")
        assertTrue(p.contains("Song X by Y")); assertTrue(p.contains("less of this kind")); assertTrue(p.contains("SCENE:"))
    }
}
