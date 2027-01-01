package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.model.PinAttemptState
import com.example.ashguard.core.security.storage.PinAttemptStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Enforces the PIN attempt policy while delegating persistence to [PinAttemptStore].
 *
 * Lockout timing uses the monotonic elapsed-realtime clock. If a lockout is known to belong to a
 * different boot session, it is restarted for a full lockout duration. When a boot marker is not
 * available, the persisted deadline is evaluated conservatively: an old-boot deadline can only
 * keep the user locked out longer, never shorten the real elapsed time since the last failure.
 */
class PinAttemptLimiter(
    private val attemptStore: PinAttemptStore,
    private val timeSource: PinAttemptTimeSource,
    private val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
    private val lockoutDurationMillis: Long = DEFAULT_LOCKOUT_DURATION_MILLIS,
) {
    init {
        require(maxAttempts > 0) { "maxAttempts must be greater than zero." }
        require(lockoutDurationMillis > 0L) {
            "lockoutDurationMillis must be greater than zero."
        }
    }

    private val transitionMutex = Mutex()

    suspend fun getStatus(): PinAttemptStatus = transitionMutex.withLock {
        val now = timeSource.elapsedRealtimeMillis()
        val bootSessionId = timeSource.currentBootSessionId()
        val loaded = attemptStore.load()
        val normalized = normalize(loaded, now, bootSessionId)
        val state = if (normalized == loaded) {
            loaded
        } else {
            attemptStore.update { current ->
                normalize(current, now, bootSessionId)
            }
        }
        toStatus(state, now)
    }

    suspend fun recordFailedAttempt(): PinAttemptStatus = transitionMutex.withLock {
        val now = timeSource.elapsedRealtimeMillis()
        val bootSessionId = timeSource.currentBootSessionId()
        val updated = attemptStore.update { current ->
            val normalized = normalize(current, now, bootSessionId)
            if (isLockedOutAt(normalized, now)) {
                normalized
            } else {
                val nextFailedAttempts = if (normalized.failedAttempts >= maxAttempts) {
                    maxAttempts
                } else {
                    normalized.failedAttempts + 1
                }

                if (nextFailedAttempts >= maxAttempts) {
                    PinAttemptState(
                        failedAttempts = maxAttempts,
                        lockoutUntilElapsedRealtimeMillis =
                            saturatingAdd(now, lockoutDurationMillis),
                        lockoutBootSessionId = bootSessionId,
                    )
                } else {
                    PinAttemptState(
                        failedAttempts = nextFailedAttempts,
                    )
                }
            }
        }
        toStatus(updated, now)
    }

    suspend fun recordSuccessfulAttempt() = transitionMutex.withLock {
        attemptStore.update { PinAttemptState() }
    }

    suspend fun isLockedOut(): Boolean = getStatus().isLockedOut

    suspend fun getRemainingAttempts(): Int = getStatus().remainingAttempts

    suspend fun getRemainingLockoutMillis(): Long =
        getStatus().remainingLockoutMillis

    private fun normalize(
        state: PinAttemptState,
        now: Long,
        bootSessionId: String?,
    ): PinAttemptState {
        val boundedFailures = state.failedAttempts.coerceIn(0, maxAttempts)
        val lockoutUntil = state.lockoutUntilElapsedRealtimeMillis
        if (lockoutUntil == null) {
            return if (
                boundedFailures == state.failedAttempts &&
                state.lockoutBootSessionId == null
            ) {
                state
            } else {
                PinAttemptState(failedAttempts = boundedFailures)
            }
        }

        // A persisted lockout implies that at least maxAttempts failures occurred.
        val lockedFailures = maxOf(boundedFailures, maxAttempts)
        val persistedBootSessionId = state.lockoutBootSessionId

        if (
            persistedBootSessionId != null &&
            bootSessionId != null &&
            persistedBootSessionId != bootSessionId
        ) {
            return PinAttemptState(
                failedAttempts = lockedFailures,
                lockoutUntilElapsedRealtimeMillis =
                    saturatingAdd(now, lockoutDurationMillis),
                lockoutBootSessionId = bootSessionId,
            )
        }

        if (now >= lockoutUntil) {
            return PinAttemptState(failedAttempts = lockedFailures)
        }

        return if (lockedFailures == state.failedAttempts) {
            state
        } else {
            state.copy(failedAttempts = lockedFailures)
        }
    }

    private fun toStatus(
        state: PinAttemptState,
        now: Long,
    ): PinAttemptStatus {
        val boundedFailures = state.failedAttempts.coerceIn(0, maxAttempts)
        val lockoutUntil = state.lockoutUntilElapsedRealtimeMillis
        val lockedOut = lockoutUntil != null && now < lockoutUntil
        return PinAttemptStatus(
            failedAttempts = boundedFailures,
            isLockedOut = lockedOut,
            remainingAttempts = (maxAttempts - boundedFailures).coerceAtLeast(0),
            remainingLockoutMillis = if (lockedOut) {
                remainingMillis(lockoutUntil, now)
            } else {
                0L
            },
        )
    }

    private fun isLockedOutAt(
        state: PinAttemptState,
        now: Long,
    ): Boolean {
        val lockoutUntil = state.lockoutUntilElapsedRealtimeMillis
        return lockoutUntil != null && now < lockoutUntil
    }

    private fun remainingMillis(
        deadline: Long,
        now: Long,
    ): Long {
        if (now >= deadline) return 0L
        val remaining = deadline - now
        return if (remaining < 0L) Long.MAX_VALUE else remaining
    }

    private fun saturatingAdd(
        base: Long,
        delta: Long,
    ): Long {
        if (delta > 0L && base > Long.MAX_VALUE - delta) {
            return Long.MAX_VALUE
        }
        return base + delta
    }

    companion object {
        const val DEFAULT_MAX_ATTEMPTS = 5

        const val DEFAULT_LOCKOUT_DURATION_MILLIS = 30_000L
    }
}
