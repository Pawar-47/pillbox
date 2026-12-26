package com.pillbox.app.domain

import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoException(message: String) : Exception(message)

/**
 * Passphrase-based authenticated encryption (AES-256-GCM, PBKDF2-HMAC-SHA256) for local backup files.
 * The passphrase never leaves the device and is never stored. Because the key is derived only from
 * the passphrase and a random salt, the encrypted file can be restored on a new phone.
 */
object BackupCrypto {
    private const val FORMAT = "pillbox-backup"
    private const val VERSION = 1
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encrypt(plaintext: String, passphrase: String): String {
        if (passphrase.length < 4) throw BackupCryptoException("Use a passphrase of at least 4 characters")
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(passphrase, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val envelope = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("kdf", "PBKDF2WithHmacSHA256")
            .put("iterations", ITERATIONS)
            .put("salt", encode(salt))
            .put("iv", encode(iv))
            .put("ciphertext", encode(ciphertext))
        return envelope.toString()
    }

    fun decrypt(envelopeText: String, passphrase: String): String {
        val envelope = try {
            JSONObject(envelopeText)
        } catch (_: Exception) {
            throw BackupCryptoException("This file is not a Pillbox backup")
        }
        if (envelope.optString("format") != FORMAT) {
            throw BackupCryptoException("This file is not a Pillbox backup")
        }
        if (envelope.optInt("version", 0) != VERSION) {
            throw BackupCryptoException("This backup was created by an unsupported Pillbox version")
        }
        return try {
            val salt = decode(envelope.getString("salt"))
            val iv = decode(envelope.getString("iv"))
            val ciphertext = decode(envelope.getString("ciphertext"))
            val iterations = envelope.optInt("iterations", ITERATIONS).coerceAtLeast(1)
            val key = deriveKey(passphrase, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: BackupCryptoException) {
            throw BackupCryptoException("Could not read this backup")
        } catch (_: Exception) {
            throw BackupCryptoException("Incorrect passphrase or damaged backup file")
        }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun encode(bytes: ByteArray): String =
        Base64.getEncoder().withoutPadding().encodeToString(bytes)

    private fun decode(value: String): ByteArray =
        Base64.getDecoder().decode(value)
}
