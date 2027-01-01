package com.example.ashguard.core.security.storage

import android.content.Context
import android.content.ContextWrapper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ashguard.core.security.auth.PinAttemptLimiter
import com.example.ashguard.core.security.auth.PinAttemptTimeSource
import com.example.ashguard.core.security.model.PinAttemptState
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataStorePinAttemptStoreTest {
    private lateinit var context: Context
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: DataStorePinAttemptStore

    @Before
    fun setUp() {
        context = TemporaryDataStoreContext(
            ApplicationProvider.getApplicationContext(),
            testFilesDir,
        )
        dataStore = resolvePinAttemptStateDataStore(context)
        store = DataStorePinAttemptStore(context)
        runBlocking {
            dataStore.edit { it.clear() }
        }
    }

    @After
    fun tearDown() {
        if (::dataStore.isInitialized) {
            runBlocking {
                dataStore.edit { it.clear() }
            }
        }
    }

    @Test
    fun update_persistsStateInExpectedDataStoreFileAndReloadsFromNewStore() = runBlocking {
        val expected = PinAttemptState(
            failedAttempts = 5,
            lockoutUntilElapsedRealtimeMillis = 123_456L,
            lockoutBootSessionId = "boot-9",
        )

        store.update { expected }

        val recreatedStore = DataStorePinAttemptStore(
            resolvePinAttemptStateDataStore(context)
        )
        assertEquals(expected, recreatedStore.load())
        assertTrue(
            File(testFilesDir, "datastore/pin_attempt_state.preferences_pb").exists()
        )
    }

    @Test
    fun rebootDuringLockout_restartsAndPersistsFullLockoutOnDeviceDataStore() = runBlocking {
        var elapsedRealtime = 1_000L
        var bootSession = "boot-1"
        val timeSource = object : PinAttemptTimeSource {
            override fun elapsedRealtimeMillis(): Long = elapsedRealtime
            override fun currentBootSessionId(): String = bootSession
        }
        val firstLimiter = PinAttemptLimiter(
            attemptStore = store,
            timeSource = timeSource,
            maxAttempts = 3,
            lockoutDurationMillis = 30_000L,
        )
        repeat(3) {
            firstLimiter.recordFailedAttempt()
        }
        elapsedRealtime = 5_000L
        assertEquals(26_000L, firstLimiter.getRemainingLockoutMillis())

        bootSession = "boot-2"
        elapsedRealtime = 250L
        val recreatedLimiter = PinAttemptLimiter(
            attemptStore = DataStorePinAttemptStore(context),
            timeSource = timeSource,
            maxAttempts = 3,
            lockoutDurationMillis = 30_000L,
        )

        val status = recreatedLimiter.getStatus()
        assertTrue(status.isLockedOut)
        assertEquals(30_000L, status.remainingLockoutMillis)
        assertEquals(0, status.remainingAttempts)

        val persisted = resolvePinAttemptStateDataStore(context)
            .let { DataStorePinAttemptStore(it).load() }
        assertEquals(30_250L, persisted.lockoutUntilElapsedRealtimeMillis)
        assertEquals("boot-2", persisted.lockoutBootSessionId)
    }

    @Suppress("UNCHECKED_CAST")
    private fun resolvePinAttemptStateDataStore(context: Context): DataStore<Preferences> {
        val accessor = Class.forName(
            "com.example.ashguard.core.security.storage.DataStorePinAttemptStoreKt"
        )
            .getDeclaredMethod("access\$getPinAttemptStateDataStore", Context::class.java)
        return accessor.invoke(null, context) as DataStore<Preferences>
    }

    private class TemporaryDataStoreContext(
        base: Context,
        private val filesDirectory: File,
    ) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getFilesDir(): File = filesDirectory
    }

    private companion object {
        lateinit var testFilesDir: File

        @JvmStatic
        @BeforeClass
        fun createTemporaryFilesDirectory() {
            val baseContext = ApplicationProvider.getApplicationContext<Context>()
            testFilesDir = File(
                baseContext.cacheDir,
                "pin_attempt_store_test_${System.nanoTime()}",
            )
            check(testFilesDir.mkdirs()) {
                "Unable to create temporary PIN attempt test directory."
            }
        }

        @JvmStatic
        @AfterClass
        fun deleteTemporaryFilesDirectory() {
            testFilesDir.deleteRecursively()
        }
    }
}
