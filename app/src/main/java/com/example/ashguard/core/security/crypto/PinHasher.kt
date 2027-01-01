package com.example.ashguard.core.security.crypto

import java.security.NoSuchAlgorithmException
import java.security.spec.InvalidKeySpecException
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Derives a 256-bit PIN hash using PBKDF2-HMAC-SHA256.
 *
 * This component only derives hashes. [SaltGenerator] generates salts, and callers are responsible
 * for storing the salt and derived hash; this class never generates or stores either value.
 *
 * Zeroization is best-effort only: Kotlin/Java strings are immutable and JVM garbage collection can
 * leave copies in memory. Clearing temporary buffers reduces exposure but cannot guarantee erasure.
 */
class PinHasher(
    val iterationCount: Int = DEFAULT_ITERATION_COUNT,
) {
    init {
        require(iterationCount > 0) { "Iteration count must be positive." }
    }

    fun hash(pin: String, salt: ByteArray): ByteArray {
        require(pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }) {
            "PIN must contain exactly $PIN_LENGTH numeric digits."
        }
        require(salt.size == SaltGenerator.SALT_SIZE_BYTES) {
            "Salt must be exactly ${SaltGenerator.SALT_SIZE_BYTES} bytes."
        }

        val pinChars = pin.toCharArray()
        val keySpec = PBEKeySpec(pinChars, salt, iterationCount, KEY_LENGTH_BITS)
        try {
            val keyFactory = SecretKeyFactory.getInstance(ALGORITHM)
            return keyFactory.generateSecret(keySpec).encoded
        } catch (e: NoSuchAlgorithmException) {
            throw IllegalStateException("Required PBKDF2 algorithm is unavailable.", e)
        } catch (e: InvalidKeySpecException) {
            throw IllegalStateException("Unable to derive PIN hash.", e)
        } finally {
            keySpec.clearPassword()
            pinChars.fill('\u0000')
        }
    }

    companion object {
        const val DEFAULT_ITERATION_COUNT = 600_000
        const val HASH_LENGTH_BYTES = 32

        private const val KEY_LENGTH_BITS = HASH_LENGTH_BYTES * 8
        private const val PIN_LENGTH = 6
        private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    }
}
