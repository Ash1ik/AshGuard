package com.example.ashguard.core.security.storage

import com.example.ashguard.core.security.model.PinSecurityRecord
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityRecordCodecTest {

    @Test
    fun encodeAndDecode_validRecord_succeeds() {
        val original = createValidRecord()

        val encoded = PinSecurityRecordCodec.encode(original)
        val decoded = PinSecurityRecordCodec.decode(encoded)

        assertTrue(encoded.isNotEmpty())
        assertEquals(original.formatVersion, decoded.formatVersion)
        assertEquals(original.hashAlgorithm, decoded.hashAlgorithm)
        assertEquals(original.iterationCount, decoded.iterationCount)
        assertArrayEquals(original.salt, decoded.salt)
        assertArrayEquals(original.derivedPinHash, decoded.derivedPinHash)
    }

    @Test
    fun decode_decodedRecord_equalsOriginal() {
        val original = createValidRecord()

        val encoded = PinSecurityRecordCodec.encode(original)
        val decoded = PinSecurityRecordCodec.decode(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun decode_invalidMagicIdentifier_throwsPinRecordFormatException() {
        val malformed = encodeRaw(magic = 0x42414421)

        assertThrows(PinRecordFormatException::class.java) {
            PinSecurityRecordCodec.decode(malformed)
        }
    }

    @Test
    fun decode_unsupportedFormatVersion_throwsPinRecordFormatException() {
        for (formatVersion in listOf(0, PinSecurityRecord.CURRENT_FORMAT_VERSION + 1)) {
            val malformed = encodeRaw(formatVersion = formatVersion)

            assertThrows(
                "Format version $formatVersion should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.decode(malformed)
            }
        }
    }

    @Test
    fun decode_invalidIterationCount_throwsPinRecordFormatException() {
        for (iterationCount in listOf(-1, 0, MAX_VALID_ITERATION_COUNT + 1)) {
            val malformed = encodeRaw(iterationCount = iterationCount)

            assertThrows(
                "Iteration count $iterationCount should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.decode(malformed)
            }
        }
    }

    @Test
    fun decode_invalidAlgorithmLength_throwsPinRecordFormatException() {
        for (algorithmLength in listOf(-1, 0, MAX_ALGORITHM_LENGTH + 1)) {
            val malformed = encodeRaw(algorithmLengthOverride = algorithmLength)

            assertThrows(
                "Algorithm length $algorithmLength should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.decode(malformed)
            }
        }
    }

    @Test
    fun decode_unsupportedHashAlgorithm_throwsPinRecordFormatException() {
        val malformed = encodeRaw(hashAlgorithm = "PBKDF2WithHmacSHA1")

        assertThrows(PinRecordFormatException::class.java) {
            PinSecurityRecordCodec.decode(malformed)
        }
    }

    @Test
    fun decode_invalidSaltLength_throwsPinRecordFormatException() {
        for (saltLength in listOf(-1, 0, VALID_SALT_LENGTH - 1, VALID_SALT_LENGTH + 1)) {
            val malformed = encodeRaw(saltLengthOverride = saltLength)

            assertThrows(
                "Salt length $saltLength should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.decode(malformed)
            }
        }
    }

    @Test
    fun decode_invalidDerivedPinHashLength_throwsPinRecordFormatException() {
        for (hashLength in listOf(-1, 0, VALID_HASH_LENGTH - 1, VALID_HASH_LENGTH + 1)) {
            val malformed = encodeRaw(hashLengthOverride = hashLength)

            assertThrows(
                "Derived PIN hash length $hashLength should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.decode(malformed)
            }
        }
    }

    @Test
    fun decode_truncatedByteArray_throwsPinRecordFormatException() {
        val complete = encodeRaw()

        for (truncatedLength in 1 until complete.size) {
            val truncated = complete.copyOf(truncatedLength)

            assertThrows(
                "Record truncated to $truncatedLength bytes should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.decode(truncated)
            }
        }
    }

    @Test
    fun decode_unexpectedTrailingBytes_throwsPinRecordFormatException() {
        val malformed = encodeRaw(trailingBytes = byteArrayOf(0x01))

        assertThrows(PinRecordFormatException::class.java) {
            PinSecurityRecordCodec.decode(malformed)
        }
    }

    @Test
    fun decode_emptyByteArray_throwsPinRecordFormatException() {
        assertThrows(PinRecordFormatException::class.java) {
            PinSecurityRecordCodec.decode(byteArrayOf())
        }
    }

    @Test
    fun encode_unsupportedFormatVersion_throwsPinRecordFormatException() {
        val invalidRecord = createValidRecord().copy(
            formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION + 1,
        )

        assertThrows(PinRecordFormatException::class.java) {
            PinSecurityRecordCodec.encode(invalidRecord)
        }
    }

    @Test
    fun encode_invalidIterationCount_throwsPinRecordFormatException() {
        for (iterationCount in listOf(0, MAX_VALID_ITERATION_COUNT + 1)) {
            val invalidRecord = createValidRecord().copy(
                iterationCount = iterationCount,
            )

            assertThrows(
                "Iteration count $iterationCount should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.encode(invalidRecord)
            }
        }
    }

    @Test
    fun encode_unsupportedHashAlgorithm_throwsPinRecordFormatException() {
        val invalidRecord = createValidRecord().copy(
            hashAlgorithm = "PBKDF2WithHmacSHA1",
        )

        assertThrows(PinRecordFormatException::class.java) {
            PinSecurityRecordCodec.encode(invalidRecord)
        }
    }

    @Test
    fun encode_invalidSaltLength_throwsPinRecordFormatException() {
        for (saltLength in listOf(0, VALID_SALT_LENGTH - 1, VALID_SALT_LENGTH + 1)) {
            val invalidRecord = createValidRecord().copy(
                salt = ByteArray(saltLength),
            )

            assertThrows(
                "Salt length $saltLength should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.encode(invalidRecord)
            }
        }
    }

    @Test
    fun encode_invalidDerivedPinHashLength_throwsPinRecordFormatException() {
        for (hashLength in listOf(0, VALID_HASH_LENGTH - 1, VALID_HASH_LENGTH + 1)) {
            val invalidRecord = createValidRecord().copy(
                derivedPinHash = ByteArray(hashLength),
            )

            assertThrows(
                "Derived PIN hash length $hashLength should be rejected",
                PinRecordFormatException::class.java,
            ) {
                PinSecurityRecordCodec.encode(invalidRecord)
            }
        }
    }

    private fun createValidRecord(): PinSecurityRecord =
        PinSecurityRecord(
            salt = createSalt(),
            derivedPinHash = createHash(),
            hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            iterationCount = VALID_ITERATION_COUNT,
            formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
        )

    private fun createSalt(): ByteArray = ByteArray(VALID_SALT_LENGTH) { index ->
        (index + 1).toByte()
    }

    private fun createHash(): ByteArray = ByteArray(VALID_HASH_LENGTH) { index ->
        (0xA0 + index).toByte()
    }

    private fun encodeRaw(
        magic: Int = VALID_MAGIC,
        formatVersion: Int = PinSecurityRecord.CURRENT_FORMAT_VERSION,
        iterationCount: Int = VALID_ITERATION_COUNT,
        hashAlgorithm: String = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
        algorithmLengthOverride: Int? = null,
        salt: ByteArray = createSalt(),
        saltLengthOverride: Int? = null,
        derivedPinHash: ByteArray = createHash(),
        hashLengthOverride: Int? = null,
        trailingBytes: ByteArray = byteArrayOf(),
    ): ByteArray {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { out ->
            out.writeInt(magic)
            out.writeInt(formatVersion)
            out.writeInt(iterationCount)

            val algorithmBytes = hashAlgorithm.toByteArray(Charsets.UTF_8)
            out.writeInt(algorithmLengthOverride ?: algorithmBytes.size)
            out.write(algorithmBytes)

            out.writeInt(saltLengthOverride ?: salt.size)
            out.write(salt)

            out.writeInt(hashLengthOverride ?: derivedPinHash.size)
            out.write(derivedPinHash)

            out.write(trailingBytes)
        }
        return output.toByteArray()
    }

    private companion object {
        const val VALID_MAGIC = 0x41475052
        const val VALID_ITERATION_COUNT = 600_000
        const val MAX_VALID_ITERATION_COUNT = 1_000_000
        const val MAX_ALGORITHM_LENGTH = 64
        const val VALID_SALT_LENGTH = 16
        const val VALID_HASH_LENGTH = 32
    }
}
