package com.example.ashguard.core.security.model

/**
 * Immutable PIN security record.
 *
 * The salt and derived hash are defensively copied on construction and on every access so callers
 * cannot mutate the values held by this instance.
 */
class PinSecurityRecord(
    salt: ByteArray,
    derivedPinHash: ByteArray,
    val hashAlgorithm: String,
    val iterationCount: Int,
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
) {
    private val saltBytes: ByteArray = salt.copyOf()
    private val derivedPinHashBytes: ByteArray = derivedPinHash.copyOf()

    val salt: ByteArray
        get() = saltBytes.copyOf()

    val derivedPinHash: ByteArray
        get() = derivedPinHashBytes.copyOf()

    fun copy(
        salt: ByteArray = saltBytes,
        derivedPinHash: ByteArray = derivedPinHashBytes,
        hashAlgorithm: String = this.hashAlgorithm,
        iterationCount: Int = this.iterationCount,
        formatVersion: Int = this.formatVersion,
    ): PinSecurityRecord = PinSecurityRecord(
        salt = salt,
        derivedPinHash = derivedPinHash,
        hashAlgorithm = hashAlgorithm,
        iterationCount = iterationCount,
        formatVersion = formatVersion,
    )

    operator fun component1(): ByteArray = salt
    operator fun component2(): ByteArray = derivedPinHash
    operator fun component3(): String = hashAlgorithm
    operator fun component4(): Int = iterationCount
    operator fun component5(): Int = formatVersion

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PinSecurityRecord

        if (iterationCount != other.iterationCount) return false
        if (formatVersion != other.formatVersion) return false
        if (!saltBytes.contentEquals(other.saltBytes)) return false
        if (!derivedPinHashBytes.contentEquals(other.derivedPinHashBytes)) return false
        if (hashAlgorithm != other.hashAlgorithm) return false

        return true
    }

    override fun hashCode(): Int {
        var result = iterationCount
        result = 31 * result + formatVersion
        result = 31 * result + saltBytes.contentHashCode()
        result = 31 * result + derivedPinHashBytes.contentHashCode()
        result = 31 * result + hashAlgorithm.hashCode()
        return result
    }

    override fun toString(): String {
        return "PinSecurityRecord(" +
            "formatVersion=$formatVersion, " +
            "hashAlgorithm=$hashAlgorithm, " +
            "iterationCount=$iterationCount, " +
            "salt=<redacted>, " +
            "derivedPinHash=<redacted>" +
            ")"
    }

    companion object {
        const val CURRENT_FORMAT_VERSION = 1

        const val HASH_ALGORITHM_PBKDF2_HMAC_SHA256 =
            "PBKDF2WithHmacSHA256"
    }
}
