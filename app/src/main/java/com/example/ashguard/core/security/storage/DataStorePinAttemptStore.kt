package com.example.ashguard.core.security.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.ashguard.core.security.PinSecurityException
import com.example.ashguard.core.security.model.PinAttemptState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

internal const val PIN_ATTEMPT_DATASTORE_NAME = "pin_attempt_state"

private val Context.pinAttemptStateDataStore by preferencesDataStore(
    name = PIN_ATTEMPT_DATASTORE_NAME,
)

private object PinAttemptKeys {
    val SCHEMA_VERSION = intPreferencesKey("pin_attempt_schema_version")
    val FAILED_ATTEMPTS = intPreferencesKey("pin_attempt_failed_count")
    val LOCKOUT_UNTIL = longPreferencesKey("pin_attempt_lockout_until_elapsed_ms")
    val LOCKOUT_BOOT_SESSION = stringPreferencesKey("pin_attempt_lockout_boot_session_id")
}

class DataStorePinAttemptStore(
    private val dataStore: DataStore<Preferences>,
) : PinAttemptStore {

    constructor(context: Context) : this(context.pinAttemptStateDataStore)

    override suspend fun load(): PinAttemptState {
        return try {
            decode(dataStore.data.first())
        } catch (e: CancellationException) {
            throw e
        } catch (e: PinSecurityException) {
            throw e
        } catch (e: Exception) {
            throw PinAttemptStorageException(
                "Unable to read PIN attempt storage.",
                e,
            )
        }
    }

    override suspend fun update(
        transform: (PinAttemptState) -> PinAttemptState,
    ): PinAttemptState {
        var updatedState: PinAttemptState? = null
        try {
            dataStore.edit { preferences ->
                val current = decode(preferences)
                val updated = transform(current)
                validateState(updated)
                writeState(preferences, updated)
                updatedState = updated
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PinSecurityException) {
            throw e
        } catch (e: Exception) {
            throw PinAttemptStorageException(
                "Unable to write PIN attempt storage.",
                e,
            )
        }

        return updatedState ?: throw PinAttemptStorageException(
            "PIN attempt state update did not complete."
        )
    }

    private fun decode(preferences: Preferences): PinAttemptState {
        val schemaVersion = preferences[PinAttemptKeys.SCHEMA_VERSION]
        val hasAttemptData =
            preferences.contains(PinAttemptKeys.FAILED_ATTEMPTS) ||
                preferences.contains(PinAttemptKeys.LOCKOUT_UNTIL) ||
                preferences.contains(PinAttemptKeys.LOCKOUT_BOOT_SESSION)

        if (schemaVersion == null) {
            if (hasAttemptData) {
                throw PinAttemptStorageException(
                    "PIN attempt state is missing its schema version."
                )
            }
            return PinAttemptState()
        }

        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw PinAttemptStorageException(
                "Unsupported PIN attempt state schema version: $schemaVersion."
            )
        }

        val failedAttempts = preferences[PinAttemptKeys.FAILED_ATTEMPTS]
            ?: throw PinAttemptStorageException(
                "PIN attempt state is missing its failed attempt count."
            )
        val state = PinAttemptState(
            failedAttempts = failedAttempts,
            lockoutUntilElapsedRealtimeMillis = preferences[PinAttemptKeys.LOCKOUT_UNTIL],
            lockoutBootSessionId = preferences[PinAttemptKeys.LOCKOUT_BOOT_SESSION],
        )
        validateState(state)
        return state
    }

    private fun validateState(state: PinAttemptState) {
        if (state.failedAttempts < 0) {
            throw PinAttemptStorageException(
                "PIN attempt state contains a negative failed attempt count."
            )
        }
        val lockoutUntil = state.lockoutUntilElapsedRealtimeMillis
        if (lockoutUntil != null && lockoutUntil < 0L) {
            throw PinAttemptStorageException(
                "PIN attempt state contains a negative lockout deadline."
            )
        }
        if (state.lockoutBootSessionId != null && lockoutUntil == null) {
            throw PinAttemptStorageException(
                "PIN attempt state contains a boot session without a lockout deadline."
            )
        }
        if (state.lockoutBootSessionId != null && state.lockoutBootSessionId.isEmpty()) {
            throw PinAttemptStorageException(
                "PIN attempt state contains an empty boot session identifier."
            )
        }
    }

    private fun writeState(
        preferences: MutablePreferences,
        state: PinAttemptState,
    ) {
        preferences[PinAttemptKeys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
        preferences[PinAttemptKeys.FAILED_ATTEMPTS] = state.failedAttempts

        val lockoutUntil = state.lockoutUntilElapsedRealtimeMillis
        if (lockoutUntil == null) {
            preferences.remove(PinAttemptKeys.LOCKOUT_UNTIL)
            preferences.remove(PinAttemptKeys.LOCKOUT_BOOT_SESSION)
        } else {
            preferences[PinAttemptKeys.LOCKOUT_UNTIL] = lockoutUntil
            val bootSessionId = state.lockoutBootSessionId
            if (bootSessionId == null) {
                preferences.remove(PinAttemptKeys.LOCKOUT_BOOT_SESSION)
            } else {
                preferences[PinAttemptKeys.LOCKOUT_BOOT_SESSION] = bootSessionId
            }
        }
    }

    private companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
