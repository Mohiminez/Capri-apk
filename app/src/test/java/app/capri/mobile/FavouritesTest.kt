package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavouritesTest {
    @Test fun kinds() {
        assertEquals("browser", Favourites.kindOf("my browser")); assertEquals("music", Favourites.kindOf("the music app"))
        assertEquals("browser", Favourites.kindOf("المتصفح")); assertEquals("chat", Favourites.kindOf("Chat App."))
        assertNull(Favourites.kindOf("chrome")); assertNull(Favourites.kindOf("spotify")); assertNull(Favourites.kindOf(""))
    }

    @Test fun usedMostWins() {
        val have = setOf("com.android.chrome", "org.mozilla.firefox")
        assertEquals("com.android.chrome", Favourites.choose("browser", have, emptyMap()))          // nothing learned: default order
        assertEquals("com.android.chrome", Favourites.choose("browser", have, mapOf("org.mozilla.firefox" to 1.0)))  // too little to count
        var s = ""
        repeat(4) { s = Favourites.bump(s, "org.mozilla.firefox") }
        assertEquals("org.mozilla.firefox", Favourites.choose("browser", have, Favourites.parse(s)))
        assertNull(Favourites.choose("browser", setOf("com.spotify.music"), emptyMap()))
        assertNull(Favourites.choose("nothing", have, emptyMap()))
    }

    @Test fun oldHabitsFade() {
        var s = ""
        repeat(5) { s = Favourites.bump(s, "com.android.chrome") }
        repeat(12) { s = Favourites.bump(s, "org.mozilla.firefox") }
        val m = Favourites.parse(s)
        assertTrue(m["org.mozilla.firefox"]!! > m["com.android.chrome"]!!)
        assertEquals(s, Favourites.bump(s, "com.not.an.app"))
    }
}
