package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class Johnny3DTest {
    @Test fun types() {
        assertEquals("text/html", Johnny3D.mime("viewer.html")); assertEquals("text/javascript", Johnny3D.mime("js/a.mjs"))
        assertEquals("image/webp", Johnny3D.mime("model/low/materials.webp")); assertEquals("application/octet-stream", Johnny3D.mime("model/low/character.meshbin"))
        assertEquals("application/octet-stream", Johnny3D.mime("nodot"))
    }
    @Test fun ourFilesAreServed() {
        assertEquals("johnny3d/viewer.html", Johnny3D.assetPath("/viewer.html"))
        assertEquals("johnny3d/js/character-mesh.mjs", Johnny3D.assetPath("/js/character-mesh.mjs"))
        assertEquals("johnny3d/model/low/character.meshbin", Johnny3D.assetPath("/model/low/character.meshbin"))
        assertEquals("johnny3d/js/character-mesh.mjs", Johnny3D.assetPath("/js/character-mesh.mjs?v=2"))
    }
    @Test fun everythingElseIsRefused() {
        for (bad in listOf("/", "/../AndroidManifest.xml", "/js/../x.mjs", "/js/%2e%2e/x.mjs", "/js/a.txt", "/model/huge/character.meshbin", "/model/low/a/b.meshbin", "/personality.txt", "js/a.mjs", "/model/low/x\\y"))
            assertNull(bad, Johnny3D.assetPath(bad))
    }
    @Test fun everyBundledFileIsReachable() {
        val root = java.io.File("src/main/assets/johnny3d")
        if (!root.exists()) return
        root.walkTopDown().filter { it.isFile }.forEach {
            val rel = "/" + it.relativeTo(root).path.replace('\\', '/')
            assertEquals(rel, "johnny3d$rel", Johnny3D.assetPath(rel))
        }
    }

    @Test fun autoQualityAndTheFloatingBody() {
        assertEquals("high", Johnny3D.quality("auto", 256, false))
        assertEquals("medium", Johnny3D.quality("auto", 192, false))
        assertEquals("medium", Johnny3D.quality("auto", 512, true))
        assertEquals("high", Johnny3D.quality("high", 512, false, overlay = true))
        assertEquals("medium", Johnny3D.quality("auto", 512, false, overlay = true))
        assertEquals("low", Johnny3D.quality("low", 512, false, overlay = true))
    }

    @Test fun aLargerBodyKeepsItsFeetInPlace() {
        val b = Johnny3D.window(100, 200, 100, 200, 1.7f)
        assertEquals(400, b[1] + b[3]); assertEquals(150, b[0] + b[2] / 2)
        assertEquals(listOf(100, 200, 100, 200), Johnny3D.window(100, 200, 100, 200, Johnny3D.size(0)).toList())
    }

    @Test fun lightsWebViewAndTheBundledModel() {
        assertEquals("cinema", Johnny3D.lighting(0))
        assertEquals(true, Johnny3D.webviewOk("80.0.1")); assertEquals(false, Johnny3D.webviewOk("79.9")); assertEquals(false, Johnny3D.webviewOk(null))
        assertEquals("johnny3d/model/high/character.meshbin", Johnny3D.assetPath("/model/high/character.meshbin"))
        assertEquals(true, java.io.File("src/main/assets/johnny3d/model/high/character.meshbin").length() > 10_000_000)
    }
}
