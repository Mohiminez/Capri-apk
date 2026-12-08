package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class WorkflowTest {
    private fun reset() = Workflow.cancel()

    @Test fun parsesCommands() {
        assertEquals("morning", (Workflow.parse("Record workflow morning") as Workflow.Cmd.Start).name)
        assertEquals("work mode", (Workflow.parse("start recording a routine called Work Mode!") as Workflow.Cmd.Start).name)
        assertEquals("الصبح", (Workflow.parse("سجلي روتين الصبح") as Workflow.Cmd.Start).name)
        assertTrue(Workflow.parse("save workflow") is Workflow.Cmd.Save); assertTrue(Workflow.parse("خزني الروتين") is Workflow.Cmd.Save)
        assertTrue(Workflow.parse("cancel recording") is Workflow.Cmd.Cancel); assertNull(Workflow.parse("open youtube")); assertNull(Workflow.parse("record a song"))
    }
    @Test fun recordsOnlyReplayableAndOnlyWhileRecording() {
        reset()
        Workflow.note("open", "youtube"); assertEquals(0, Workflow.count)
        assertTrue(Workflow.begin("Morning"))
        Workflow.note("open", "Spotify"); Workflow.note("hands", "tap send"); Workflow.note("do", "buy things"); Workflow.note("music", "lofi"); Workflow.note("music", "lofi")
        assertEquals(2, Workflow.count)
        val line = Workflow.finish(false)!!
        assertEquals("morning => On it. [[open:Spotify]] [[music:lofi]]", line); assertFalse(Workflow.recording)
    }
    @Test fun argumentsCannotBreakTheLine() {
        reset(); Workflow.begin("x"); Workflow.note("open", "a]] [[do:evil\nnext|x")
        val l = Workflow.finish(false)!!
        assertFalse(l.contains("[[do:")); assertEquals(1, l.lines().size); assertFalse(l.substringAfter("=>").contains("|"))
    }
    @Test fun emptyRecordingGivesNothing() { reset(); Workflow.begin("x"); assertNull(Workflow.finish(false)) }
    @Test fun stepsAreCapped() { reset(); Workflow.begin("x"); for (i in 1..30) Workflow.note("open", "app$i"); assertEquals(Workflow.MAX_STEPS, Workflow.count); reset() }
    @Test fun mergeReplacesSamePhrase() {
        val m = Workflow.merge("hi => hello\nmorning => old", "morning => new")
        assertEquals("hi => hello\nmorning => new", m)
    }
    @Test fun nameIsCleaned() { assertEquals("a b c", Workflow.cleanName(" A [b] => c ")); assertEquals(30, Workflow.cleanName("x".repeat(99)).length) }
    @Test fun handleFlowEndToEnd() {
        reset(); var stored = ""
        assertTrue(Workflow.handle("record workflow chill", "", false) { stored = it }!!.contains("Recording"))
        Workflow.note("open", "YouTube"); Workflow.note("timer", "10 minutes")
        val r = Workflow.handle("save workflow", "hi => hello", false) { stored = it }!!
        assertTrue(r.contains("Saved") && r.contains("2 steps")); assertEquals("hi => hello\nchill => On it. [[open:YouTube]] [[timer:10 minutes]]", stored)
        assertEquals("I'm not recording anything.", Workflow.handle("save workflow", "", false) { })
        assertNull(Workflow.handle("hello there", "", false) { })
    }
}
