package app.capri.mobile

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Reading a zip entry without letting a small file unpack into all the memory there is. */
object Zips {
    /** at most [limit] bytes of [input]; with [strict] a longer one is refused instead of cut */
    fun readCapped(input: InputStream, limit: Int, strict: Boolean = false): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf, 0, minOf(buf.size, limit - out.size() + 1))
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > limit) {
                if (strict) throw java.io.IOException("too big")
                return out.toByteArray().copyOf(limit)
            }
        }
        return out.toByteArray()
    }
}
