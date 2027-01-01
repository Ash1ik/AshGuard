package com.example.ashguard.core.security.storage

import com.example.ashguard.core.security.model.PinAttemptState

/**
 * Persistence boundary for PIN attempt and lockout state.
 *
 * Implementations only load and atomically update state; lockout policy belongs to the auth layer.
 */
interface PinAttemptStore {
    suspend fun load(): PinAttemptState

    suspend fun update(
        transform: (PinAttemptState) -> PinAttemptState,
    ): PinAttemptState
}
