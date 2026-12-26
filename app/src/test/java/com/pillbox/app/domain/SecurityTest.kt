package com.pillbox.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {

    @Test
    fun pinHashVerifiesCorrectPinAndRejectsWrongPin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertTrue(PinHasher.verify("1234", salt, hash))
        assertFalse(PinHasher.verify("4321", salt, hash))
        assertFalse(PinHasher.verify("1234", "different-salt", hash))
    }

    @Test
    fun differentSaltsProduceDifferentHashes() {
        val saltA = PinHasher.newSalt()
        val saltB = PinHasher.newSalt()
        assertNotEquals(saltA, saltB)
        assertNotEquals(PinHasher.hash("1234", saltA), PinHasher.hash("1234", saltB))
    }

    @Test
    fun backupRoundTripRestoresPlaintext() {
        val plaintext = """{"profiles":[{"name":"Hadi"}],"note":"medication data"}"""
        val encrypted = BackupCrypto.encrypt(plaintext, "correct horse")
        assertFalse(encrypted.contains("Hadi"))
        assertEquals(plaintext, BackupCrypto.decrypt(encrypted, "correct horse"))
    }

    @Test
    fun backupRejectsWrongPassphrase() {
        val encrypted = BackupCrypto.encrypt("secret", "passphrase-one")
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.decrypt(encrypted, "passphrase-two")
        }
    }

    @Test
    fun backupRejectsShortPassphraseAndTamperedData() {
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.encrypt("secret", "abc")
        }
        val encrypted = BackupCrypto.encrypt("secret", "passphrase")
        val tampered = encrypted.replace("\"version\":1", "\"version\":99")
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.decrypt(tampered, "passphrase")
        }
        assertThrows(BackupCryptoException::class.java) {
            BackupCrypto.decrypt("not-json", "passphrase")
        }
    }
}
