package com.example.ashguard.core.security.storage

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.example.ashguard.core.security.crypto.KeystoreManager
import com.example.ashguard.core.security.crypto.PinRecordCryptoException
import com.example.ashguard.core.security.model.PinSecurityRecord
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.IOException
import java.nio.file.Files
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PinRecordStoreHardeningTest {
    private lateinit var scope: CoroutineScope
    private lateinit var tempDir: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var keystoreManager: KeystoreManager
    private lateinit var store: PinRecordStore
    private lateinit var softwareKey: SecretKey

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        tempDir = Files.createTempDirectory("ashguard_pin_record_store_test").toFile()
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempDir, "pin_record_test.preferences_pb") },
        )
        softwareKey = generateAesKey()
        keystoreManager = mockk()
        every { keystoreManager.getOrCreateSecretKey() } returns softwareKey
        every { keystoreManager.getExistingSecretKey() } returns softwareKey
        store = PinRecordStore(dataStore, keystoreManager)
    }

    @After
    fun tearDown() {
        scope.cancel()
        runCatching { tempDir.deleteRecursively() }
    }

    @Test
    fun bothIvAndCiphertextAbsent_returnsNull(): Unit = runBlocking {
        assertNull(store.getPinSecurityRecord())
    }

    @Test
    fun bothIvAndCiphertextPresent_retrievesStoredRecord(): Unit = runBlocking {
        val original = createRecord()
        store.savePinSecurityRecord(original)

        val retrieved = store.getPinSecurityRecord()

        assertEquals(original, retrieved)
    }

    @Test
    fun onlyIvPresent_throwsIncompleteRecordExceptionAndPreservesData(): Unit = runBlocking {
        val iv = ByteArray(12) { 7 }
        dataStore.edit { it[IV_KEY] = iv }

        val thrown = assertThrows(PinIncompleteRecordException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        assertTrue(thrown is PinIncompleteRecordException)
        val prefs = dataStore.data.first()
        assertArrayEquals(iv, prefs[IV_KEY])
        assertNull(prefs[CIPHERTEXT_KEY])
    }

    @Test
    fun onlyCiphertextPresent_throwsIncompleteRecordExceptionAndPreservesData(): Unit = runBlocking {
        val ciphertext = ByteArray(32) { 9 }
        dataStore.edit { it[CIPHERTEXT_KEY] = ciphertext }

        assertThrows(PinIncompleteRecordException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        val prefs = dataStore.data.first()
        assertNull(prefs[IV_KEY])
        assertArrayEquals(ciphertext, prefs[CIPHERTEXT_KEY])
    }

    @Test
    fun partialRecord_isNotSilentlyOverwrittenBySave(): Unit = runBlocking {
        val iv = ByteArray(12) { 7 }
        dataStore.edit { it[IV_KEY] = iv }

        assertThrows(PinAlreadySetException::class.java) {
            runBlocking { store.savePinSecurityRecord(createRecord()) }
        }

        assertTrue(store.hasPinSecurityRecord())
        val prefs = dataStore.data.first()
        assertArrayEquals(iv, prefs[IV_KEY])
        assertNull(prefs[CIPHERTEXT_KEY])
    }

    @Test
    fun malformedIvLength_throwsCryptoExceptionWithoutDeletingData(): Unit = runBlocking {
        val malformedIv = ByteArray(8) { 1 }
        val ciphertext = ByteArray(32) { 2 }
        dataStore.edit {
            it[IV_KEY] = malformedIv
            it[CIPHERTEXT_KEY] = ciphertext
        }

        val thrown = assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        assertTrue(thrown.message!!.contains("IV"))
        val prefs = dataStore.data.first()
        assertArrayEquals(malformedIv, prefs[IV_KEY])
        assertArrayEquals(ciphertext, prefs[CIPHERTEXT_KEY])
    }

    @Test
    fun shortCiphertext_throwsCryptoExceptionWithoutDeletingData(): Unit = runBlocking {
        val iv = ByteArray(12) { 1 }
        val shortCiphertext = ByteArray(KeystoreManager.GCM_TAG_LENGTH_BYTES - 1) { 2 }
        dataStore.edit {
            it[IV_KEY] = iv
            it[CIPHERTEXT_KEY] = shortCiphertext
        }

        val thrown = assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        assertTrue(thrown.message!!.contains("shorter"))
        val prefs = dataStore.data.first()
        assertArrayEquals(iv, prefs[IV_KEY])
        assertArrayEquals(shortCiphertext, prefs[CIPHERTEXT_KEY])
    }

    @Test
    fun corruptedCiphertext_throwsCryptoExceptionWithAeadBadTagCause(): Unit = runBlocking {
        store.savePinSecurityRecord(createRecord())
        val prefsBefore = dataStore.data.first()
        val ciphertext = prefsBefore[CIPHERTEXT_KEY]!!
        val corrupted = ciphertext.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        dataStore.edit { it[CIPHERTEXT_KEY] = corrupted }

        val thrown = assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        assertTrue(thrown.cause is AEADBadTagException)
        assertArrayEquals(corrupted, dataStore.data.first()[CIPHERTEXT_KEY])
    }

    @Test
    fun wrongKey_throwsCryptoExceptionWithAeadBadTagCause(): Unit = runBlocking {
        store.savePinSecurityRecord(createRecord())
        val wrongKey = generateAesKey()
        every { keystoreManager.getExistingSecretKey() } returns wrongKey

        val thrown = assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        assertTrue(thrown.cause is AEADBadTagException)
    }

    @Test
    fun encryptionFailure_throwsCryptoExceptionWithCause(): Unit = runBlocking {
        val invalidKey = SecretKeySpec(ByteArray(8), "AES")
        every { keystoreManager.getOrCreateSecretKey() } returns invalidKey

        val thrown = assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.savePinSecurityRecord(createRecord()) }
        }

        assertNotNull(thrown.cause)
        assertTrue(thrown.cause is java.security.GeneralSecurityException)
        assertTrue(store.hasPinSecurityRecord().not())
    }

    @Test
    fun malformedDecodedPayload_throwsFormatException(): Unit = runBlocking {
        val iv = ByteArray(12) { 3 }
        val cipher = Cipher.getInstance(KeystoreManager.TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            softwareKey,
            GCMParameterSpec(KeystoreManager.GCM_TAG_LENGTH_BITS, iv),
        )
        val ciphertext = cipher.doFinal(byteArrayOf(1, 2, 3, 4))
        dataStore.edit {
            it[IV_KEY] = iv
            it[CIPHERTEXT_KEY] = ciphertext
        }

        assertThrows(PinRecordFormatException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }
    }

    @Test
    fun readIoFailure_wrapsInStorageExceptionAndPreservesCause() {
        val cause = IOException("disk read failed")
        val failingStore = PinRecordStore(FailingDataStore(cause), keystoreManager)

        val thrown = assertThrows(PinRecordStorageException::class.java) {
            runBlocking { failingStore.getPinSecurityRecord() }
        }

        assertSame(cause, thrown.cause)
    }

    @Test
    fun dataStoreCorruption_wrapsInStorageExceptionAndPreservesCause() {
        val cause = CorruptionException("corrupt datastore", null)
        val failingStore = PinRecordStore(
            FailingDataStore(cause, failReads = true, failWrites = false),
            keystoreManager,
        )

        val thrown = assertThrows(PinRecordStorageException::class.java) {
            runBlocking { failingStore.getPinSecurityRecord() }
        }

        assertSame(cause, thrown.cause)
    }

    @Test
    fun writeIoFailure_wrapsInStorageExceptionAndPreservesCause() {
        val cause = IOException("disk write failed")
        val failingStore = PinRecordStore(
            FailingDataStore(cause, failReads = false, failWrites = true),
            keystoreManager,
        )

        val thrown = assertThrows(PinRecordStorageException::class.java) {
            runBlocking { failingStore.savePinSecurityRecord(createRecord()) }
        }

        assertSame(cause, thrown.cause)
    }

    @Test
    fun save_whenPinRecordAlreadyExists_throwsPinAlreadySetWithoutOverwriting(): Unit = runBlocking {
        val original = createRecord(seed = 1)
        store.savePinSecurityRecord(original)

        assertThrows(PinAlreadySetException::class.java) {
            runBlocking { store.savePinSecurityRecord(createRecord(seed = 2)) }
        }

        assertEquals(original, store.getPinSecurityRecord())
    }

    @Test
    fun retrieval_returnsDefensiveCopyOfStoredRecord(): Unit = runBlocking {
        val original = createRecord()
        store.savePinSecurityRecord(original)
        val retrieved = requireNotNull(store.getPinSecurityRecord())
        val salt = retrieved.salt
        val hash = retrieved.derivedPinHash

        salt.fill(0)
        hash.fill(0)

        val retrievedAgain = requireNotNull(store.getPinSecurityRecord())
        assertArrayEquals(original.salt, retrievedAgain.salt)
        assertArrayEquals(original.derivedPinHash, retrievedAgain.derivedPinHash)
    }

    private fun generateAesKey(): SecretKey =
        KeyGenerator.getInstance("AES").apply {
            init(KeystoreManager.KEY_SIZE_BITS)
        }.generateKey()

    private fun createRecord(seed: Int = 0) = PinSecurityRecord(
        salt = ByteArray(16) { index -> (index + seed).toByte() },
        derivedPinHash = ByteArray(32) { index -> (0xA0 + index + seed).toByte() },
        hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
        iterationCount = 1_000,
        formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
    )

    private class FailingDataStore(
        private val failure: Throwable,
        private val failReads: Boolean = true,
        private val failWrites: Boolean = true,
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

    private companion object {
        val IV_KEY = byteArrayPreferencesKey("pin_record_iv")
        val CIPHERTEXT_KEY = byteArrayPreferencesKey("pin_record_ciphertext")
    }
}
