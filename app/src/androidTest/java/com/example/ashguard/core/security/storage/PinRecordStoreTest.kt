package com.example.ashguard.core.security.storage

import android.content.Context
import android.content.ContextWrapper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ashguard.core.security.crypto.KeystoreException
import com.example.ashguard.core.security.crypto.KeystoreManager
import com.example.ashguard.core.security.crypto.PinRecordCryptoException
import com.example.ashguard.core.security.model.PinSecurityRecord
import java.io.File
import java.security.KeyStore
import java.util.Date
import javax.crypto.AEADBadTagException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinRecordStoreTest {
    private lateinit var context: Context
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var keystoreManager: KeystoreManager
    private lateinit var store: PinRecordStore

    @Before
    fun setUp() {
        context = TemporaryDataStoreContext(
            ApplicationProvider.getApplicationContext(),
            testFilesDir,
        )
        dataStore = resolvePinSecurityDataStore(context)
        keystoreManager = KeystoreManager(TEST_KEY_ALIAS)
        keystoreManager.deleteKey()
        store = PinRecordStore(context, keystoreManager)

        runBlocking {
            dataStore.edit { preferences -> preferences.clear() }
        }
    }

    @After
    fun tearDown() {
        runCatching { keystoreManager.deleteKey() }
        if (::dataStore.isInitialized) {
            runBlocking {
                dataStore.edit { preferences -> preferences.clear() }
            }
        }
    }

    @Test
    fun savePinSecurityRecord_thenGet_returnsEqualRecord() {
        val original = createValidRecord()

        val retrieved = runBlocking {
            store.savePinSecurityRecord(original)
            store.getPinSecurityRecord()
        }

        assertEquals(original, retrieved)
        assertArrayEquals(original.salt, requireNotNull(retrieved).salt)
        assertArrayEquals(original.derivedPinHash, retrieved.derivedPinHash)
    }

    @Test
    fun savePinSecurityRecord_whenRecordAlreadyExists_throwsAndPreservesOriginal() {
        val original = createValidRecord(seed = 1)
        val replacement = createValidRecord(seed = 2)
        runBlocking {
            store.savePinSecurityRecord(original)
        }

        assertThrows(PinAlreadySetException::class.java) {
            runBlocking {
                store.savePinSecurityRecord(replacement)
            }
        }

        val retrieved = runBlocking { store.getPinSecurityRecord() }
        assertEquals(original, retrieved)
        assertArrayEquals(original.salt, requireNotNull(retrieved).salt)
        assertArrayEquals(original.derivedPinHash, retrieved.derivedPinHash)
    }

    @Test
    fun getPinSecurityRecord_whenNoRecordExists_returnsNullWithoutCreatingKey() {
        val retrieved = runBlocking { store.getPinSecurityRecord() }

        assertNull(retrieved)
        assertNull(keystoreManager.getExistingSecretKey())
    }

    @Test
    fun savePinSecurityRecord_whenKeyMissing_createsKey() {
        assertNull(keystoreManager.getExistingSecretKey())

        runBlocking {
            store.savePinSecurityRecord(createValidRecord())
        }

        assertNotNull(keystoreManager.getExistingSecretKey())
    }

    @Test
    fun getPinSecurityRecord_withExistingKey_usesExistingKeyWithoutReplacingIt() {
        runBlocking {
            store.savePinSecurityRecord(createValidRecord())
        }
        val creationDateBefore = keyCreationDate()

        val retrieved = runBlocking { store.getPinSecurityRecord() }

        assertNotNull(retrieved)
        assertNotNull(creationDateBefore)
        assertEquals(creationDateBefore, keyCreationDate())
    }

    @Test
    fun getPinSecurityRecord_whenKeyMissing_throwsKeystoreExceptionWithoutCreatingNewKey() {
        runBlocking {
            store.savePinSecurityRecord(createValidRecord())
        }
        keystoreManager.deleteKey()
        assertNull(keystoreManager.getExistingSecretKey())

        assertThrows(KeystoreException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        assertNull(keystoreManager.getExistingSecretKey())
    }

    @Test
    fun getPinSecurityRecord_corruptedCiphertext_throwsDomainCryptoException() {
        runBlocking {
            store.savePinSecurityRecord(createValidRecord())
            dataStore.edit { preferences ->
                val ciphertext = requireNotNull(preferences[CIPHERTEXT_KEY])
                val tamperedCiphertext = ciphertext.copyOf()
                tamperedCiphertext[tamperedCiphertext.lastIndex] =
                    (tamperedCiphertext[tamperedCiphertext.lastIndex].toInt() xor 0x01).toByte()
                preferences[CIPHERTEXT_KEY] = tamperedCiphertext
            }
        }

        val thrown = assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }
        assertTrue(thrown.cause is AEADBadTagException)
    }

    @Test
    fun getPinSecurityRecord_wrongKeystoreKey_throwsDomainCryptoException() {
        runBlocking {
            store.savePinSecurityRecord(createValidRecord())
        }
        keystoreManager.deleteKey()
        assertNotNull(keystoreManager.getOrCreateSecretKey())

        val thrown = assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }
        assertTrue(thrown.cause is AEADBadTagException)
    }

    @Test
    fun getPinSecurityRecord_onlyIvPresent_throwsIncompleteRecordException() {
        val iv = ByteArray(12) { 5 }
        runBlocking {
            dataStore.edit { preferences -> preferences[IV_KEY] = iv }
        }

        assertThrows(PinIncompleteRecordException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        val preferences = runBlocking { dataStore.data.first() }
        assertArrayEquals(iv, preferences[IV_KEY])
        assertNull(preferences[CIPHERTEXT_KEY])
    }

    @Test
    fun getPinSecurityRecord_onlyCiphertextPresent_throwsIncompleteRecordException() {
        val ciphertext = ByteArray(32) { 7 }
        runBlocking {
            dataStore.edit { preferences -> preferences[CIPHERTEXT_KEY] = ciphertext }
        }

        assertThrows(PinIncompleteRecordException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }

        val preferences = runBlocking { dataStore.data.first() }
        assertNull(preferences[IV_KEY])
        assertArrayEquals(ciphertext, preferences[CIPHERTEXT_KEY])
    }

    @Test
    fun getPinSecurityRecord_malformedIv_throwsDomainCryptoException() {
        runBlocking {
            dataStore.edit { preferences ->
                preferences[IV_KEY] = ByteArray(8) { 1 }
                preferences[CIPHERTEXT_KEY] = ByteArray(32) { 2 }
            }
        }

        assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }
    }

    @Test
    fun getPinSecurityRecord_shortCiphertext_throwsDomainCryptoException() {
        runBlocking {
            dataStore.edit { preferences ->
                preferences[IV_KEY] = ByteArray(12) { 1 }
                preferences[CIPHERTEXT_KEY] = ByteArray(
                    KeystoreManager.GCM_TAG_LENGTH_BYTES - 1
                ) { 2 }
            }
        }

        assertThrows(PinRecordCryptoException::class.java) {
            runBlocking { store.getPinSecurityRecord() }
        }
    }

    @Test
    fun savePinSecurityRecord_storesOnlyIvAndCiphertextInTemporaryDataStore() {
        val record = createValidRecord()

        runBlocking {
            store.savePinSecurityRecord(record)
            val preferences = dataStore.data.first()

            assertEquals(
                setOf(IV_KEY.name, CIPHERTEXT_KEY.name),
                preferences.asMap().keys.map { key -> key.name }.toSet(),
            )
            val iv = requireNotNull(preferences[IV_KEY])
            val ciphertext = requireNotNull(preferences[CIPHERTEXT_KEY])
            assertEquals(12, iv.size)
            assertFalse(ciphertext.containsSubsequence(record.salt))
            assertFalse(ciphertext.containsSubsequence(record.derivedPinHash))
            assertTrue(
                File(testFilesDir, "datastore/pin_security_records.preferences_pb").exists(),
            )
        }
    }

    private fun createValidRecord(seed: Int = 1): PinSecurityRecord =
        PinSecurityRecord(
            salt = ByteArray(16) { index -> (index + seed).toByte() },
            derivedPinHash = ByteArray(32) { index -> (0xA0 + index + seed).toByte() },
            hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            iterationCount = VALID_ITERATION_COUNT,
            formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
        )

    private fun keyCreationDate(): Date? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
        keyStore.load(null)
        return keyStore.getCreationDate(TEST_KEY_ALIAS)
    }

    @Suppress("UNCHECKED_CAST")
    private fun resolvePinSecurityDataStore(context: Context): DataStore<Preferences> {
        val accessor = Class.forName(
            "com.example.ashguard.core.security.storage.PinRecordStoreKt"
        )
            .getDeclaredMethod("access\$getPinSecurityDataStore", Context::class.java)
        return accessor.invoke(null, context) as DataStore<Preferences>
    }

    private fun ByteArray.containsSubsequence(sequence: ByteArray): Boolean {
        if (sequence.isEmpty()) return true
        if (sequence.size > size) return false
        return (0..size - sequence.size).any { start ->
            sequence.indices.all { offset -> this[start + offset] == sequence[offset] }
        }
    }

    private class TemporaryDataStoreContext(
        base: Context,
        private val filesDirectory: File,
    ) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getFilesDir(): File = filesDirectory
    }

    private companion object {
        const val TEST_KEY_ALIAS = "ashguard_pin_record_store_test_key"
        const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val VALID_ITERATION_COUNT = 600_000

        val IV_KEY = byteArrayPreferencesKey("pin_record_iv")
        val CIPHERTEXT_KEY = byteArrayPreferencesKey("pin_record_ciphertext")

        lateinit var testFilesDir: File

        @JvmStatic
        @BeforeClass
        fun createTemporaryFilesDirectory() {
            val baseContext = ApplicationProvider.getApplicationContext<Context>()
            testFilesDir = File(
                baseContext.cacheDir,
                "pin_record_store_test_${System.nanoTime()}",
            )
            check(testFilesDir.mkdirs()) {
                "Unable to create temporary PIN record test directory."
            }
        }

        @JvmStatic
        @AfterClass
        fun deleteTemporaryFilesDirectory() {
            testFilesDir.deleteRecursively()
        }
    }
}
