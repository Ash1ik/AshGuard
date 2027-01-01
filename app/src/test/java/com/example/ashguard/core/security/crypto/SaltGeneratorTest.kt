package com.example.ashguard.core.security.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SaltGeneratorTest {
    @Test
    fun generate_returnsExactlySixteenBytes() {
        val salt = SaltGenerator().generate()

        assertEquals(SaltGenerator.SALT_SIZE_BYTES, salt.size)
        assertEquals(16, salt.size)
    }

    @Test
    fun generate_returnsByteArray() {
        val salt: ByteArray = SaltGenerator().generate()

        assertEquals(ByteArray::class.java, salt.javaClass)
    }

    @Test
    fun generate_consecutiveSaltsAreDifferent() {
        val generator = SaltGenerator()

        val firstSalt = generator.generate()
        val secondSalt = generator.generate()

        // A 128-bit collision is theoretically possible, so this checks expected behavior
        // rather than providing a mathematical guarantee.
        assertFalse(firstSalt.contentEquals(secondSalt))
    }

    @Test
    fun generate_doesNotRequireUiOrAndroidContext() {
        // This local JVM unit test has no Android runtime, Context, Activity or Compose UI.
        val salt = SaltGenerator().generate()

        assertEquals(SaltGenerator.SALT_SIZE_BYTES, salt.size)
    }
}
