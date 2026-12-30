package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MfToolsTest {
    @Test fun everyTileGoesSomewhereReal() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        for (t in MfTools.all) {
            val kind = t.go.substringBefore(':'); val to = t.go.substringAfter(':')
            when (kind) {
                "act" -> assertTrue(t.id, manifest.contains("\".${to}Activity\""))
                "set" -> assertTrue(t.id, to in MfTools.sections && t.sectionEn.isNotEmpty() && t.sectionAr.isNotEmpty())
                "tab" -> assertTrue(t.id, to == "mods" || to == "calls")
                else -> assertTrue("unknown " + t.go, false)
            }
        }
    }

    @Test fun sectionTitlesExist() {
        val ui = File("src/main/java/app/capri/mobile/ui").listFiles()!!.filter { it.name.startsWith("Main") && it.name != "Mainframe.kt" }.joinToString("\n") { it.readText() }
        for (t in MfTools.all.filter { it.go.startsWith("set:") }) assertTrue(t.sectionEn, ui.contains("t(\"${t.sectionEn}\", \"${t.sectionAr}\")"))
    }

    @Test fun idsAreUniqueAndCategoriesKnown() {
        assertEquals(MfTools.all.size, MfTools.all.map { it.id }.toSet().size)
        assertTrue(MfTools.all.all { it.cat in MfTools.cats && it.cat != "ALL" })
    }

    @Test fun filtersAndSorts() {
        assertEquals(MfTools.all.size, MfTools.list(0, 0, "", false).size)
        assertTrue(MfTools.list(2, 0, "", false).all { it.cat == "PLAY" })
        var use = ""
        repeat(3) { use = MfTools.used(use, "room") }
        use = MfTools.used(use, "chess")
        assertEquals(listOf("room", "chess"), MfTools.list(0, 2, use, false).take(2).map { it.id })
        assertEquals("Alerts", MfTools.list(0, 1, "", false).first().en)
        assertEquals(mapOf("a" to 2), MfTools.parseUse("a:2,broken,:3,b:x"))
    }

    @Test fun pinnedToolsComeFirstAndCanBeLetGo() {
        val pins = MfTools.togglePin(MfTools.togglePin("", "chess"), "manga")
        val first = MfTools.list(0, 0, "", false, pins).take(2).map { it.id }.toSet()
        org.junit.Assert.assertEquals(setOf("chess", "manga"), first)
        org.junit.Assert.assertEquals("manga", MfTools.togglePin(pins, "chess"))
    }

    @Test fun everyToolHasADrawableIcon() {
        for (t in MfTools.all) org.junit.Assert.assertTrue(t.id, t.id in IconArt.paths)
        for ((id, path) in IconArt.paths) org.junit.Assert.assertTrue(id, IconArt.parse(path).isNotEmpty())
    }
}
