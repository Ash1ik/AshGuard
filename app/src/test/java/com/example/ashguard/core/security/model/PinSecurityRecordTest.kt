package com.example.ashguard.core.security.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityRecordTest {

    @Test
    fun constructor_copiesInputArrays() {
        val saltInput = ByteArray(16) { 1 }
        val hashInput = ByteArray(32) { 2 }

        val record = createRecord(salt = saltInput, hash = hashInput)
        saltInput.fill(9)
        hashInput.fill(8)

        assertArrayEquals(ByteArray(16) { 1 }, record.salt)
        assertArrayEquals(ByteArray(32) { 2 }, record.derivedPinHash)
    }

    @Test
    fun propertyGetters_returnDefensiveCopies() {
        val record = createRecord()
        val salt = record.salt
        val hash = record.derivedPinHash

        salt.fill(0)
        hash.fill(0)

        assertArrayEquals(ByteArray(16) { 1 }, record.salt)
        assertArrayEquals(ByteArray(32) { 2 }, record.derivedPinHash)
        assertNotSame(record.salt, record.salt)
        assertNotSame(record.derivedPinHash, record.derivedPinHash)
    }

    @Test
    fun componentGetters_returnDefensiveCopies() {
        val record = createRecord()
        val (salt, hash) = record

        salt.fill(0)
        hash.fill(0)

        assertArrayEquals(ByteArray(16) { 1 }, record.salt)
        assertArrayEquals(ByteArray(32) { 2 }, record.derivedPinHash)
    }

    @Test
    fun copy_copiesInputArrays() {
        val original = createRecord()
        val copiedSalt = ByteArray(16) { 3 }
        val copiedHash = ByteArray(32) { 4 }

        val copy = original.copy(salt = copiedSalt, derivedPinHash = copiedHash)
        copiedSalt.fill(0)
        copiedHash.fill(0)

        assertArrayEquals(ByteArray(16) { 3 }, copy.salt)
        assertArrayEquals(ByteArray(32) { 4 }, copy.derivedPinHash)
        assertArrayEquals(ByteArray(16) { 1 }, original.salt)
        assertArrayEquals(ByteArray(32) { 2 }, original.derivedPinHash)
    }

    @Test
    fun equalsAndHashCode_compareArrayContentsAndMetadata() {
        val original = createRecord()
        val equal = createRecord()
        val differentSalt = original.copy(salt = ByteArray(16) { 5 })
        val differentHash = original.copy(derivedPinHash = ByteArray(32) { 6 })
        val differentAlgorithm = original.copy(hashAlgorithm = "Other")
        val differentIterations = original.copy(iterationCount = 1_001)
        val differentVersion = original.copy(formatVersion = 2)

        assertEquals(original, equal)
        assertEquals(original.hashCode(), equal.hashCode())
        assertNotEquals(original, differentSalt)
        assertNotEquals(original, differentHash)
        assertNotEquals(original, differentAlgorithm)
        assertNotEquals(original, differentIterations)
        assertNotEquals(original, differentVersion)
    }

    @Test
    fun toString_redactsSensitiveArrays() {
        val record = createRecord()

        val text = record.toString()

        assertTrue(text.contains("salt=<redacted>"))
        assertTrue(text.contains("derivedPinHash=<redacted>"))
        assertFalse(text.contains("[B@"))
    }

    private fun createRecord(
        salt: ByteArray = ByteArray(16) { 1 },
        hash: ByteArray = ByteArray(32) { 2 },
    ) = PinSecurityRecord(
        salt = salt,
        derivedPinHash = hash,
        hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
        iterationCount = 1_000,
        formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
    )
}
