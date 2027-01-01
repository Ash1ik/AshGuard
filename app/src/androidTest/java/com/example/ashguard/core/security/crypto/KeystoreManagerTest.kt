package com.example.ashguard.core.security.crypto

import android.security.keystore.KeyExpiredException
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.security.InvalidAlgorithmParameterException
import java.security.KeyStore
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeystoreManagerTest {
    private lateinit var manager: KeystoreManager

    @Before
    fun setUp() {
        manager = KeystoreManager(TEST_ALIAS)
        manager.deleteKey()
    }

    @After
    fun tearDown() {
        runCatching { manager.deleteKey() }
    }

    @Test
    fun getOrCreateSecretKey_firstCallCreatesKeystoreKey() {
        assertFalse(keyStoreContainsTestAlias())

        val key = manager.getOrCreateSecretKey()

        assertTrue(keyStoreContainsTestAlias())
        assertEquals(KeyProperties.KEY_ALGORITHM_AES, key.algorithm)
        assertNull(key.encoded)
    }

    @Test
    fun getOrCreateSecretKey_subsequentCallsReuseExistingKey() {
        val firstKey = manager.getOrCreateSecretKey()
        val plaintext = "reuse check".toByteArray(Charsets.UTF_8)
        val (iv, ciphertext) = encrypt(firstKey, plaintext)

        val secondKey = manager.getOrCreateSecretKey()

        assertArrayEquals(plaintext, decrypt(secondKey, iv, ciphertext))
    }

    @Test
    fun getExistingSecretKey_whenMissing_returnsNullWithoutCreatingKey() {
        assertFalse(keyStoreContainsTestAlias())

        val existingKey = manager.getExistingSecretKey()

        assertNull(existingKey)
        assertFalse(keyStoreContainsTestAlias())
    }

    @Test
    fun getExistingSecretKey_whenPresent_returnsUsableExistingKey() {
        val createdKey = manager.getOrCreateSecretKey()
        val plaintext = "existing key check".toByteArray(Charsets.UTF_8)
        val (iv, ciphertext) = encrypt(createdKey, plaintext)

        val existingKey = manager.getExistingSecretKey()

        assertNotNull(existingKey)
        assertArrayEquals(plaintext, decrypt(existingKey!!, iv, ciphertext))
    }

    @Test
    fun keystoreKey_supportsAesGcmEncryptionAndDecryption() {
        val key = manager.getOrCreateSecretKey()
        val plaintext = "AshGuard AES-GCM test".toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(KeystoreManager.TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)

        assertEquals(plaintext.size + KeystoreManager.GCM_TAG_LENGTH_BITS / 8, ciphertext.size)
        assertArrayEquals(plaintext, decrypt(key, iv, ciphertext))

        val tampered = ciphertext.copyOf().also { bytes ->
            bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0x01).toByte()
        }
        assertThrows(AEADBadTagException::class.java) {
            decrypt(key, iv, tampered)
        }
    }

    @Test
    fun keystoreKey_usesRandomizedEncryptionAndRejectsCallerIvs() {
        val key = manager.getOrCreateSecretKey()
        val plaintext = "randomized encryption".toByteArray(Charsets.UTF_8)

        val (firstIv, firstCiphertext) = encrypt(key, plaintext)
        val (secondIv, secondCiphertext) = encrypt(key, plaintext)

        assertFalse(firstIv.contentEquals(secondIv))
        assertFalse(firstCiphertext.contentEquals(secondCiphertext))
        assertThrows(InvalidAlgorithmParameterException::class.java) {
            val cipher = Cipher.getInstance(KeystoreManager.TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                key,
                GCMParameterSpec(KeystoreManager.GCM_TAG_LENGTH_BITS, ByteArray(12)),
            )
        }
    }

    @Test
    fun deleteKey_allowsNewKeyToBeGenerated() {
        val oldKey = manager.getOrCreateSecretKey()
        val oldPlaintext = "old key data".toByteArray(Charsets.UTF_8)
        val (oldIv, oldCiphertext) = encrypt(oldKey, oldPlaintext)

        manager.deleteKey()

        assertFalse(keyStoreContainsTestAlias())
        val newKey = manager.getOrCreateSecretKey()
        assertTrue(keyStoreContainsTestAlias())

        // Ciphertext produced with the old key must not authenticate under the new key.
        assertThrows(AEADBadTagException::class.java) {
            decrypt(newKey, oldIv, oldCiphertext)
        }

        val newPlaintext = "new key data".toByteArray(Charsets.UTF_8)
        val (newIv, newCiphertext) = encrypt(newKey, newPlaintext)
        assertArrayEquals(newPlaintext, decrypt(newKey, newIv, newCiphertext))
    }

    @Test
    fun missingKey_deleteIsSafeAndGetOrCreateCreatesNewKey() {
        assertFalse(keyStoreContainsTestAlias())

        manager.deleteKey()

        assertFalse(keyStoreContainsTestAlias())
        val key = manager.getOrCreateSecretKey()
        assertTrue(keyStoreContainsTestAlias())
        val plaintext = "created after missing key".toByteArray(Charsets.UTF_8)
        val (iv, ciphertext) = encrypt(key, plaintext)
        assertArrayEquals(plaintext, decrypt(key, iv, ciphertext))
    }

    @Test
    fun expiredKey_failsOnUseAndRecoversAfterDeletion() {
        createExpiredTestKey()
        assertTrue(keyStoreContainsTestAlias())

        val expiredKey = manager.getOrCreateSecretKey()
        assertThrows(KeyExpiredException::class.java) {
            encrypt(expiredKey, "expired key use".toByteArray(Charsets.UTF_8))
        }
        assertTrue(keyStoreContainsTestAlias())

        manager.deleteKey()
        assertFalse(keyStoreContainsTestAlias())
        val recoveredKey = manager.getOrCreateSecretKey()
        assertTrue(keyStoreContainsTestAlias())
        val plaintext = "recovered key".toByteArray(Charsets.UTF_8)
        val (iv, ciphertext) = encrypt(recoveredKey, plaintext)
        assertArrayEquals(plaintext, decrypt(recoveredKey, iv, ciphertext))
    }

    @Test
    fun getOrCreateSecretKey_concurrentFirstCallsCreateOneUsableKey() {
        assertFalse(keyStoreContainsTestAlias())
        val threadCount = 8
        val ready = CountDownLatch(threadCount)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(threadCount)
        try {
            val futures = (1..threadCount).map {
                executor.submit<SecretKey> {
                    ready.countDown()
                    start.await(5, TimeUnit.SECONDS)
                    manager.getOrCreateSecretKey()
                }
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()

            val keys = futures.map { it.get(20, TimeUnit.SECONDS) }
            val plaintext = "concurrent key creation".toByteArray(Charsets.UTF_8)
            val (iv, ciphertext) = encrypt(keys.first(), plaintext)
            keys.forEach { key ->
                assertArrayEquals(plaintext, decrypt(key, iv, ciphertext))
            }
            assertTrue(keyStoreContainsTestAlias())
        } finally {
            executor.shutdownNow()
        }
    }

    private fun createExpiredTestKey() {
        val keySpec = KeyGenParameterSpec.Builder(
            TEST_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setKeyValidityEnd(Date(System.currentTimeMillis() - 60_000L))
            .build()
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE_PROVIDER,
        )
        keyGenerator.init(keySpec)
        keyGenerator.generateKey()
    }

    private fun keyStoreContainsTestAlias(): Boolean {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER)
            .apply { load(null) }
        return keyStore.containsAlias(TEST_ALIAS)
    }

    private fun encrypt(key: SecretKey, plaintext: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(KeystoreManager.TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return iv to ciphertext
    }

    private fun decrypt(key: SecretKey, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(KeystoreManager.TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(KeystoreManager.GCM_TAG_LENGTH_BITS, iv),
        )
        return cipher.doFinal(ciphertext)
    }

    private companion object {
        const val TEST_ALIAS = "ashguard_test_keystore_manager_key"
        const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
    }
}
