package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class DiscordCtlTest {
    @Test fun parses() {
        assertEquals(DiscordCtl.Cmd.MUTE, DiscordCtl.parse("mute me on discord"))
        assertEquals(DiscordCtl.Cmd.MUTE, DiscordCtl.parse("اكتم المايك بالديسكورد"))
        assertEquals(DiscordCtl.Cmd.DEAFEN, DiscordCtl.parse("deafen me on Discord"))
        assertEquals(DiscordCtl.Cmd.LEAVE, DiscordCtl.parse("leave the discord call"))
        assertEquals(DiscordCtl.Cmd.OPEN, DiscordCtl.parse("open discord"))
    }
    @Test fun needsDiscordWord() {
        assertNull(DiscordCtl.parse("mute my phone"))
        assertNull(DiscordCtl.parse("what is discord"))
    }
    @Test fun cmdLookup() {
        assertEquals(DiscordCtl.Cmd.LEAVE, DiscordCtl.Cmd.of(" Leave "))
        assertNull(DiscordCtl.Cmd.of("ban"))
        assertEquals("[[discord:mute]]", DiscordCtl.tag(DiscordCtl.Cmd.MUTE))
    }
}
