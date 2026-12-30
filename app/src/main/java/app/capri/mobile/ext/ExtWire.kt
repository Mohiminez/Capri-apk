package app.capri.mobile

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

// One message across the sandbox wall, in either direction: a JSON header and raw bytes. Pure, unit tested.
class ExtWire(val header: String, val body: ByteArray = ByteArray(0)) {
    fun write(to: OutputStream) {
        val o = DataOutputStream(to)
        val h = header.toByteArray()
        o.writeInt(h.size); o.write(h); o.writeInt(body.size); o.write(body); o.flush()
    }

    companion object {
        const val MAX_HEADER = 4 * 1024 * 1024
        const val MAX_BODY = 16 * 1024 * 1024

        /** The lengths are checked before anything is allocated: the other side is not trusted. */
        fun read(from: InputStream): ExtWire {
            val i = DataInputStream(from)
            fun part(max: Int): ByteArray {
                val n = i.readInt()
                require(n in 0..max) { "message too big" }
                return ByteArray(n).also { i.readFully(it) }
            }
            val h = String(part(MAX_HEADER))
            return ExtWire(h, part(MAX_BODY))
        }
    }
}
