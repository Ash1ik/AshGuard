package com.example.ashguard.core.security.model

/**
 * Persisted PIN attempt policy state.
 *
 * Lockout deadlines use [android.os.SystemClock.elapsedRealtime] and are only valid for the boot
 * session identified by [lockoutBootSessionId].
 */
data class PinAttemptState(
    val failedAttempts: Int = 0,
    val lockoutUntilElapsedRealtimeMillis: Long? = null,
    val lockoutBootSessionId: String? = null,
)
