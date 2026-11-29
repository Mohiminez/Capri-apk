package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionsTest {
    private val good = """{"format":1,"id":"pip","name":"Pip","wake_names":["Pipster","pip"],"greetings":["Morning!","Still up?","Hi there"],"voice":{"free_speaker":2,"free_speed":1.1}}"""

    private fun bad(json: String, text: String = "You are Pip."): String? = try { Companions.parse(json, text); null } catch (e: Companions.Bad) { e.message }

    @Test fun readsAGoodPack() {
        val p = Companions.parse(good, "You are Pip.")
        assertEquals("pip", p.id); assertEquals("Pip", p.name)
        assertEquals(listOf("Pipster"), p.wake)          // its own name is not repeated
        assertEquals(3, p.greetings.size); assertEquals(2, p.speaker)
    }

    @Test fun refusesBrokenPacks() {
        assertNotNull(bad("not json"))
        assertNotNull(bad("""{"name":""}"""))
        assertNotNull(bad("""{"name":"Pip","id":"Bad Id"}"""))
        assertNotNull(bad("""{"name":"Pip","greetings":["a","b"]}"""))
        assertNotNull(bad("""{"name":"Pip","greetings":["see https://x.com","b","c"]}"""))
        assertNotNull(bad("""{"name":"Pip","voice":{"free_speaker":500}}"""))
        assertNotNull(bad("""{"name":"Pip","voice":{"free_speed":9}}"""))
        assertNotNull(bad(good, "   "))
    }

    @Test fun greetingsByHour() {
        val p = Companions.parse(good, "x")
        assertEquals("Morning!", Companions.greet(p, 8)); assertEquals("Still up?", Companions.greet(p, 1)); assertEquals("Hi there", Companions.greet(p, 15))
        assertNull(Companions.greet(null, 8))
        assertNull(Companions.greet(Companions.parse("""{"name":"Pip"}""", "x"), 8))
    }

    @Test fun wakeNames() {
        val re = Companions.wakeRegex(Companions.parse(good, "x"))!!
        assertTrue(re.containsMatchIn("hey Pipster open it")); assertTrue(re.containsMatchIn("pip")); assertFalse(re.containsMatchIn("pipette"))
    }

    @Test fun personaKeepsTheSafetyLines() {
        val s = Companions.persona(Companions.parse(good, "You are Pip."), "SAFE LINES")
        assertTrue(s.startsWith("You are Pip.")); assertTrue(s.contains("AI companion")); assertTrue(s.endsWith("SAFE LINES"))
    }

    @Test fun zipRoundTrip() {
        val z = Companions.pack(good, "You are Pip.")
        val p = Companions.unpack(z.inputStream())
        assertEquals("Pip", p.name); assertEquals("You are Pip.", p.personality)
    }

    @Test fun templatesMakeValidPacks() {
        assertEquals(5, Companions.templates.size)
        for (t in Companions.templates) {
            val json = Companions.json("Mochi \"Moo\"", listOf("Mo"), t.greetings, 6, 1.1)
            val p = Companions.parse(json, Companions.fill(t, "Mochi \"Moo\""))
            assertEquals("mochi-moo", p.id); assertTrue(p.personality.contains("Mochi"))
            assertFalse(t.text.contains("girlfriend") && !t.text.contains("never"))
        }
    }

    @Test fun directoryOffersCompanions() {
        assertEquals("companion", ModDirectory.kindOf("pip.capri-companion"))
        assertTrue(ModDirectory.Listing("pip", "pip.capri-companion", "Pip", "companion", "", "").usable)
    }

    @Test fun samplesAreValid() {
        for (sm in Companions.samples) { val p = Companions.parse(sm.json, sm.personality); assertTrue(p.personality.contains(p.name)); assertEquals(3, p.greetings.size) }
    }
}
