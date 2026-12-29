package app.sound.money.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {
    @Test fun encryptedBackupRoundTripsWithSamePassphrase() {
        val original = """{"format":"sound-backup","version":1,"wallets":[]}""".toByteArray()
        val encrypted = BackupCrypto.encrypt(original, "correct horse battery")
        assertArrayEquals(original, BackupCrypto.decrypt(encrypted, "correct horse battery"))
    }

    @Test fun wrongPassphraseIsRejected() {
        val encrypted = BackupCrypto.encrypt("private ledger".toByteArray(), "correct horse battery")
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(encrypted, "different passphrase")
        }
    }

    @Test fun corruptedEnvelopeIsRejected() {
        val encrypted = BackupCrypto.encrypt("private ledger".toByteArray(), "correct horse battery")
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(encrypted, "correct horse battery")
        }
    }
}
