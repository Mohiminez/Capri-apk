package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListsTest {
    private fun tag(s: String) = Lists.parse(s)?.let { Lists.tag(it) }

    @Test fun english() {
        assertEquals("add|shopping|milk", tag("add milk to my shopping list"))
        assertEquals("add|list|eggs", tag("Capri, please add eggs to the list"))
        assertEquals("add|todo|call mum", tag("put call mum on my to-do list"))
        assertEquals("remove|shopping|milk", tag("remove milk from my shopping list"))
        assertEquals("show|shopping|", tag("what's on my shopping list?"))
        assertEquals("show|list|", tag("show my list"))
        assertEquals("clear|todo|", tag("clear my todo list"))
    }

    @Test fun arabic() {
        assertEquals("add|shopping|حليب", tag("ضيف حليب الى قائمة التسوق"))
        assertEquals("add|list|حليب", tag("ضيف حليب لقائمتي"))
        assertEquals("remove|list|حليب", tag("شيل حليب من القائمة"))
        assertEquals("show|shopping|", tag("شنو في قائمة التسوق"))
        assertEquals("show|list|", tag("شنو بقائمتي"))
        assertEquals("clear|list|", tag("امسح القائمة"))
    }

    @Test fun notLists() {
        assertNull(Lists.parse("what is the weather")); assertNull(Lists.parse("add 2 and 3")); assertNull(Lists.parse("add milk to my cart"))
        assertNull(Lists.parse("tell me a long list of animals"))
    }

    @Test fun runs() {
        var st = ""
        fun go(s: String): String { val (n, say) = Lists.run(st, Lists.parse(s)!!, false); st = n; return say }
        assertTrue(go("add milk to my shopping list").contains("1 item"))
        assertTrue(go("add Eggs to my shopping list").contains("2 items"))
        assertTrue(go("add milk to my shopping list").contains("already"))
        assertEquals(listOf("milk", "Eggs"), Lists.items(st, Lists.SHOPPING))
        assertTrue(go("what's on my shopping list").contains("1. milk; 2. Eggs"))
        assertTrue(go("remove egg from my shopping list").contains("Removed \"Eggs\""))
        assertTrue(go("remove bread from my shopping list").contains("couldn't find"))
        assertTrue(go("add call mum to my to-do list").contains("to-do list"))
        assertEquals(listOf("call mum"), Lists.items(st, Lists.TODO)); assertEquals(listOf("milk"), Lists.items(st, Lists.SHOPPING))
        assertTrue(go("clear my shopping list").contains("Cleared"))
        assertEquals(emptyList<String>(), Lists.items(st, Lists.SHOPPING))
        assertTrue(go("show my list").contains("empty"))
    }

    @Test fun arabicSay() {
        val (st, say) = Lists.run("", Lists.parse("ضيف حليب لقائمتي")!!, true)
        assertTrue(say.contains("ضفت")); assertEquals(listOf("حليب"), Lists.items(st, Lists.PLAIN))
        assertNotNull(Lists.fromTag("add|shopping|bread")); assertNull(Lists.fromTag("add|shopping|"))
    }

    @Test fun storeIsSafe() {
        val m = Lists.decode("shopping\tmilk\n\ngarbage\nshopping\t \nshopping\teggs")
        assertEquals(listOf("milk", "eggs"), m["shopping"])
        assertEquals("shopping\tmilk\nshopping\teggs", Lists.encode(m))
    }
}
