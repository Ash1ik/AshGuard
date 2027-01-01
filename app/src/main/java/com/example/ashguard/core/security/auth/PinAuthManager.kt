package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.storage.PinRecordStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Coordinates PIN verification, attempt policy, and persistence.
 *
 * Security-storage and cryptographic failures are represented by
 * [com.example.ashguard.core.security.PinSecurityException] subclasses and propagate unchanged;
 * they are never converted into [PinAuthResult.InvalidPin] or [PinAuthResult.PinNotSet].
 */
class PinAuthManager(
    private val pinRecordStore: PinRecordStore,
    private val pinVerifier: PinVerifier,
    private val pinAttemptLimiter: PinAttemptLimiter,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    suspend fun verifyPin(enteredPin: String): PinAuthResult =
        verificationMutex.withLock {
            // Step 1: Check lockout
            val status = pinAttemptLimiter.getStatus()
            if (status.isLockedOut) {
                return@withLock PinAuthResult.LockedOut(
                    remainingLockoutMillis = status.remainingLockoutMillis
                )
            }

            // Step 2: Retrieve stored PIN record and verify on a background dispatcher
            val isCorrect = withContext(workDispatcher) {
                val record = pinRecordStore.getPinSecurityRecord()
                    ?: return@withContext null
                pinVerifier.verify(
                    enteredPin = enteredPin,
                    record = record
                )
            }

            if (isCorrect == null) {
                return@withLock PinAuthResult.PinNotSet
            }

            // Step 3: Handle result
            if (isCorrect) {
                pinAttemptLimiter.recordSuccessfulAttempt()
                PinAuthResult.Success
            } else {
                val failedStatus = pinAttemptLimiter.recordFailedAttempt()
                if (failedStatus.isLockedOut) {
                    PinAuthResult.LockedOut(
                        remainingLockoutMillis = failedStatus.remainingLockoutMillis
                    )
                } else {
                    PinAuthResult.InvalidPin(
                        remainingAttempts = failedStatus.remainingAttempts
                    )
                }
            }
        }

    private companion object {
        // Process-wide to protect the complete check -> verify -> persist sequence even if the
        // manager is accidentally instantiated more than once in the same process.
        val verificationMutex = Mutex()
    }
}
