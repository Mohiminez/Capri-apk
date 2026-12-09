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
        for (bad in listOf("/", "/../AndroidManifest.xml", "/js/../x.mjs", "/js/%2e%2e/x.mjs", "/js/a.txt", "/model/high/character.meshbin", "/model/low/a/b.meshbin", "/personality.txt", "js/a.mjs", "/model/low/x\\y"))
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
}
