package app.sound.money.backup

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Portable authenticated backup encryption. A user passphrase derives a fresh
 * AES-256 key for each backup; no secret is stored by SOUND.
 */
object BackupCrypto {
    private val magic = byteArrayOf(0x53, 0x4E, 0x44, 0x42, 0x02)
    private const val ITERATIONS = 310_000
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12

    private fun derive(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        require(passphrase.size >= 8) { "Use a backup passphrase with at least 8 characters" }
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, 256)
        return try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(key, "AES")
        } finally {
            spec.clearPassword()
            passphrase.fill('\u0000')
        }
    }

    fun encrypt(plain: ByteArray, passphrase: String): ByteArray {
        require(plain.isNotEmpty())
        val random = SecureRandom()
        val salt = ByteArray(SALT_SIZE).also(random::nextBytes)
        val iv = ByteArray(IV_SIZE).also(random::nextBytes)
        val key = derive(passphrase.toCharArray(), salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return magic + salt + iv + cipher.doFinal(plain)
    }

    fun decrypt(envelope: ByteArray, passphrase: String): ByteArray {
        require(envelope.size > magic.size + SALT_SIZE + IV_SIZE + 16) { "Backup is incomplete" }
        require(envelope.copyOfRange(0, magic.size).contentEquals(magic)) { "Unknown backup format" }
        var offset = magic.size
        val salt = envelope.copyOfRange(offset, offset + SALT_SIZE)
        offset += SALT_SIZE
        val iv = envelope.copyOfRange(offset, offset + IV_SIZE)
        offset += IV_SIZE
        val key = derive(passphrase.toCharArray(), salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(envelope.copyOfRange(offset, envelope.size))
    }
}
