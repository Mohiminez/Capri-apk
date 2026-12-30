package app.capri.mobile

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

// Android's signature check reads an APK through its table of contents. What is handed to the sandbox is rebuilt from that same table, so
// nothing hidden elsewhere in the download can be run. Pure, unit tested.
object ExtPack {
    const val MAX_ENTRY = 24 * 1024 * 1024
    const val MAX_TOTAL = 52L * 1024 * 1024

    fun isDex(name: String) = name.matches(Regex("classes\\d*\\.dex"))
    private fun wanted(name: String) = isDex(name) || (name.startsWith("assets/") && !name.endsWith("/"))

    fun clean(apk: File, to: File) {
        ZipFile(apk).use { zip ->
            ZipOutputStream(to.outputStream().buffered()).use { out ->
                var total = 0L
                for (e in zip.entries()) {
                    if (!wanted(e.name)) continue
                    val bytes = zip.getInputStream(e).use { Zips.readCapped(it, MAX_ENTRY, true) }
                    total += bytes.size
                    require(total <= MAX_TOTAL) { "extension too big" }
                    out.putNextEntry(ZipEntry(e.name)); out.write(bytes); out.closeEntry()     // a name twice is refused here
                }
            }
        }
    }
}
