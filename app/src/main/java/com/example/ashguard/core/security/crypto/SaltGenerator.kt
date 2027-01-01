package com.example.ashguard.core.security.crypto

import java.security.SecureRandom

/**
 * Generates cryptographically secure random salts for PIN hashing.
 *
 * Call [generate] once for every new PIN setup and store the returned salt alongside the PIN
 * hash. During PIN verification, reuse the previously stored salt instead of generating a new one.
 */
class SaltGenerator(
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    fun generate(): ByteArray {
        val salt = ByteArray(SALT_SIZE_BYTES)
        secureRandom.nextBytes(salt)
        return salt
    }

    companion object {
        /** Salt length in bytes: 16 bytes (128 bits). */
        const val SALT_SIZE_BYTES = 16
    }
}
