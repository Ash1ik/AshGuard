package com.example.ashguard.core.security.storage

import com.example.ashguard.core.security.model.PinSecurityRecord
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException

object PinSecurityRecordCodec {

    private const val MAGIC_IDENTIFIER = 0x41475052
    private const val MAX_ALGORITHM_LENGTH = 64
    private const val SALT_LENGTH = 16
    private const val HASH_LENGTH = 32

    private fun validateRecord(
        record: PinSecurityRecord,
        saltLength: Int,
        derivedPinHashLength: Int,
    ) {

        if (record.formatVersion != PinSecurityRecord.CURRENT_FORMAT_VERSION) {
            throw PinRecordFormatException(
                "Unsupported PIN record format version."
            )
        }

        if (record.iterationCount !in 1..1_000_000) {
            throw PinRecordFormatException(
                "Invalid PBKDF2 iteration count."
            )
        }

        if (record.hashAlgorithm != PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256) {
            throw PinRecordFormatException(
                "Unsupported hash algorithm."
            )
        }

        if (saltLength != SALT_LENGTH) {
            throw PinRecordFormatException(
                "Invalid salt length."
            )
        }

        if (derivedPinHashLength != HASH_LENGTH) {
            throw PinRecordFormatException(
                "Invalid derived PIN hash length."
            )
        }
    }
    fun encode(record: PinSecurityRecord): ByteArray {

        val salt = record.salt
        val derivedPinHash = record.derivedPinHash
        try {
            validateRecord(record, salt.size, derivedPinHash.size)

            val outputStream = ByteArrayOutputStream()
            val dataOutputStream = DataOutputStream(outputStream)

            // Magic identifier
            dataOutputStream.writeInt(MAGIC_IDENTIFIER)

            // Format version
            dataOutputStream.writeInt(record.formatVersion)

            // PBKDF2 iteration count
            dataOutputStream.writeInt(record.iterationCount)

            // Hash algorithm
            val algorithmBytes = record.hashAlgorithm.toByteArray(Charsets.UTF_8)

            dataOutputStream.writeInt(algorithmBytes.size)
            dataOutputStream.write(algorithmBytes)

            // Salt
            dataOutputStream.writeInt(salt.size)
            dataOutputStream.write(salt)

            // Derived PIN Hash
            dataOutputStream.writeInt(derivedPinHash.size)
            dataOutputStream.write(derivedPinHash)

            dataOutputStream.flush()

            return outputStream.toByteArray()
        } finally {
            salt.fill(0)
            derivedPinHash.fill(0)
        }
    }

    fun decode(bytes: ByteArray): PinSecurityRecord {
        var salt: ByteArray? = null
        var derivedPinHash: ByteArray? = null
        try {
            val inputStream = ByteArrayInputStream(bytes)
            val dataInputStream = DataInputStream(inputStream)

            // Magic Identifier
            val magic = dataInputStream.readInt()

            if (magic != MAGIC_IDENTIFIER) {
                throw PinRecordFormatException(
                    "Invalid PIN security record."
                )
            }

            // Format Version
            val formatVersion = dataInputStream.readInt()

            if (formatVersion != PinSecurityRecord.CURRENT_FORMAT_VERSION) {
                throw PinRecordFormatException(
                    "Unsupported PIN record format version."
                )
            }

            // Iteration Count
            val iterationCount = dataInputStream.readInt()

            if (iterationCount !in 1..1_000_000) {
                throw PinRecordFormatException(
                    "Invalid PBKDF2 iteration count."
                )
            }

            // Algorithm Length
            val algorithmLength = dataInputStream.readInt()

            if (algorithmLength !in 1..MAX_ALGORITHM_LENGTH) {
                throw PinRecordFormatException(
                    "Invalid hash algorithm length."
                )
            }

            // Algorithm Bytes
            val algorithmBytes = ByteArray(algorithmLength)
            dataInputStream.readFully(algorithmBytes)

            val hashAlgorithm = String(algorithmBytes, Charsets.UTF_8)

            if (hashAlgorithm != PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256) {
                throw PinRecordFormatException(
                    "Unsupported hash algorithm."
                )
            }

            // Salt Length
            val saltLength = dataInputStream.readInt()

            if (saltLength != SALT_LENGTH) {
                throw PinRecordFormatException(
                    "Invalid salt length."
                )
            }

            // Salt Bytes
            val decodedSalt = ByteArray(saltLength)
            salt = decodedSalt
            dataInputStream.readFully(decodedSalt)

            // Hash Length
            val hashLength = dataInputStream.readInt()

            if (hashLength != HASH_LENGTH) {
                throw PinRecordFormatException(
                    "Invalid derived PIN hash length."
                )
            }

            // Hash Bytes
            val decodedHash = ByteArray(hashLength)
            derivedPinHash = decodedHash
            dataInputStream.readFully(decodedHash)

            // Trailing Data Check
            if (dataInputStream.available() != 0) {
                throw PinRecordFormatException(
                    "Unexpected trailing data in PIN security record."
                )
            }

            return PinSecurityRecord(
                salt = decodedSalt,
                derivedPinHash = decodedHash,
                hashAlgorithm = hashAlgorithm,
                iterationCount = iterationCount,
                formatVersion = formatVersion
            )

        } catch (exception: PinRecordFormatException) {
            throw exception

        } catch (exception: EOFException) {
            throw PinRecordFormatException(
                "Truncated PIN security record.",
                exception
            )

        } catch (exception: Exception) {
            throw PinRecordFormatException(
                "Failed to decode PIN security record.",
                exception
            )
        } finally {
            salt?.fill(0)
            derivedPinHash?.fill(0)
        }
    }

}