package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ChatSearchTest {
    private val log = listOf("Open YouTube for me", "ذكرني بالاجتماع بكرة", "what is the weather in Basra", "أحب القهوة", "Reminder: call mum")
    @Test fun emptyQueryKeepsAll() = assertEquals(log, ChatSearch.filter(log, { it }, "   "))
    @Test fun caseDoesNotMatter() = assertEquals(listOf("Open YouTube for me"), ChatSearch.filter(log, { it }, "youtube"))
    @Test fun everyWordMustBePresentInAnyOrder() {
        assertEquals(listOf("what is the weather in Basra"), ChatSearch.filter(log, { it }, "basra weather"))
        assertTrue(ChatSearch.filter(log, { it }, "basra youtube").isEmpty())
    }
    @Test fun arabicSpellingsMeet() {
        assertEquals(listOf("أحب القهوة"), ChatSearch.filter(log, { it }, "احب"))
        assertEquals(listOf("أحب القهوة"), ChatSearch.filter(log, { it }, "القهوه"))
        assertEquals(listOf("ذكرني بالاجتماع بكرة"), ChatSearch.filter(log, { it }, "بكره"))
    }
    @Test fun marksAreIgnored() = assertTrue(ChatSearch.matches("القَهْوَة", "القهوه"))
    @Test fun noMatch() = assertTrue(ChatSearch.filter(log, { it }, "zebra").isEmpty())
    @Test fun worksOnAnyItemType() = assertEquals(1, ChatSearch.filter(listOf(1 to "hello there", 2 to "bye"), { it.second }, "hello").size)
}
