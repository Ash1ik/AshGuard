package com.example.ashguard.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import com.example.ashguard.core.security.auth.PinAttemptLimiter
import com.example.ashguard.core.security.auth.PinAuthManager
import com.example.ashguard.core.security.auth.PinAuthResult
import com.example.ashguard.core.security.auth.PinSetupManager
import com.example.ashguard.core.security.auth.PinVerifier
import com.example.ashguard.core.security.crypto.KeystoreException
import com.example.ashguard.core.security.crypto.KeystoreManager
import com.example.ashguard.core.security.crypto.PinHasher
import com.example.ashguard.core.security.crypto.SaltGenerator
import com.example.ashguard.core.security.model.PinSecurityRecord
import com.example.ashguard.core.security.storage.DataStorePinAttemptStore
import com.example.ashguard.core.security.storage.PinAlreadySetException
import com.example.ashguard.core.security.storage.PinRecordStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.AfterClass
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test

class PinSecurityFlowIntegrationTest {
    private lateinit var context: Context
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var attemptDataStore: DataStore<Preferences>
    private lateinit var keystoreManager: KeystoreManager
    private lateinit var pinRecordStore: PinRecordStore
    private lateinit var pinAttemptLimiter: PinAttemptLimiter
    private lateinit var setupManager: PinSetupManager
    private lateinit var authManager: PinAuthManager

    private lateinit var softwareKey: SecretKey
    private lateinit var timeSource: FakePinAttemptTimeSource

    @Before
    fun setUp() {
        context = mockk()
        every { context.applicationContext } returns context
        every { context.filesDir } returns testFilesDir
        dataStore = resolvePinSecurityDataStore(context)
        attemptDataStore = resolvePinAttemptStateDataStore(context)
        runTest {
            dataStore.edit { preferences -> preferences.clear() }
            attemptDataStore.edit { preferences -> preferences.clear() }
        }

        softwareKey = KeyGenerator.getInstance("AES").apply {
            init(KeystoreManager.KEY_SIZE_BITS)
        }.generateKey()
        keystoreManager = mockk()
        every { keystoreManager.getOrCreateSecretKey() } returns softwareKey
        every { keystoreManager.getExistingSecretKey() } returns softwareKey

        val pinHasher = PinHasher(iterationCount = TEST_ITERATION_COUNT)
        pinRecordStore = PinRecordStore(context, keystoreManager)
        timeSource = FakePinAttemptTimeSource(
            elapsedRealtimeMillis = INITIAL_TIME_MILLIS,
            bootSessionId = "boot-1",
        )
        pinAttemptLimiter = PinAttemptLimiter(
            attemptStore = DataStorePinAttemptStore(attemptDataStore),
            timeSource = timeSource,
            maxAttempts = MAX_ATTEMPTS,
            lockoutDurationMillis = LOCKOUT_DURATION_MILLIS,
        )
        setupManager = PinSetupManager(
            saltGenerator = SaltGenerator(),
            pinHasher = pinHasher,
            pinRecordStore = pinRecordStore,
        )
        authManager = PinAuthManager(
            pinRecordStore = pinRecordStore,
            pinVerifier = PinVerifier(),
            pinAttemptLimiter = pinAttemptLimiter,
        )
    }

    @Test
    fun setupPin_thenRetrieveRecordFromStore_returnsStoredRecord() = runTest {
        setupManager.setupPin(VALID_PIN)

        val storedRecord = pinRecordStore.getPinSecurityRecord()

        assertNotNull(storedRecord)
        assertEquals(
            PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            storedRecord!!.hashAlgorithm,
        )
        assertEquals(TEST_ITERATION_COUNT, storedRecord.iterationCount)
        assertEquals(PinSecurityRecord.CURRENT_FORMAT_VERSION, storedRecord.formatVersion)
    }

    @Test
    fun setupPin_whenPinAlreadyExists_throwsAndPreservesExistingRecord() = runTest {
        setupManager.setupPin(VALID_PIN)
        val originalRecord = requireNotNull(pinRecordStore.getPinSecurityRecord())

        val failure = runCatching {
            setupManager.setupPin(INCORRECT_PIN)
        }.exceptionOrNull()

        assertTrue(failure is PinAlreadySetException)
        val storedRecord = requireNotNull(pinRecordStore.getPinSecurityRecord())
        assertEquals(originalRecord, storedRecord)
        assertArrayEquals(originalRecord.salt, storedRecord.salt)
        assertArrayEquals(originalRecord.derivedPinHash, storedRecord.derivedPinHash)
        assertEquals(PinAuthResult.Success, authManager.verifyPin(VALID_PIN))
    }

    @Test
    fun savePinSecurityRecord_whenRecordAlreadyExists_throwsAndPreservesExistingRecord() =
        runTest {
            val originalRecord = createValidRecord(seed = 1)
            val replacementRecord = createValidRecord(seed = 2)
            pinRecordStore.savePinSecurityRecord(originalRecord)

            val failure = runCatching {
                pinRecordStore.savePinSecurityRecord(replacementRecord)
            }.exceptionOrNull()

            assertTrue(failure is PinAlreadySetException)
            assertEquals(originalRecord, pinRecordStore.getPinSecurityRecord())
        }

    @Test
    fun concurrentSetupAttempts_onlyOneCreatesInitialPin() = runTest {
        val outcomes = withContext(Dispatchers.Default) {
            listOf(
                async {
                    runCatching {
                        setupManager.setupPin(VALID_PIN)
                    }
                },
                async {
                    runCatching {
                        setupManager.setupPin(INCORRECT_PIN)
                    }
                },
            ).awaitAll()
        }

        assertEquals(1, outcomes.count { it.isSuccess })
        assertEquals(
            1,
            outcomes.count { it.exceptionOrNull() is PinAlreadySetException },
        )
        val storedRecord = requireNotNull(pinRecordStore.getPinSecurityRecord())
        val matchesValidPin = PinVerifier().verify(VALID_PIN, storedRecord)
        val matchesIncorrectPin = PinVerifier().verify(INCORRECT_PIN, storedRecord)
        assertTrue(matchesValidPin xor matchesIncorrectPin)
    }

    @Test
    fun verifyPin_afterSetupWithSamePin_returnsSuccess() = runTest {
        setupManager.setupPin(VALID_PIN)

        val result = authManager.verifyPin(VALID_PIN)

        assertEquals(PinAuthResult.Success, result)
        assertEquals(MAX_ATTEMPTS, pinAttemptLimiter.getRemainingAttempts())
    }

    @Test
    fun verifyPin_afterSetupWithIncorrectPin_returnsInvalidPinWithRemainingAttempts() =
        runTest {
            setupManager.setupPin(VALID_PIN)

            val result = authManager.verifyPin(INCORRECT_PIN)

            assertEquals(
                PinAuthResult.InvalidPin(remainingAttempts = MAX_ATTEMPTS - 1),
                result,
            )
            assertEquals(MAX_ATTEMPTS - 1, pinAttemptLimiter.getRemainingAttempts())
        }

    @Test
    fun setupPin_persistsGeneratedSaltAndDerivedHashCorrectly() = runTest {
        setupManager.setupPin(VALID_PIN)

        val storedRecord = requireNotNull(pinRecordStore.getPinSecurityRecord())
        val expectedHash = PinHasher(iterationCount = TEST_ITERATION_COUNT)
            .hash(VALID_PIN, storedRecord.salt)

        assertEquals(SaltGenerator.SALT_SIZE_BYTES, storedRecord.salt.size)
        assertEquals(PinHasher.HASH_LENGTH_BYTES, storedRecord.derivedPinHash.size)
        assertFalse(storedRecord.salt.all { byte -> byte == 0.toByte() })
        assertArrayEquals(expectedHash, storedRecord.derivedPinHash)
        assertEquals(
            PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            storedRecord.hashAlgorithm,
        )
        assertEquals(TEST_ITERATION_COUNT, storedRecord.iterationCount)
    }

    @Test
    fun verifyPin_repeatedIncorrectAttempts_eventuallyTriggersLockout() = runTest {
        setupManager.setupPin(VALID_PIN)

        for (attempt in 1 until MAX_ATTEMPTS) {
            val result = authManager.verifyPin(INCORRECT_PIN)
            assertEquals(
                PinAuthResult.InvalidPin(remainingAttempts = MAX_ATTEMPTS - attempt),
                result,
            )
        }
        val lockoutResult = authManager.verifyPin(INCORRECT_PIN)

        assertEquals(
            PinAuthResult.LockedOut(remainingLockoutMillis = LOCKOUT_DURATION_MILLIS),
            lockoutResult,
        )
        assertTrue(pinAttemptLimiter.isLockedOut())
        assertEquals(0, pinAttemptLimiter.getRemainingAttempts())
    }

    @Test
    fun verifyPin_correctPinAfterFailedAttempt_resetsFailedAttemptCounter() = runTest {
        setupManager.setupPin(VALID_PIN)
        val failedResult = authManager.verifyPin(INCORRECT_PIN)
        assertEquals(
            PinAuthResult.InvalidPin(remainingAttempts = MAX_ATTEMPTS - 1),
            failedResult,
        )

        val successResult = authManager.verifyPin(VALID_PIN)

        assertEquals(PinAuthResult.Success, successResult)
        assertEquals(MAX_ATTEMPTS, pinAttemptLimiter.getRemainingAttempts())
        assertFalse(pinAttemptLimiter.isLockedOut())

        val nextFailedResult = authManager.verifyPin(INCORRECT_PIN)
        assertEquals(
            PinAuthResult.InvalidPin(remainingAttempts = MAX_ATTEMPTS - 1),
            nextFailedResult,
        )
    }

    @Test
    fun verifyPin_whenNoRecordExists_returnsPinNotSetWithoutCountingFailure() = runTest {
        val result = authManager.verifyPin(VALID_PIN)

        assertEquals(PinAuthResult.PinNotSet, result)
        assertEquals(MAX_ATTEMPTS, pinAttemptLimiter.getRemainingAttempts())
        assertFalse(pinAttemptLimiter.isLockedOut())
    }

    @Test
    fun getPinSecurityRecord_whenKeystoreKeyUnavailable_throwsKeystoreException() = runTest {
        setupManager.setupPin(VALID_PIN)
        every { keystoreManager.getExistingSecretKey() } returns null

        val storeFailure = runCatching {
            pinRecordStore.getPinSecurityRecord()
        }.exceptionOrNull()
        val authFailure = runCatching {
            authManager.verifyPin(VALID_PIN)
        }.exceptionOrNull()

        assertTrue(storeFailure is KeystoreException)
        assertTrue(authFailure is KeystoreException)
        verify(exactly = 1) { keystoreManager.getOrCreateSecretKey() }
        verify(exactly = 2) { keystoreManager.getExistingSecretKey() }
    }

    @Test
    fun lockout_persistsAcrossAuthManagerAndStoreRecreation() = runTest {
        setupManager.setupPin(VALID_PIN)
        repeat(MAX_ATTEMPTS) {
            authManager.verifyPin(INCORRECT_PIN)
        }
        timeSource.elapsedRealtimeMillis += 5_000L

        val recreatedLimiter = PinAttemptLimiter(
            attemptStore = DataStorePinAttemptStore(attemptDataStore),
            timeSource = timeSource,
            maxAttempts = MAX_ATTEMPTS,
            lockoutDurationMillis = LOCKOUT_DURATION_MILLIS,
        )
        val recreatedAuthManager = PinAuthManager(
            pinRecordStore = PinRecordStore(context, keystoreManager),
            pinVerifier = PinVerifier(),
            pinAttemptLimiter = recreatedLimiter,
        )

        val result = recreatedAuthManager.verifyPin(VALID_PIN)

        assertEquals(
            PinAuthResult.LockedOut(LOCKOUT_DURATION_MILLIS - 5_000L),
            result,
        )
    }

    @Test
    fun rebootDuringLockout_persistsRestartedLockoutAndBlocksCorrectPin() = runTest {
        setupManager.setupPin(VALID_PIN)
        repeat(MAX_ATTEMPTS) {
            authManager.verifyPin(INCORRECT_PIN)
        }
        timeSource.bootSessionId = "boot-2"
        timeSource.elapsedRealtimeMillis = 100L

        val recreatedLimiter = PinAttemptLimiter(
            attemptStore = DataStorePinAttemptStore(attemptDataStore),
            timeSource = timeSource,
            maxAttempts = MAX_ATTEMPTS,
            lockoutDurationMillis = LOCKOUT_DURATION_MILLIS,
        )
        val recreatedAuthManager = PinAuthManager(
            pinRecordStore = pinRecordStore,
            pinVerifier = PinVerifier(),
            pinAttemptLimiter = recreatedLimiter,
        )

        val result = recreatedAuthManager.verifyPin(VALID_PIN)

        assertEquals(
            PinAuthResult.LockedOut(LOCKOUT_DURATION_MILLIS),
            result,
        )
        assertEquals(
            LOCKOUT_DURATION_MILLIS,
            recreatedLimiter.getRemainingLockoutMillis(),
        )
    }

    @Test
    fun retrievedRecordArrays_areIndependentFromStoredRecord() = runTest {
        setupManager.setupPin(VALID_PIN)
        val first = requireNotNull(pinRecordStore.getPinSecurityRecord())
        val originalSalt = first.salt
        val originalHash = first.derivedPinHash

        first.salt.fill(0)
        first.derivedPinHash.fill(0)

        val second = requireNotNull(pinRecordStore.getPinSecurityRecord())
        assertArrayEquals(originalSalt, second.salt)
        assertArrayEquals(originalHash, second.derivedPinHash)
        assertEquals(PinAuthResult.Success, authManager.verifyPin(VALID_PIN))
    }

    @Test
    fun failedAttempts_persistWithDataStoreAfterAuthFailure() = runTest {
        setupManager.setupPin(VALID_PIN)
        val failed = authManager.verifyPin(INCORRECT_PIN)
        assertEquals(PinAuthResult.InvalidPin(MAX_ATTEMPTS - 1), failed)

        val recreatedLimiter = PinAttemptLimiter(
            attemptStore = DataStorePinAttemptStore(attemptDataStore),
            timeSource = timeSource,
            maxAttempts = MAX_ATTEMPTS,
            lockoutDurationMillis = LOCKOUT_DURATION_MILLIS,
        )

        assertEquals(MAX_ATTEMPTS - 1, recreatedLimiter.getRemainingAttempts())
    }

    private fun createValidRecord(seed: Int): PinSecurityRecord {
        return PinSecurityRecord(
            salt = ByteArray(SaltGenerator.SALT_SIZE_BYTES) { index ->
                (index + seed).toByte()
            },
            derivedPinHash = ByteArray(PinHasher.HASH_LENGTH_BYTES) { index ->
                (0xA0 + index + seed).toByte()
            },
            hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            iterationCount = TEST_ITERATION_COUNT,
            formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun resolvePinSecurityDataStore(context: Context): DataStore<Preferences> {
        val accessor = Class.forName(
            "com.example.ashguard.core.security.storage.PinRecordStoreKt"
        )
            .getDeclaredMethod("access\$getPinSecurityDataStore", Context::class.java)
        return accessor.invoke(null, context) as DataStore<Preferences>
    }

    @Suppress("UNCHECKED_CAST")
    private fun resolvePinAttemptStateDataStore(context: Context): DataStore<Preferences> {
        val accessor = Class.forName(
            "com.example.ashguard.core.security.storage.DataStorePinAttemptStoreKt"
        )
            .getDeclaredMethod("access\$getPinAttemptStateDataStore", Context::class.java)
        return accessor.invoke(null, context) as DataStore<Preferences>
    }

    private companion object {
        const val VALID_PIN = "246810"
        const val INCORRECT_PIN = "135790"
        const val TEST_ITERATION_COUNT = 1_000
        const val MAX_ATTEMPTS = 3
        const val LOCKOUT_DURATION_MILLIS = 30_000L
        const val INITIAL_TIME_MILLIS = 1_000_000L

        lateinit var testFilesDir: File

        @JvmStatic
        @BeforeClass
        fun createTemporaryFilesDirectory() {
            testFilesDir = Files.createTempDirectory("ashguard_pin_security_flow_test")
                .toFile()
        }

        @JvmStatic
        @AfterClass
        fun deleteTemporaryFilesDirectory() {
            runCatching { testFilesDir.deleteRecursively() }
        }
    }
}
