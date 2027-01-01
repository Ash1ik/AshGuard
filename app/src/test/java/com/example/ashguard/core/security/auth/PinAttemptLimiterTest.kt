package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.FakePinAttemptTimeSource
import com.example.ashguard.core.security.InMemoryPinAttemptStore
import com.example.ashguard.core.security.model.PinAttemptState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PinAttemptLimiterTest {
    private lateinit var attemptStore: InMemoryPinAttemptStore
    private lateinit var timeSource: FakePinAttemptTimeSource

    @Before
    fun setUp() {
        attemptStore = InMemoryPinAttemptStore()
        timeSource = FakePinAttemptTimeSource(
            elapsedRealtimeMillis = INITIAL_TIME_MILLIS,
            bootSessionId = "boot-1",
        )
    }

    @Test
    fun initialState_isNotLockedOut() = runTest {
        val limiter = createLimiter()

        assertFalse(limiter.isLockedOut())
    }

    @Test
    fun initially_remainingAttemptsEqualConfiguredMaximum() = runTest {
        val limiter = createLimiter()

        assertEquals(DEFAULT_MAX_ATTEMPTS, limiter.getRemainingAttempts())
    }

    @Test
    fun recordFailedAttempt_decreasesRemainingAttemptsByOne() = runTest {
        val limiter = createLimiter()

        for (expectedRemaining in DEFAULT_MAX_ATTEMPTS - 1 downTo 1) {
            assertFalse(limiter.recordFailedAttempt().isLockedOut)
            assertEquals(expectedRemaining, limiter.getRemainingAttempts())
        }
    }

    @Test
    fun recordFailedAttempt_atMaximumAttempts_entersLockout() = runTest {
        val limiter = createLimiter()

        repeat(DEFAULT_MAX_ATTEMPTS - 1) {
            assertFalse(limiter.recordFailedAttempt().isLockedOut)
        }
        assertTrue(limiter.recordFailedAttempt().isLockedOut)

        assertTrue(limiter.isLockedOut())
        assertEquals(0, limiter.getRemainingAttempts())
    }

    @Test
    fun recordFailedAttempt_duringLockout_doesNotIncreaseCounterOrExtendLockout() = runTest {
        val limiter = createLimiter()
        repeat(DEFAULT_MAX_ATTEMPTS) {
            limiter.recordFailedAttempt()
        }
        val remainingLockoutBefore = limiter.getRemainingLockoutMillis()

        repeat(3) {
            assertTrue(limiter.recordFailedAttempt().isLockedOut)
        }

        assertEquals(0, limiter.getRemainingAttempts())
        assertEquals(remainingLockoutBefore, limiter.getRemainingLockoutMillis())
        assertTrue(limiter.isLockedOut())
    }

    @Test
    fun recordSuccessfulAttempt_resetsFailedAttempts() = runTest {
        val limiter = createLimiter()
        repeat(3) {
            limiter.recordFailedAttempt()
        }
        assertEquals(DEFAULT_MAX_ATTEMPTS - 3, limiter.getRemainingAttempts())

        limiter.recordSuccessfulAttempt()

        assertEquals(DEFAULT_MAX_ATTEMPTS, limiter.getRemainingAttempts())
        repeat(DEFAULT_MAX_ATTEMPTS - 1) {
            assertFalse(limiter.recordFailedAttempt().isLockedOut)
        }
        assertFalse(limiter.isLockedOut())
    }

    @Test
    fun recordSuccessfulAttempt_whenOutsideLockout_clearsLockoutState() = runTest {
        val limiter = createLimiter()
        repeat(DEFAULT_MAX_ATTEMPTS) {
            limiter.recordFailedAttempt()
        }
        timeSource.elapsedRealtimeMillis += DEFAULT_LOCKOUT_DURATION_MILLIS
        assertFalse(limiter.isLockedOut())

        limiter.recordSuccessfulAttempt()

        assertFalse(limiter.isLockedOut())
        assertEquals(DEFAULT_MAX_ATTEMPTS, limiter.getRemainingAttempts())
        assertEquals(0L, limiter.getRemainingLockoutMillis())
    }

    @Test
    fun lockout_expiresAfterConfiguredDuration() = runTest {
        val limiter = createLimiter()
        repeat(DEFAULT_MAX_ATTEMPTS) {
            limiter.recordFailedAttempt()
        }
        assertTrue(limiter.isLockedOut())

        timeSource.elapsedRealtimeMillis += DEFAULT_LOCKOUT_DURATION_MILLIS - 1
        assertTrue(limiter.isLockedOut())
        assertEquals(1L, limiter.getRemainingLockoutMillis())

        timeSource.elapsedRealtimeMillis += 1
        assertFalse(limiter.isLockedOut())
        assertEquals(0L, limiter.getRemainingLockoutMillis())
    }

    @Test
    fun remainingLockoutTime_isNeverNegative() = runTest {
        val limiter = createLimiter(lockoutDurationMillis = 1_000L)

        assertEquals(0L, limiter.getRemainingLockoutMillis())

        repeat(DEFAULT_MAX_ATTEMPTS) {
            limiter.recordFailedAttempt()
        }
        assertEquals(1_000L, limiter.getRemainingLockoutMillis())

        timeSource.elapsedRealtimeMillis += 5_000L

        assertEquals(0L, limiter.getRemainingLockoutMillis())
    }

    @Test
    fun customMaximumAttemptsAndLockoutDuration_workCorrectly() = runTest {
        val limiter = createLimiter(
            maxAttempts = 3,
            lockoutDurationMillis = 2_500L,
        )

        assertEquals(3, limiter.getRemainingAttempts())
        assertFalse(limiter.recordFailedAttempt().isLockedOut)
        assertFalse(limiter.recordFailedAttempt().isLockedOut)
        assertEquals(1, limiter.getRemainingAttempts())
        assertTrue(limiter.recordFailedAttempt().isLockedOut)

        assertTrue(limiter.isLockedOut())
        assertEquals(0, limiter.getRemainingAttempts())
        assertEquals(2_500L, limiter.getRemainingLockoutMillis())

        timeSource.elapsedRealtimeMillis += 2_000L
        assertTrue(limiter.isLockedOut())
        assertEquals(500L, limiter.getRemainingLockoutMillis())

        timeSource.elapsedRealtimeMillis += 500L
        assertFalse(limiter.isLockedOut())
        assertEquals(0L, limiter.getRemainingLockoutMillis())
    }

    @Test
    fun constructor_rejectsNonPositiveMaxAttempts() {
        assertThrows(IllegalArgumentException::class.java) {
            PinAttemptLimiter(
                attemptStore = attemptStore,
                timeSource = timeSource,
                maxAttempts = 0,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            PinAttemptLimiter(
                attemptStore = attemptStore,
                timeSource = timeSource,
                maxAttempts = -1,
            )
        }
    }

    @Test
    fun constructor_rejectsNonPositiveLockoutDuration() {
        assertThrows(IllegalArgumentException::class.java) {
            PinAttemptLimiter(
                attemptStore = attemptStore,
                timeSource = timeSource,
                lockoutDurationMillis = 0L,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            PinAttemptLimiter(
                attemptStore = attemptStore,
                timeSource = timeSource,
                lockoutDurationMillis = -1L,
            )
        }
    }

    @Test
    fun afterLockoutExpiry_attemptsRemainExhaustedAndNextFailureRelocksImmediately() = runTest {
        val limiter = createLimiter()
        repeat(DEFAULT_MAX_ATTEMPTS) {
            limiter.recordFailedAttempt()
        }
        timeSource.elapsedRealtimeMillis += DEFAULT_LOCKOUT_DURATION_MILLIS

        val expiredStatus = limiter.getStatus()
        assertFalse(expiredStatus.isLockedOut)
        assertEquals(0, expiredStatus.remainingAttempts)
        assertEquals(DEFAULT_MAX_ATTEMPTS, expiredStatus.failedAttempts)

        val relocked = limiter.recordFailedAttempt()
        assertTrue(relocked.isLockedOut)
        assertEquals(DEFAULT_LOCKOUT_DURATION_MILLIS, relocked.remainingLockoutMillis)
        assertEquals(DEFAULT_MAX_ATTEMPTS, relocked.failedAttempts)
    }

    @Test
    fun failedAttempts_persistAcrossLimiterRecreation() = runTest {
        val firstLimiter = createLimiter()
        repeat(2) {
            firstLimiter.recordFailedAttempt()
        }

        val recreatedLimiter = createLimiter()

        assertEquals(DEFAULT_MAX_ATTEMPTS - 2, recreatedLimiter.getRemainingAttempts())
        assertEquals(DEFAULT_MAX_ATTEMPTS - 3, recreatedLimiter.recordFailedAttempt().remainingAttempts)
    }

    @Test
    fun activeLockout_persistsAcrossLimiterRecreationWithinSameBoot() = runTest {
        val firstLimiter = createLimiter()
        repeat(DEFAULT_MAX_ATTEMPTS) {
            firstLimiter.recordFailedAttempt()
        }
        timeSource.elapsedRealtimeMillis += 5_000L

        val recreatedLimiter = createLimiter()
        val status = recreatedLimiter.getStatus()

        assertTrue(status.isLockedOut)
        assertEquals(DEFAULT_LOCKOUT_DURATION_MILLIS - 5_000L, status.remainingLockoutMillis)
        assertEquals(0, status.remainingAttempts)
    }

    @Test
    fun rebootDuringLockout_restartsFullLockoutAndPersistsNewBootSession() = runTest {
        val firstLimiter = createLimiter()
        repeat(DEFAULT_MAX_ATTEMPTS) {
            firstLimiter.recordFailedAttempt()
        }
        timeSource.elapsedRealtimeMillis += 10_000L
        assertEquals(
            DEFAULT_LOCKOUT_DURATION_MILLIS - 10_000L,
            firstLimiter.getRemainingLockoutMillis(),
        )

        timeSource.bootSessionId = "boot-2"
        timeSource.elapsedRealtimeMillis = 250L
        val recreatedLimiter = createLimiter()

        val status = recreatedLimiter.getStatus()
        assertTrue(status.isLockedOut)
        assertEquals(DEFAULT_LOCKOUT_DURATION_MILLIS, status.remainingLockoutMillis)
        assertEquals(0, status.remainingAttempts)

        val persisted = attemptStore.snapshot()
        assertEquals("boot-2", persisted.lockoutBootSessionId)
        assertEquals(
            250L + DEFAULT_LOCKOUT_DURATION_MILLIS,
            persisted.lockoutUntilElapsedRealtimeMillis,
        )
        assertEquals(DEFAULT_MAX_ATTEMPTS, persisted.failedAttempts)
    }

    @Test
    fun rebootBeforeLockout_preservesFailedAttempts() = runTest {
        val firstLimiter = createLimiter()
        repeat(2) {
            firstLimiter.recordFailedAttempt()
        }

        timeSource.bootSessionId = "boot-2"
        timeSource.elapsedRealtimeMillis = 50L
        val recreatedLimiter = createLimiter()

        val status = recreatedLimiter.getStatus()
        assertFalse(status.isLockedOut)
        assertEquals(DEFAULT_MAX_ATTEMPTS - 2, status.remainingAttempts)
    }

    @Test
    fun rebootWithUnknownBootSessionId_doesNotShortenRemainingLockout() = runTest {
        val firstLimiter = createLimiter()
        repeat(DEFAULT_MAX_ATTEMPTS) {
            firstLimiter.recordFailedAttempt()
        }
        assertEquals(
            INITIAL_TIME_MILLIS + DEFAULT_LOCKOUT_DURATION_MILLIS,
            requireNotNull(attemptStore.snapshot().lockoutUntilElapsedRealtimeMillis),
        )

        // If boot identity is unavailable, elapsed time may have reset after reboot.
        // Falling back to the persisted deadline remains conservative and does not clear early.
        timeSource.bootSessionId = null
        timeSource.elapsedRealtimeMillis = INITIAL_TIME_MILLIS - 5_000L
        val recreatedLimiter = createLimiter()

        val status = recreatedLimiter.getStatus()
        assertTrue(status.isLockedOut)
        assertEquals(
            DEFAULT_LOCKOUT_DURATION_MILLIS + 5_000L,
            status.remainingLockoutMillis,
        )
    }

    @Test
    fun deadlineOverflow_saturatesWithoutNegativeRemainingTime() = runTest {
        timeSource.elapsedRealtimeMillis = Long.MAX_VALUE - 100L
        val limiter = createLimiter(lockoutDurationMillis = 1_000L)
        repeat(DEFAULT_MAX_ATTEMPTS) {
            limiter.recordFailedAttempt()
        }

        val persisted = attemptStore.snapshot()
        assertEquals(Long.MAX_VALUE, persisted.lockoutUntilElapsedRealtimeMillis)

        val status = limiter.getStatus()
        assertTrue(status.isLockedOut)
        assertEquals(100L, status.remainingLockoutMillis)
        assertTrue(status.remainingLockoutMillis >= 0L)
        assertTrue(status.remainingAttempts >= 0)
    }

    @Test
    fun veryLargeLockoutDuration_doesNotOverflowDeadline() = runTest {
        timeSource.elapsedRealtimeMillis = 1_000L
        val limiter = createLimiter(lockoutDurationMillis = Long.MAX_VALUE)

        repeat(DEFAULT_MAX_ATTEMPTS) {
            limiter.recordFailedAttempt()
        }

        val status = limiter.getStatus()
        assertTrue(status.isLockedOut)
        assertTrue(status.remainingLockoutMillis >= 0L)
        assertEquals(Long.MAX_VALUE, attemptStore.snapshot().lockoutUntilElapsedRealtimeMillis)
    }

    @Test
    fun failedCountFromStore_aboveConfiguredMaximum_isBounded() = runTest {
        attemptStore = InMemoryPinAttemptStore(
            PinAttemptState(failedAttempts = 99),
        )
        val limiter = createLimiter(maxAttempts = 3)

        val status = limiter.getStatus()

        assertEquals(3, status.failedAttempts)
        assertEquals(0, status.remainingAttempts)
        assertFalse(status.isLockedOut)
    }

    private fun createLimiter(
        maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
        lockoutDurationMillis: Long = DEFAULT_LOCKOUT_DURATION_MILLIS,
    ): PinAttemptLimiter =
        PinAttemptLimiter(
            attemptStore = attemptStore,
            timeSource = timeSource,
            maxAttempts = maxAttempts,
            lockoutDurationMillis = lockoutDurationMillis,
        )

    private companion object {
        const val INITIAL_TIME_MILLIS = 1_000_000L
        const val DEFAULT_MAX_ATTEMPTS = 5
        const val DEFAULT_LOCKOUT_DURATION_MILLIS = 30_000L
    }
}
