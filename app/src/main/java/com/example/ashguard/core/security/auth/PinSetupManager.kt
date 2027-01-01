package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.crypto.PinHasher
import com.example.ashguard.core.security.crypto.SaltGenerator
import com.example.ashguard.core.security.model.PinSecurityRecord
import com.example.ashguard.core.security.storage.PinAlreadySetException
import com.example.ashguard.core.security.storage.PinRecordStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PinSetupManager(
    private val saltGenerator: SaltGenerator,
    private val pinHasher: PinHasher,
    private val pinRecordStore: PinRecordStore,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    suspend fun setupPin(pin: String) {

        // Step 0: Refuse to replace an existing PIN
        if (pinRecordStore.hasPinSecurityRecord()) {
            throw PinAlreadySetException()
        }

        withContext(workDispatcher) {
            // Step 1: Generate a new random salt
            val salt = saltGenerator.generate()

            var derivedPinHash: ByteArray? = null
            try {
                // Step 2: Derive PIN hash
                derivedPinHash = pinHasher.hash(
                    pin = pin,
                    salt = salt
                )

                // Step 3: Create security record
                val record = PinSecurityRecord(
                    salt = salt,
                    derivedPinHash = derivedPinHash,
                    hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
                    iterationCount = pinHasher.iterationCount
                )

                // Step 4: Store encrypted record
                pinRecordStore.savePinSecurityRecord(record)
            } finally {
                derivedPinHash?.fill(0)
            }
        }
    }
}
