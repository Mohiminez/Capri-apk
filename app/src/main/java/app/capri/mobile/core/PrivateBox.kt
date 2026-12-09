package app.capri.mobile

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * A password-protected private memory box, after CapriCore's private memory: notes you want kept apart from everything else.
 * The password makes a key (PBKDF2 with a random salt) that is never stored; the notes are sealed with AES-GCM, so a wrong password
 * or any change to the file simply fails to open. The box is never put in her prompts or sent to any brain.
 */
object PrivateBox {
    const val MIN_PASSWORD = 8
    const val MAX_NOTES = 200
    const val MAX_NOTE = 600
    private const val ITER = 150_000
    private const val MAGIC = "capri-box1"

    fun passwordOk(p: String) = p.length in MIN_PASSWORD..256

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password.toCharArray(), salt, ITER, 256)).encoded
        return SecretKeySpec(k, "AES")
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    /** Seals the notes. The result is one text line: magic:salt:iv:ciphertext (hex). */
    fun seal(password: String, notes: List<String>): String {
        require(passwordOk(password)) { "password length" }
        val clean = notes.map { it.replace('\n', ' ').trim().take(MAX_NOTE) }.filter { it.isNotEmpty() }.take(MAX_NOTES)
        val rnd = SecureRandom(); val salt = ByteArray(16).also { rnd.nextBytes(it) }; val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        val body = c.doFinal((MAGIC + "\n" + clean.joinToString("\n")).toByteArray(Charsets.UTF_8))
        return "$MAGIC:${hex(salt)}:${hex(iv)}:${hex(body)}"
    }

    /** The notes, or null for a wrong password or a damaged file. */
    fun open(password: String, sealed: String): List<String>? = try {
        val p = sealed.trim().split(':')
        if (p.size != 4 || p[0] != MAGIC) null else {
            val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key(password, unhex(p[1])), GCMParameterSpec(128, unhex(p[2])))
            val text = String(c.doFinal(unhex(p[3])), Charsets.UTF_8)
            if (!text.startsWith(MAGIC)) null else text.removePrefix(MAGIC).split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        }
    } catch (e: Exception) { null }
}
