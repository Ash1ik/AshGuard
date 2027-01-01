package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.crypto.PinHasher
import com.example.ashguard.core.security.model.PinSecurityRecord
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinVerifierTest {
    private val verifier = PinVerifier()

    @Test
    fun verify_correctPin_returnsTrue() {
        val record = createValidRecord()

        assertTrue(verifier.verify(VALID_PIN, record))
    }

    @Test
    fun verify_incorrectPin_returnsFalse() {
        val record = createValidRecord()

        assertFalse(verifier.verify(INCORRECT_PIN, record))
    }

    @Test
    fun verify_pinWithFewerThanSixDigits_returnsFalse() {
        val record = createValidRecord()

        for (pin in listOf("", "1", "12345")) {
            assertFalse(
                "PIN with ${pin.length} digits should be rejected",
                verifier.verify(pin, record),
            )
        }
    }

    @Test
    fun verify_pinWithMoreThanSixDigits_returnsFalse() {
        val record = createValidRecord()

        for (pin in listOf("1234567", "123456789")) {
            assertFalse(
                "PIN with ${pin.length} digits should be rejected",
                verifier.verify(pin, record),
            )
        }
    }

    @Test
    fun verify_pinWithNonNumericCharacters_returnsFalse() {
        val record = createValidRecord()

        for (pin in listOf("12345a", "12a456", "12 456")) {
            assertFalse(
                "PIN containing non-numeric characters should be rejected",
                verifier.verify(pin, record),
            )
        }
    }

    @Test
    fun verify_pinWithSpecialCharacters_returnsFalse() {
        val record = createValidRecord()

        for (pin in listOf("12345!", "!@#$%^")) {
            assertFalse(
                "PIN containing special characters should be rejected",
                verifier.verify(pin, record),
            )
        }
    }

    @Test
    fun verify_differentSaltAgainstOriginalHash_returnsFalse() {
        val originalRecord = createValidRecord()
        val differentSalt = ByteArray(VALID_SALT_LENGTH) { index ->
            (0x80 + index).toByte()
        }
        val recordWithDifferentSalt = originalRecord.copy(salt = differentSalt)

        assertFalse(verifier.verify(VALID_PIN, recordWithDifferentSalt))
    }

    @Test
    fun verify_differentIterationCountAgainstOriginalHash_returnsFalse() {
        val originalRecord = createValidRecord()
        val recordWithDifferentIterationCount = originalRecord.copy(
            iterationCount = DIFFERENT_ITERATION_COUNT,
        )

        assertFalse(verifier.verify(VALID_PIN, recordWithDifferentIterationCount))
    }

    @Test
    fun verify_modifiedStoredHash_returnsFalse() {
        val originalRecord = createValidRecord()
        val modifiedHash = originalRecord.derivedPinHash.copyOf()
        modifiedHash[modifiedHash.lastIndex] =
            (modifiedHash[modifiedHash.lastIndex].toInt() xor 0x01).toByte()
        val recordWithModifiedHash = originalRecord.copy(derivedPinHash = modifiedHash)

        assertFalse(verifier.verify(VALID_PIN, recordWithModifiedHash))
    }

    private fun createValidRecord(): PinSecurityRecord {
        val salt = ByteArray(VALID_SALT_LENGTH) { index -> (index + 1).toByte() }
        val hasher = PinHasher(iterationCount = TEST_ITERATION_COUNT)
        val derivedPinHash = hasher.hash(VALID_PIN, salt)

        return PinSecurityRecord(
            salt = salt,
            derivedPinHash = derivedPinHash,
            hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            iterationCount = TEST_ITERATION_COUNT,
            formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
        )
    }

    private companion object {
        const val VALID_PIN = "246810"
        const val INCORRECT_PIN = "135790"
        const val TEST_ITERATION_COUNT = 2_000
        const val DIFFERENT_ITERATION_COUNT = 4_000
        const val VALID_SALT_LENGTH = 16
    }
}
