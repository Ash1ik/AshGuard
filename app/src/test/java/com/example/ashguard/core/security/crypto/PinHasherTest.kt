package com.example.ashguard.core.security.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class PinHasherTest {
    private val pin = "246810"
    private val saltGenerator = SaltGenerator()

    @Test
    fun hash_returnsExactly32Bytes() {
        val hash = PinHasher().hash(pin, saltGenerator.generate())

        assertEquals(32, hash.size)
        assertEquals(PinHasher.HASH_LENGTH_BYTES, hash.size)
    }

    @Test
    fun hash_samePinAndSaltWithSameParametersProducesSameHash() {
        val salt = saltGenerator.generate()

        val firstHash = PinHasher().hash(pin, salt)
        val secondHash = PinHasher().hash(pin, salt)

        assertArrayEquals(firstHash, secondHash)
    }

    @Test
    fun hash_differentPinsWithSameSaltProduceDifferentHashes() {
        val salt = saltGenerator.generate()
        val hasher = PinHasher()

        val firstHash = hasher.hash("246810", salt)
        val secondHash = hasher.hash("135790", salt)

        assertFalse(firstHash.contentEquals(secondHash))
    }

    @Test
    fun hash_samePinWithDifferentSaltsProducesDifferentHashes() {
        val firstSalt = saltGenerator.generate()
        val secondSalt = saltGenerator.generate()
        assertFalse(firstSalt.contentEquals(secondSalt))

        val hasher = PinHasher()
        val firstHash = hasher.hash(pin, firstSalt)
        val secondHash = hasher.hash(pin, secondSalt)

        assertFalse(firstHash.contentEquals(secondHash))
    }

    @Test
    fun hash_rejectsInvalidPin() {
        val hasher = PinHasher()
        val salt = saltGenerator.generate()
        val invalidPins = listOf(
            "",
            "12345",
            "1234567",
            "12345a",
            "12 456",
            "１２３４５６",
        )

        invalidPins.forEach { invalidPin ->
            assertThrows(IllegalArgumentException::class.java) {
                hasher.hash(invalidPin, salt)
            }
        }
    }

    @Test
    fun hash_rejectsInvalidSaltLength() {
        val hasher = PinHasher()
        val invalidSaltLengths = listOf(0, 15, 17)

        invalidSaltLengths.forEach { length ->
            assertThrows(IllegalArgumentException::class.java) {
                hasher.hash(pin, ByteArray(length))
            }
        }
    }

    @Test
    fun hash_supportsConfigurableIterationCount() {
        assertEquals(600_000, PinHasher.DEFAULT_ITERATION_COUNT)

        val salt = saltGenerator.generate()
        val fastHash = PinHasher(iterationCount = 1_000).hash(pin, salt)
        val slowerHash = PinHasher(iterationCount = 2_000).hash(pin, salt)

        assertFalse(fastHash.contentEquals(slowerHash))
    }
}
