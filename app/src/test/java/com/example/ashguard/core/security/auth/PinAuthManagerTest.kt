package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.FakePinAttemptTimeSource
import com.example.ashguard.core.security.InMemoryPinAttemptStore
import com.example.ashguard.core.security.crypto.KeystoreException
import com.example.ashguard.core.security.crypto.PinRecordCryptoException
import com.example.ashguard.core.security.model.PinSecurityRecord
import com.example.ashguard.core.security.storage.PinRecordFormatException
import com.example.ashguard.core.security.storage.PinRecordStorageException
import com.example.ashguard.core.security.storage.PinRecordStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PinAuthManagerTest {
    private lateinit var pinRecordStore: PinRecordStore
    private lateinit var pinVerifier: PinVerifier
    private lateinit var attemptStore: InMemoryPinAttemptStore
    private lateinit var timeSource: FakePinAttemptTimeSource
    private lateinit var pinAttemptLimiter: PinAttemptLimiter
    private lateinit var authManager: PinAuthManager

    private val testRecord = PinSecurityRecord(
        salt = ByteArray(16) { index -> (index + 1).toByte() },
        derivedPinHash = ByteArray(32) { index -> (0xA0 + index).toByte() },
        hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
        iterationCount = 1_000,
        formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
    )

    @Before
    fun setUp() {
        attemptStore = InMemoryPinAttemptStore()
        timeSource = FakePinAttemptTimeSource(
            elapsedRealtimeMillis = INITIAL_TIME_MILLIS,
            bootSessionId = "boot-1",
        )
        pinRecordStore = mockk()
        pinVerifier = mockk()
        pinAttemptLimiter = PinAttemptLimiter(
            attemptStore = attemptStore,
            timeSource = timeSource,
            maxAttempts = MAX_ATTEMPTS,
            lockoutDurationMillis = LOCKOUT_DURATION_MILLIS,
        )
        authManager = PinAuthManager(
            pinRecordStore = pinRecordStore,
            pinVerifier = pinVerifier,
            pinAttemptLimiter = pinAttemptLimiter,
            workDispatcher = Dispatchers.Unconfined,
        )
    }

    @Test
    fun verifyPin_correctPin_returnsSuccess() {
        stubStoredRecord()
        every { pinVerifier.verify(VALID_PIN, testRecord) } returns true

        val result = runBlocking { authManager.verifyPin(VALID_PIN) }

        assertEquals(PinAuthResult.Success, result)
        coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
        verify(exactly = 1) { pinVerifier.verify(VALID_PIN, testRecord) }
    }

    @Test
    fun verifyPin_successfulVerification_resetsFailedAttempts() {
        stubStoredRecord()
        every { pinVerifier.verify(VALID_PIN, testRecord) } returns false
        val failedResult = runBlocking { authManager.verifyPin(VALID_PIN) }
        assertEquals(PinAuthResult.InvalidPin(MAX_ATTEMPTS - 1), failedResult)
        assertEquals(MAX_ATTEMPTS - 1, getRemainingAttempts())

        every { pinVerifier.verify(VALID_PIN, testRecord) } returns true
        val successfulResult = runBlocking { authManager.verifyPin(VALID_PIN) }

        assertEquals(PinAuthResult.Success, successfulResult)
        assertEquals(MAX_ATTEMPTS, getRemainingAttempts())
    }

    @Test
    fun verifyPin_incorrectPin_returnsInvalidPinWithRemainingAttempts() {
        stubStoredRecord()
        every { pinVerifier.verify(VALID_PIN, testRecord) } returns false

        val result = runBlocking { authManager.verifyPin(VALID_PIN) }

        assertEquals(PinAuthResult.InvalidPin(MAX_ATTEMPTS - 1), result)
        assertEquals(MAX_ATTEMPTS - 1, getRemainingAttempts())
    }

    @Test
    fun verifyPin_reachingMaximumFailedAttempts_returnsLockedOut() {
        stubStoredRecord()
        every { pinVerifier.verify(VALID_PIN, testRecord) } returns false
        runBlocking {
            repeat(MAX_ATTEMPTS - 1) {
                pinAttemptLimiter.recordFailedAttempt()
            }
        }

        val result = runBlocking { authManager.verifyPin(VALID_PIN) }

        assertEquals(PinAuthResult.LockedOut(LOCKOUT_DURATION_MILLIS), result)
        assertTrue(isLockedOut())
        assertEquals(0, getRemainingAttempts())
    }

    @Test
    fun verifyPin_duringLockout_returnsLockedOutWithoutInvokingPinVerifier() {
        runBlocking {
            repeat(MAX_ATTEMPTS) {
                pinAttemptLimiter.recordFailedAttempt()
            }
        }
        timeSource.elapsedRealtimeMillis += 5_000L

        val result = runBlocking { authManager.verifyPin(VALID_PIN) }

        assertEquals(
            PinAuthResult.LockedOut(LOCKOUT_DURATION_MILLIS - 5_000L),
            result,
        )
        coVerify(exactly = 0) { pinRecordStore.getPinSecurityRecord() }
        verify(exactly = 0) { pinVerifier.verify(VALID_PIN, testRecord) }
    }

    @Test
    fun verifyPin_duringLockout_doesNotIncreaseFailedAttempts() {
        runBlocking {
            repeat(MAX_ATTEMPTS) {
                pinAttemptLimiter.recordFailedAttempt()
            }
        }
        timeSource.elapsedRealtimeMillis += 7_000L
        val expectedRemainingLockout = LOCKOUT_DURATION_MILLIS - 7_000L

        repeat(3) {
            val result = runBlocking { authManager.verifyPin(VALID_PIN) }

            assertEquals(
                PinAuthResult.LockedOut(expectedRemainingLockout),
                result,
            )
            assertEquals(0, getRemainingAttempts())
            assertEquals(expectedRemainingLockout, getRemainingLockoutMillis())
        }
        assertTrue(isLockedOut())
    }

    @Test
    fun verifyPin_missingRecord_returnsPinNotSet() {
        coEvery { pinRecordStore.getPinSecurityRecord() } returns null

        val result = runBlocking { authManager.verifyPin(VALID_PIN) }

        assertEquals(PinAuthResult.PinNotSet, result)
        coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
        verify(exactly = 0) { pinVerifier.verify(VALID_PIN, testRecord) }
    }

    @Test
    fun verifyPin_missingRecord_doesNotCountAsFailedAttempt() {
        coEvery { pinRecordStore.getPinSecurityRecord() } returns null

        repeat(MAX_ATTEMPTS + 1) {
            val result = runBlocking { authManager.verifyPin(VALID_PIN) }
            assertEquals(PinAuthResult.PinNotSet, result)
        }

        assertEquals(MAX_ATTEMPTS, getRemainingAttempts())
        assertFalse(isLockedOut())
    }

    @Test
    fun verifyPin_storeException_propagatesWithoutCountingFailedAttempt() {
        val failure = KeystoreException("Unable to retrieve stored PIN record.")
        coEvery { pinRecordStore.getPinSecurityRecord() } throws failure

        val thrown = assertThrows(KeystoreException::class.java) {
            runBlocking { authManager.verifyPin(VALID_PIN) }
        }

        assertSame(failure, thrown)
        verify(exactly = 0) { pinVerifier.verify(VALID_PIN, testRecord) }
        assertEquals(MAX_ATTEMPTS, getRemainingAttempts())
    }

    @Test
    fun verifyPin_cryptoAndStorageFailures_propagateWithoutCountingFailedAttempts() {
        val failures = listOf(
            PinRecordCryptoException(
                "Unable to decrypt PIN security record.",
                IllegalArgumentException("bad tag"),
            ),
            PinRecordStorageException(
                "Unable to read PIN security storage.",
                IllegalStateException("storage unavailable"),
            ),
            PinRecordFormatException(
                "Invalid PIN security record.",
                IllegalArgumentException("bad format"),
            ),
        )

        for (failure in failures) {
            coEvery { pinRecordStore.getPinSecurityRecord() } throws failure

            val thrown = assertThrows(failure::class.java) {
                runBlocking { authManager.verifyPin(VALID_PIN) }
            }

            assertSame(failure, thrown)
            verify(exactly = 0) { pinVerifier.verify(VALID_PIN, testRecord) }
            assertEquals(MAX_ATTEMPTS, getRemainingAttempts())
            assertFalse(isLockedOut())
        }
    }

    @Test
    fun verifyPin_successfulVerification_doesNotLeaveLimiterLockedOut() {
        runBlocking {
            repeat(MAX_ATTEMPTS) {
                pinAttemptLimiter.recordFailedAttempt()
            }
        }
        assertTrue(isLockedOut())
        timeSource.elapsedRealtimeMillis += LOCKOUT_DURATION_MILLIS
        assertFalse(isLockedOut())
        stubStoredRecord()
        every { pinVerifier.verify(VALID_PIN, testRecord) } returns true

        val result = runBlocking { authManager.verifyPin(VALID_PIN) }

        assertEquals(PinAuthResult.Success, result)
        assertFalse(isLockedOut())
        assertEquals(0L, getRemainingLockoutMillis())
        assertEquals(MAX_ATTEMPTS, getRemainingAttempts())
    }

    @Test
    fun concurrentIncorrectAttempts_doNotBypassAttemptLimit() {
        stubStoredRecord()
        every { pinVerifier.verify(VALID_PIN, testRecord) } answers {
            Thread.sleep(30L)
            false
        }

        val results = runBlocking(Dispatchers.Default) {
            (1..CONCURRENT_REQUESTS).map {
                async { authManager.verifyPin(VALID_PIN) }
            }.awaitAll()
        }

        assertEquals(MAX_ATTEMPTS - 1, results.count { it is PinAuthResult.InvalidPin })
        assertEquals(
            CONCURRENT_REQUESTS - (MAX_ATTEMPTS - 1),
            results.count { it is PinAuthResult.LockedOut },
        )
        assertEquals(
            1,
            results.count { it == PinAuthResult.InvalidPin(MAX_ATTEMPTS - 1) },
        )
        assertEquals(
            1,
            results.count { it == PinAuthResult.InvalidPin(1) },
        )
        verify(exactly = MAX_ATTEMPTS) { pinVerifier.verify(VALID_PIN, testRecord) }
        assertEquals(0, getRemainingAttempts())
        assertTrue(isLockedOut())
        val persisted = runBlocking { attemptStore.snapshot() }
        assertEquals(MAX_ATTEMPTS, persisted.failedAttempts)
    }

    @Test
    fun concurrentAttemptsAtLimitOnlyOneReachesVerifier() {
        runBlocking {
            repeat(MAX_ATTEMPTS - 1) {
                pinAttemptLimiter.recordFailedAttempt()
            }
        }
        stubStoredRecord()
        every { pinVerifier.verify(VALID_PIN, testRecord) } answers {
            Thread.sleep(30L)
            false
        }

        val results = runBlocking(Dispatchers.Default) {
            (1..CONCURRENT_REQUESTS).map {
                async { authManager.verifyPin(VALID_PIN) }
            }.awaitAll()
        }

        assertTrue(results.all { it is PinAuthResult.LockedOut })
        coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
        verify(exactly = 1) { pinVerifier.verify(VALID_PIN, testRecord) }
        assertEquals(0, getRemainingAttempts())
        assertTrue(isLockedOut())
    }

    private fun stubStoredRecord() {
        coEvery { pinRecordStore.getPinSecurityRecord() } returns testRecord
    }

    private fun getRemainingAttempts(): Int =
        runBlocking { pinAttemptLimiter.getRemainingAttempts() }

    private fun getRemainingLockoutMillis(): Long =
        runBlocking { pinAttemptLimiter.getRemainingLockoutMillis() }

    private fun isLockedOut(): Boolean =
        runBlocking { pinAttemptLimiter.isLockedOut() }

    private companion object {
        const val VALID_PIN = "246810"
        const val MAX_ATTEMPTS = 3
        const val LOCKOUT_DURATION_MILLIS = 30_000L
        const val INITIAL_TIME_MILLIS = 1_000_000L
        const val CONCURRENT_REQUESTS = 10
    }
}
