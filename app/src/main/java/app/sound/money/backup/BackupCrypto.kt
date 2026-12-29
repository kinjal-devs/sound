package app.sound.money.backup

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM backup envelope. The key never leaves Android Keystore.
 * Backups are restorable only on this app installation unless the user
 * separately implements a secure key-export workflow.
 */
object BackupCrypto {
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "sound.backup.aes.v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val magic = byteArrayOf(0x53, 0x4E, 0x44, 0x42, 0x01)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        require(plain.isNotEmpty())
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return magic + cipher.iv + cipher.doFinal(plain)
    }

    fun decrypt(envelope: ByteArray): ByteArray {
        require(envelope.size > magic.size + 12 + 16) { "Backup is incomplete" }
        require(envelope.copyOfRange(0, magic.size).contentEquals(magic)) { "Unknown backup format" }
        val ivStart = magic.size
        val iv = envelope.copyOfRange(ivStart, ivStart + 12)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(envelope.copyOfRange(ivStart + 12, envelope.size))
    }
}
