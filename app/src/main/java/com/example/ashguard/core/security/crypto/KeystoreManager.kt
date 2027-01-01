package com.example.ashguard.core.security.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.annotation.RequiresApi
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class KeystoreManager(
    private val alias: String = DEFAULT_KEY_ALIAS
) {

    // get existing AES key, if not found then create one
    fun getOrCreateSecretKey(): SecretKey = synchronized(KEY_OPERATION_LOCK) {
        getExistingSecretKey() ?: generateSecretKey()
    }

    // get existing AES key
    fun getExistingSecretKey(): SecretKey? = synchronized(KEY_OPERATION_LOCK) {
        try {
            val keyStore = loadKeyStore()
            keyStore.getKey(alias, null) as? SecretKey
        } catch (e: GeneralSecurityException) {
            throw KeystoreException(
                "Unable to retrieve Android Keystore key.",
                e
            )
        }
    }

    // generate AES key, preferring StrongBox only when the platform supports it.
    private fun generateSecretKey(): SecretKey {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return generateStrongBoxSecretKey()
            } catch (e: ProviderException) {
                // Some devices advertise API 28+ but do not have a usable StrongBox provider.
                // Fall back to standard AndroidKeyStore.
            } catch (e: GeneralSecurityException) {
                throw KeystoreException(
                    "Unable to generate StrongBox-backed AES key.",
                    e
                )
            }
        }

        return try {
            generateStandardSecretKey()
        } catch (e: GeneralSecurityException) {
            throw KeystoreException(
                "Unable to generate AES key.",
                e
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun generateStrongBoxSecretKey(): SecretKey {
        val keySpec = createKeySpecBuilder()
            .setIsStrongBoxBacked(true)
            .build()
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        keyGenerator.init(keySpec)
        return keyGenerator.generateKey()
    }

    private fun generateStandardSecretKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )

        keyGenerator.init(createKeySpecBuilder().build())
        return keyGenerator.generateKey()
    }

    private fun createKeySpecBuilder(): KeyGenParameterSpec.Builder =
        KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or
                KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(KEY_SIZE_BITS)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setRandomizedEncryptionRequired(true)

    // delete existing AES key
    fun deleteKey() {
        synchronized(KEY_OPERATION_LOCK) {
            try {
                val keyStore = loadKeyStore()

                if (keyStore.containsAlias(alias)) {
                    keyStore.deleteEntry(alias)
                }
            } catch (e: GeneralSecurityException) {
                throw KeystoreException(
                    "Unable to delete Android Keystore key.",
                    e
                )
            }
        }
    }

    // load keystore
    private fun loadKeyStore(): KeyStore {
        return try {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply {
                load(null)
            }
        } catch (e: GeneralSecurityException) {
            throw KeystoreException(
                "Unable to load Android Keystore.",
                e
            )
        } catch (e: IOException) {
            throw KeystoreException(
                "Unable to load Android Keystore.",
                e
            )
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"

        private val KEY_OPERATION_LOCK = Any()

        const val DEFAULT_KEY_ALIAS = "ashguard_master_key"

        const val KEY_SIZE_BITS = 256

        const val TRANSFORMATION = "AES/GCM/NoPadding"

        const val GCM_TAG_LENGTH_BITS = 128

        const val GCM_TAG_LENGTH_BYTES = GCM_TAG_LENGTH_BITS / 8

        const val GCM_IV_LENGTH_BYTES = 12
    }
}
