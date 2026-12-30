package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class MiniAppsTest {
    private fun file(header: String) = "<!-- capri-app $header -->\n<!DOCTYPE html><p>hi</p>"
    private val good = file("""{"format":1,"id":"my-app","name":"My app","description":"a game","hosts":["lichess.org"]}""")
    private fun fails(text: String) = assertEquals(text, true, try { MiniApps.parse(text); false } catch (e: MiniApps.Bad) { true })

    @Test fun readsTheDesktopFormat() {
        val a = MiniApps.parse(good)
        assertEquals("my_app", a.tool); assertEquals(listOf("lichess.org"), a.hosts)
        assertEquals(true, MiniApps.wrapped(a).indexOf("Content-Security-Policy") < MiniApps.wrapped(a).indexOf("<p>hi</p>"))
        fails("<p>no header</p>")
        fails(file("""{"format":1,"id":"my-app","name":"n","description":"d","files":true}"""))
        for (h in listOf("localhost", "192.168.0.1", "printer.local", "a.internal", "nodot"))
            fails(file("""{"format":1,"id":"a","name":"n","description":"d","hosts":["$h"]}"""))
    }

    @Test fun reachesOnlyItsOwnHosts() {
        val hosts = listOf("lichess.org")
        assertEquals(true, MiniApps.mayReach("https://lichess.org/api?x=1", hosts))
        assertEquals(true, MiniApps.mayReach("https://lichess.org/x?f=A|B {c}", hosts))
        assertEquals(true, MiniApps.mayReach("data:image/png;base64,AA==", hosts))
        for (bad in listOf("http://lichess.org/", "https://evil.example/", "https://lichess.org.evil.example/", "https://user@lichess.org/", "https://lichess.org:8443/", "file:///etc/hosts", "content://x", "intent://x"))
            assertEquals(bad, false, MiniApps.mayReach(bad, hosts))
        assertEquals(true, MiniApps.policy(emptyList()).contains("connect-src 'none'"))
    }

    @Test fun aChangedFileAsksAgainAndNotesStaySmall() {
        val on = MiniApps.turn("", "a", "111")
        assertEquals(true, MiniApps.isOn(on, "a", "111")); assertEquals(false, MiniApps.isOn(on, "a", "222"))
        assertEquals("", MiniApps.turn(on, "a", null))
        val notes = LinkedHashMap<String, String>()
        assertEquals(true, MiniApps.put(notes, "best", "{\"x\":\"<\\/script>\"}"))
        assertEquals(notes, MiniApps.decode(MiniApps.encode(notes)))
        assertEquals(false, MiniApps.put(notes, "big", "x".repeat(300 * 1024))); assertEquals(1, notes.size)
        assertEquals(false, MiniApps.put(notes, "bad key!", "1"))
    }
}
