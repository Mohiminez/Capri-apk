package app.capri.mobile

import java.io.File

/**
 * What the translator remembers about one story: how each name was written, who is a man and who a woman, what you asked it to do, and the
 * last lines it wrote. Each series in the library has its own, so one story's names never turn up in another.
 */
interface MangaBook {
    var names: String
    var cast: String
    var earlier: String
    /** What the story is, from its page in the library. */
    val about: String get() = ""
    /** Your own words to the translator about this story. */
    val note: String get() = ""
}

/** For pictures that belong to no series: imported files and the floating translator. */
class PrefBook(private val prefs: Prefs) : MangaBook {
    override var names get() = prefs.getS("mangaNames", ""); set(v) = prefs.putS("mangaNames", v)
    override var cast get() = prefs.getS("mangaCast", ""); set(v) = prefs.putS("mangaCast", v)
    override var earlier = ""
}

/** Kept in the series' own folder, so deleting the series deletes it too. */
class FileBook(private val dir: File, override val about: String = "") : MangaBook {
    private fun read(name: String) = File(dir, name).takeIf { it.isFile }?.readText().orEmpty()
    private fun keep(name: String, text: String) { try { dir.mkdirs(); File(dir, name).writeText(text) } catch (e: Exception) { Swallow.note(e) } }
    override var names get() = read("names.txt"); set(v) = keep("names.txt", v)
    override var cast get() = read("cast.txt"); set(v) = keep("cast.txt", v)
    override var earlier get() = read("earlier.txt"); set(v) = keep("earlier.txt", v)
    override var note get() = read("note.txt"); set(v) = keep("note.txt", v.take(600))
}
