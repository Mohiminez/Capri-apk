package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModIdsTest {
    @Test fun uniqueIds() {
        assertEquals("neon", ModIds.unique("neon", emptySet(), null))
        assertEquals("neon-2", ModIds.unique("neon", setOf("neon"), null))
        assertEquals("neon-3", ModIds.unique("neon", setOf("neon", "neon-2"), null))
        assertEquals("neon", ModIds.unique("neon", setOf("neon"), "neon"))      // the same mod again: it updates itself
        assertEquals("mod", ModIds.unique("", emptySet(), null))
        assertEquals("dark-2", ModIds.unique("dark", setOf("dark"), "other"))
    }

    @Test fun rewritesTheIdInTheJson() {
        assertEquals("{ \"capriMod\": 2, \"id\": \"x-2\", \"name\": \"X\"}", ModIds.withId("{ \"capriMod\": 2, \"id\": \"x\", \"name\": \"X\"}", "x-2"))
        val added = ModIds.withId("{\"name\": \"Y\"}", "y")
        assertTrue(added.contains("\"id\": \"y\"") && added.contains("\"name\": \"Y\""))
        assertTrue(ModIds.withId("{\"id\": \"a\\\"b\", \"name\": \"Z\"}", "z").contains("\"id\": \"z\""))
    }
}
