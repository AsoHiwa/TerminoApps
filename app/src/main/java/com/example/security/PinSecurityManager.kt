package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PinHashRecord(
    val hashBase64: String,
    val saltBase64: String,
    val iterations: Int = PinSecurityManager.DEFAULT_ITERATIONS
)

object PinSecurityManager {
    const val DEFAULT_ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    private val secureRandom = SecureRandom()

    fun generateSaltBytes(): ByteArray {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun hashPin(
        pin: String,
        salt: ByteArray = generateSaltBytes(),
        iterations: Int = DEFAULT_ITERATIONS
    ): PinHashRecord {
        require(pin.isNotEmpty()) { "PIN cannot be empty" }
        val derived = deriveKey(pin.toCharArray(), salt, iterations)
        return PinHashRecord(
            hashBase64 = Base64.getEncoder().encodeToString(derived),
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            iterations = iterations
        )
    }

    fun verifyPin(
        candidatePin: String,
        expectedHashBase64: String,
        saltBase64: String,
        iterations: Int = DEFAULT_ITERATIONS
    ): Boolean {
        if (candidatePin.isEmpty() || expectedHashBase64.isBlank() || saltBase64.isBlank()) {
            return false
        }
        return runCatching {
            val salt = Base64.getDecoder().decode(saltBase64)
            val expectedHash = Base64.getDecoder().decode(expectedHashBase64)
            val actualHash = deriveKey(candidatePin.toCharArray(), salt, iterations.coerceAtLeast(10_000))
            MessageDigest.isEqual(actualHash, expectedHash)
        }.getOrDefault(false)
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        val aBytes = a.toByteArray(Charsets.UTF_8)
        val bBytes = b.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(aBytes, bBytes)
    }

    private fun deriveKey(chars: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
