package com.example.ashguard.core.security.storage

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.example.ashguard.core.security.auth.PinAttemptLimiter
import com.example.ashguard.core.security.auth.PinAttemptTimeSource
import com.example.ashguard.core.security.model.PinAttemptState
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class DataStorePinAttemptStoreTest {
    private lateinit var tempDir: File
    private var scope: CoroutineScope? = null

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("ashguard_pin_attempt_store_test").toFile()
    }

    @After
    fun tearDown() {
        scope?.cancel()
        runCatching { tempDir.deleteRecursively() }
    }

    @Test
    fun emptyStore_loadsDefaultState() = runTest {
        val (scope, dataStore) = createDataStore()
        this@DataStorePinAttemptStoreTest.scope = scope
        val store = DataStorePinAttemptStore(dataStore)

        assertEquals(PinAttemptState(), store.load())
    }

    @Test
    fun update_persistsStateAcrossDataStoreRecreation() = runTest {
        val file = File(tempDir, "pin_attempt_state.preferences_pb")
        val (firstScope, firstDataStore) = createDataStore(file)
        val firstStore = DataStorePinAttemptStore(firstDataStore)
        val expected = PinAttemptState(
            failedAttempts = 5,
            lockoutUntilElapsedRealtimeMillis = 45_000L,
            lockoutBootSessionId = "boot-7",
        )

        val updated = firstStore.update { expected }
        assertEquals(expected, updated)
        runBlocking {
            firstScope.coroutineContext[Job]!!.cancelAndJoin()
        }

        val (secondScope, secondDataStore) = createDataStore(file)
        scope = secondScope
        val secondStore = DataStorePinAttemptStore(secondDataStore)

        assertEquals(expected, secondStore.load())
    }

    @Test
    fun persistedLockout_isEnforcedByNewLimiterAfterProcessStyleRecreation() = runTest {
        val file = File(tempDir, "pin_attempt_state.preferences_pb")
        val (firstScope, firstDataStore) = createDataStore(file)
        val firstStore = DataStorePinAttemptStore(firstDataStore)
        var now = 1_000L
        val timeSource = object : PinAttemptTimeSource {
            override fun elapsedRealtimeMillis(): Long = now
            override fun currentBootSessionId(): String = "boot-1"
        }
        val firstLimiter = PinAttemptLimiter(
            attemptStore = firstStore,
            timeSource = timeSource,
            maxAttempts = 3,
            lockoutDurationMillis = 30_000L,
        )
        repeat(3) {
            firstLimiter.recordFailedAttempt()
        }
        firstScope.coroutineContext[Job]!!.cancelAndJoin()

        val (secondScope, secondDataStore) = createDataStore(file)
        scope = secondScope
        now = 5_000L
        val secondLimiter = PinAttemptLimiter(
            attemptStore = DataStorePinAttemptStore(secondDataStore),
            timeSource = timeSource,
            maxAttempts = 3,
            lockoutDurationMillis = 30_000L,
        )
        val status = secondLimiter.getStatus()

        assertEquals(true, status.isLockedOut)
        assertEquals(0, status.remainingAttempts)
        assertEquals(26_000L, status.remainingLockoutMillis)
    }

    @Test
    fun corruptVersionlessState_failsExplicitlyInsteadOfResetting() = runTest {
        val (scope, dataStore) = createDataStore()
        this@DataStorePinAttemptStoreTest.scope = scope
        val failedKey = intPreferencesKey("pin_attempt_failed_count")
        dataStore.edit { it[failedKey] = 4 }

        val thrown = assertThrows(PinAttemptStorageException::class.java) {
            runBlocking { DataStorePinAttemptStore(dataStore).load() }
        }

        assertEquals(
            "PIN attempt state is missing its schema version.",
            thrown.message,
        )
    }

    @Test
    fun unsupportedSchemaVersion_failsExplicitly() = runTest {
        val (scope, dataStore) = createDataStore()
        this@DataStorePinAttemptStoreTest.scope = scope
        val schemaKey = intPreferencesKey("pin_attempt_schema_version")
        dataStore.edit { it[schemaKey] = 99 }

        assertThrows(PinAttemptStorageException::class.java) {
            runBlocking { DataStorePinAttemptStore(dataStore).load() }
        }
    }

    @Test
    fun incompleteLockoutState_failsExplicitly() = runTest {
        val (scope, dataStore) = createDataStore()
        this@DataStorePinAttemptStoreTest.scope = scope
        val schemaKey = intPreferencesKey("pin_attempt_schema_version")
        val failedKey = intPreferencesKey("pin_attempt_failed_count")
        dataStore.edit {
            it[schemaKey] = 1
            it[failedKey] = 2
        }
        // Write a boot session without a matching deadline via update to exercise validation.
        val store = DataStorePinAttemptStore(dataStore)
        assertThrows(PinAttemptStorageException::class.java) {
            runBlocking {
                store.update {
                    PinAttemptState(
                        failedAttempts = 2,
                        lockoutUntilElapsedRealtimeMillis = null,
                        lockoutBootSessionId = "orphan-boot",
                    )
                }
            }
        }
    }

    @Test
    fun readFailure_wrapsAndPreservesCause() {
        val cause = IOException("attempt store read failed")
        val store = DataStorePinAttemptStore(
            ThrowingDataStore(cause, failReads = true, failWrites = false)
        )

        val thrown = assertThrows(PinAttemptStorageException::class.java) {
            runBlocking { store.load() }
        }

        assertSame(cause, thrown.cause)
    }

    @Test
    fun corruptionFailure_wrapsAndPreservesCause() {
        val cause = CorruptionException("attempt store corrupted", null)
        val store = DataStorePinAttemptStore(
            ThrowingDataStore(cause, failReads = true, failWrites = false)
        )

        val thrown = assertThrows(PinAttemptStorageException::class.java) {
            runBlocking { store.load() }
        }

        assertSame(cause, thrown.cause)
    }

    @Test
    fun writeFailure_wrapsAndPreservesCause() {
        val cause = IOException("attempt store write failed")
        val store = DataStorePinAttemptStore(
            ThrowingDataStore(cause, failReads = false, failWrites = true)
        )

        val thrown = assertThrows(PinAttemptStorageException::class.java) {
            runBlocking { store.update { PinAttemptState(failedAttempts = 1) } }
        }

        assertSame(cause, thrown.cause)
    }

    private fun createDataStore(
        file: File = File(tempDir, "pin_attempt_state_${System.nanoTime()}.preferences_pb"),
    ): Pair<CoroutineScope, DataStore<Preferences>> {
        val job = SupervisorJob()
        val createdScope = CoroutineScope(job + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = createdScope,
            produceFile = { file },
        )
        return createdScope to dataStore
    }

    private class ThrowingDataStore(
        private val failure: Throwable,
        private val failReads: Boolean,
        private val failWrites: Boolean,
    ) : DataStore<Preferences> {
        override val data: Flow<Preferences> = if (failReads) {
            flow { throw failure }
        } else {
            flowOf(emptyPreferences())
        }

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences {
            if (failWrites) throw failure
            return transform(emptyPreferences())
        }
    }
}
