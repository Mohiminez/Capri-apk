package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ShardTest {
    private fun zip(vararg e: Pair<String, String>): ByteArray {
        val o = ByteArrayOutputStream()
        ZipOutputStream(o).use { z -> for ((n, t) in e) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return o.toByteArray()
    }

    @Test fun roundTrip() {
        val b = Shard.make(mapOf("nick" to "Abu \"Z\"\nline", "replyLen" to 2, "prayerHanafi" to true, "k0" to "SECRETKEY", "huskToken" to "t"),
            "- likes tea\n* pinned", "be kind", mapOf("pip" to byteArrayOf(1, 2, 3)), "2026-11-29")
        assertTrue(Shard.isShard(b))
        val c = Shard.read(b)
        assertEquals("Abu \"Z\"\nline", c.settings["nick"]); assertEquals(2, c.settings["replyLen"]); assertEquals(true, c.settings["prayerHanafi"])
        assertFalse(c.settings.containsKey("k0")); assertFalse(c.settings.containsKey("huskToken"))
        assertEquals("- likes tea\n* pinned", c.notes); assertEquals("be kind", c.personality)
        assertEquals(3, c.companions["pip"]!!.size); assertEquals("android", c.capri); assertEquals("2026-11-29", c.made)
    }

    @Test fun keysAreCutOut() {
        val key = "sk-ant-" + "a".repeat(30)
        val c = Shard.read(Shard.make(mapOf("nick" to "x $key"), "token $key here", "", emptyMap(), "d"))
        assertFalse(c.notes.contains("sk-ant")); assertTrue(c.notes.contains(Shard.LEFT_OUT)); assertFalse((c.settings["nick"] as String).contains("sk-ant"))
    }

    @Test fun badFiles() {
        fun bad(b: ByteArray): Boolean = try { Shard.read(b); false } catch (e: Shard.Bad) { true }
        assertTrue(bad(zip("x.txt" to "hi")))
        assertTrue(bad(zip("shard.json" to "{\"format\":\"other\",\"version\":1}")))
        assertTrue(bad(zip("shard.json" to "{\"format\":\"capri-shard\",\"version\":9}")))
        assertTrue(bad("not a zip".toByteArray()))
        assertFalse(Shard.isShard("not a zip".toByteArray()))
    }

    @Test fun strangeEntriesAreIgnored() {
        val c = Shard.read(zip("shard.json" to "{\"format\":\"capri-shard\",\"version\":1}", "../evil.txt" to "x", "mods/Bad Name.capri-companion" to "x",
            "settings.json" to "{\"k1\":\"key\",\"nick\":\"Z\",\"replyLen\":3}"))
        assertEquals(0, c.companions.size); assertEquals(setOf("nick", "replyLen"), c.settings.keys)
    }
}
