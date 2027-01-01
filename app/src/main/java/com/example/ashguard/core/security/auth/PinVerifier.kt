package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.crypto.PinHasher
import com.example.ashguard.core.security.model.PinSecurityRecord
import java.security.MessageDigest

class PinVerifier {

    fun verify(
        enteredPin: String,
        record: PinSecurityRecord
    ): Boolean {

        // Validate entered PIN
        if (enteredPin.length != 6 || !enteredPin.all { it in '0'..'9' }) {
            return false
        }

        // Use the original hashing parameters
        val pinHasher = PinHasher(
            iterationCount = record.iterationCount
        )

        val salt = record.salt
        val storedHash = record.derivedPinHash
        var calculatedHash: ByteArray? = null
        try {
            // Derive hash from entered PIN and stored salt
            calculatedHash = pinHasher.hash(
                pin = enteredPin,
                salt = salt
            )

            // Constant-time comparison
            return MessageDigest.isEqual(
                calculatedHash,
                storedHash
            )
        } finally {
            salt.fill(0)
            storedHash.fill(0)
            calculatedHash?.fill(0)
        }
    }
}
