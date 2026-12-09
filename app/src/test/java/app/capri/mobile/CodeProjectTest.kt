package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeProjectTest {
    private class MemFs(val files: MutableMap<String, String>) : CodeProject.Fs {
        override fun list() = files.keys.toList()
        override fun read(path: String) = files[path]
        override fun write(path: String, content: String): Boolean { files[path] = content; return true }
    }
    private class Rev : CodeProject.Revisions {
        val st = ArrayList<Pair<String, String?>>()
        override fun push(path: String, previous: String?) { st.add(path to previous) }
        override fun pop() = if (st.isEmpty()) null else st.removeAt(st.size - 1)
    }
    private fun fs() = MemFs(mutableMapOf("src/Main.kt" to "fun main() {\n  println(\"hi\")\n}", "README.md" to "# Demo\nrun main", "logo.png" to "binary"))

    @Test fun safePaths() {
        assertEquals("src/Main.kt", CodeProject.safePath(" /src/Main.kt "))
        assertNull(CodeProject.safePath("../secret.txt")); assertNull(CodeProject.safePath("a/../b.kt")); assertNull(CodeProject.safePath(".git/config"))
        assertNull(CodeProject.safePath("node_modules/x/y.js")); assertNull(CodeProject.safePath("")); assertNull(CodeProject.safePath("a//b.kt"))
        assertEquals(".github/ci.yml", CodeProject.safePath(".github/ci.yml"))
    }
    @Test fun treeSkipsBinary() { val t = CodeProject.tree(fs()); assertTrue("src/Main.kt" in t && "README.md" in t); assertFalse("logo.png" in t) }
    @Test fun findNamesAndText() {
        val f = fs()
        assertTrue(CodeProject.find(f, "main").contains("file: src/Main.kt"))
        assertTrue(CodeProject.find(f, "println").contains("src/Main.kt:2:"))
        assertEquals("Nothing matched \"zzzz\".", CodeProject.find(f, "zzzz"))
        assertTrue(CodeProject.find(f, "a").startsWith("Give me"))
    }
    @Test fun readNumbersLinesAndRefusesEscapes() {
        val r = CodeProject.read(fs(), "src/Main.kt")
        assertTrue(r.contains("2:   println(\"hi\")")); assertTrue(r.startsWith("src/Main.kt (3 lines)"))
        assertEquals("That is not a path inside the project.", CodeProject.read(fs(), "../x"))
        assertEquals("I could not read none.kt.", CodeProject.read(fs(), "none.kt"))
    }
    @Test fun codeBlockIsTheLastOne() {
        val reply = "Try:\n```kotlin\nval a = 1\n```\nor better:\n```kotlin\nval a = 2\nval b = 3\n```\nok"
        assertEquals("val a = 2\nval b = 3", CodeProject.lastCodeBlock(reply)); assertNull(CodeProject.lastCodeBlock("no code here"))
    }
    @Test fun saveKeepsTheOldTextAndUndoRestores() {
        val f = fs(); val rev = Rev()
        assertTrue(CodeProject.save(f, rev, "src/Main.kt", "fun main() {}").startsWith("Saved"))
        assertEquals("fun main() {}", f.files["src/Main.kt"])
        assertTrue(CodeProject.undo(f, rev).startsWith("Put src/Main.kt back"))
        assertTrue(f.files["src/Main.kt"]!!.contains("println"))
        assertEquals("There is nothing to undo.", CodeProject.undo(f, rev))
    }
    @Test fun saveRefusals() {
        val f = fs(); val rev = Rev()
        assertTrue(CodeProject.save(f, rev, "../x.kt", "a").startsWith("That is not")); assertTrue(CodeProject.save(f, rev, "logo.png", "a").startsWith("I only change"))
        assertTrue(CodeProject.save(f, rev, "new.kt", "x".repeat(300_000)).startsWith("That is too big"))
        assertTrue(CodeProject.save(f, rev, "new.kt", "val x = 1").startsWith("Created")); assertTrue(CodeProject.undo(f, rev).contains("created by me"))
    }
    @Test fun lookupDispatch() {
        val f = fs()
        assertTrue(CodeProject.lookup(f, "tree").startsWith("Project files"))
        assertTrue(CodeProject.lookup(f, "find|println").contains("src/Main.kt:2:"))
        assertTrue(CodeProject.lookup(f, "read|src/Main.kt|2").contains("2:   println"))
        assertTrue(CodeProject.lookup(f, "weird").startsWith("Use tree"))
    }
}
