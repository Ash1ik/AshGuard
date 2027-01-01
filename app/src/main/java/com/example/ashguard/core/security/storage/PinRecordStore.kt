package com.example.ashguard.core.security.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.ashguard.core.security.PinSecurityException
import com.example.ashguard.core.security.crypto.KeystoreException
import com.example.ashguard.core.security.crypto.KeystoreManager
import com.example.ashguard.core.security.crypto.PinRecordCryptoException
import com.example.ashguard.core.security.model.PinSecurityRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal const val PIN_RECORD_DATASTORE_NAME = "pin_security_records"

// create DataStore
private val Context.pinSecurityDataStore by preferencesDataStore(
    name = PIN_RECORD_DATASTORE_NAME
)

// generate preference key in DataStore
private object PinRecordKeys {

    val IV = byteArrayPreferencesKey("pin_record_iv")

    val CIPHERTEXT = byteArrayPreferencesKey(
        "pin_record_ciphertext"
    )
}

class PinRecordStore(
    private val dataStore: DataStore<Preferences>,
    private val keystoreManager: KeystoreManager,
) {
    constructor(
        context: Context,
        keystoreManager: KeystoreManager,
    ) : this(
        dataStore = context.pinSecurityDataStore,
        keystoreManager = keystoreManager,
    )

    private data class EncryptedPayload(
        val iv: ByteArray,
        val ciphertext: ByteArray
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as EncryptedPayload

            if (!iv.contentEquals(other.iv)) return false
            if (!ciphertext.contentEquals(other.ciphertext)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = iv.contentHashCode()
            result = 31 * result + ciphertext.contentHashCode()
            return result
        }
    }

    private suspend fun readPreferences(): Preferences {
        return try {
            dataStore.data.first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: PinSecurityException) {
            throw e
        } catch (e: Exception) {
            throw PinRecordStorageException(
                "Unable to read PIN security storage.",
                e,
            )
        }
    }

    private suspend fun saveEncryptedPayload(
        payload: EncryptedPayload
    ) {
        try {
            dataStore.edit { preferences ->
                if (preferences.hasStoredPinRecord()) {
                    throw PinAlreadySetException()
                }
                preferences[PinRecordKeys.IV] = payload.iv
                preferences[PinRecordKeys.CIPHERTEXT] = payload.ciphertext
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PinSecurityException) {
            throw e
        } catch (e: Exception) {
            throw PinRecordStorageException(
                "Unable to write PIN security storage.",
                e,
            )
        }
    }

    private fun Preferences.hasStoredPinRecord(): Boolean {
        return this[PinRecordKeys.IV] != null ||
            this[PinRecordKeys.CIPHERTEXT] != null
    }

    suspend fun hasPinSecurityRecord(): Boolean {
        return readPreferences().hasStoredPinRecord()
    }

    // get encrypted payload (IV and CIPHERTEXT) from DataStore
    private suspend fun getEncryptedPayload(): EncryptedPayload? {
        val preferences = readPreferences()

        val iv = preferences[PinRecordKeys.IV]
        val ciphertext = preferences[PinRecordKeys.CIPHERTEXT]

        if (iv == null && ciphertext == null) {
            return null
        }
        if (iv == null || ciphertext == null) {
            throw PinIncompleteRecordException()
        }

        return EncryptedPayload(
            iv = iv,
            ciphertext = ciphertext
        )
    }

    // decrypt ciphertext to get plaintext as ByteArray that includes old SALT, HASH and ITERATION_VALUE
    private suspend fun decryptStoredPayload(): ByteArray? {

        val encryptedPayload = getEncryptedPayload() ?: return null
        validateEncryptedPayload(encryptedPayload)

        val secretKey = keystoreManager.getExistingSecretKey()
            ?: throw KeystoreException(
                "PIN record exists but encryption key is missing."
            )

        return decrypt(
            encryptedPayload,
            secretKey
        )
    }

    private fun validateEncryptedPayload(encryptedPayload: EncryptedPayload) {
        if (encryptedPayload.iv.size != KeystoreManager.GCM_IV_LENGTH_BYTES) {
            throw PinRecordCryptoException(
                "Invalid AES-GCM IV length in stored PIN record."
            )
        }
        if (encryptedPayload.ciphertext.size < KeystoreManager.GCM_TAG_LENGTH_BYTES) {
            throw PinRecordCryptoException(
                "Stored PIN record ciphertext is shorter than the authentication tag."
            )
        }
    }

    // encrypt the plaintext that includes SALT,HASH and ITERATION_VALUE
    private fun encrypt(
        plainText: ByteArray,
        secretKey: SecretKey
    ): EncryptedPayload {
        try {
            val cipher = Cipher.getInstance(
                KeystoreManager.TRANSFORMATION
            )

            // Initialize encryption using AES Key.
            // Android generates a random IV automatically
            cipher.init(
                Cipher.ENCRYPT_MODE,
                secretKey
            )

            // Retrieve the generated IV.
            val iv = cipher.iv
            if (iv.size != KeystoreManager.GCM_IV_LENGTH_BYTES) {
                throw PinRecordCryptoException(
                    "Unexpected AES-GCM IV length while encrypting PIN record."
                )
            }

            // Encrypt the original data.
            // Output contains ciphertext + authentication tag.
            val ciphertext = cipher.doFinal(plainText)

            return EncryptedPayload(
                iv = iv,
                ciphertext = ciphertext
            )
        } catch (e: PinSecurityException) {
            throw e
        } catch (e: GeneralSecurityException) {
            throw PinRecordCryptoException(
                "Unable to encrypt PIN security record.",
                e,
            )
        } catch (e: IllegalArgumentException) {
            throw PinRecordCryptoException(
                "Unable to encrypt PIN security record.",
                e,
            )
        }
    }

    // Decrypt the ciphertext
    private fun decrypt(
        encryptedPayload: EncryptedPayload,
        secretKey: SecretKey
    ): ByteArray {
        validateEncryptedPayload(encryptedPayload)

        try {
            val cipher = Cipher.getInstance(
                KeystoreManager.TRANSFORMATION
            )

            // Initialize decryption using the existing AES Key and IV.
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey,
                GCMParameterSpec(
                    KeystoreManager.GCM_TAG_LENGTH_BITS,
                    encryptedPayload.iv
                )
            )

            return cipher.doFinal(encryptedPayload.ciphertext)
        } catch (e: GeneralSecurityException) {
            throw PinRecordCryptoException(
                "Unable to decrypt PIN security record.",
                e,
            )
        } catch (e: IllegalArgumentException) {
            throw PinRecordCryptoException(
                "Unable to decrypt PIN security record.",
                e,
            )
        }
    }

    suspend fun savePinSecurityRecord(
        record: PinSecurityRecord
    ) {
        // Refuse to replace an existing PIN record.
        // The DataStore edit below repeats this check atomically.
        if (hasPinSecurityRecord()) {
            throw PinAlreadySetException()
        }

        // Step 1: Convert record into ByteArray
        val plainText = PinSecurityRecordCodec.encode(record)
        try {
            // Step 2: Get existing AES key or create one
            val secretKey = keystoreManager.getOrCreateSecretKey()

            // Step 3: Encrypt plaintext
            val encryptedPayload = encrypt(
                plainText = plainText,
                secretKey = secretKey
            )

            // Step 4: Save IV and ciphertext
            saveEncryptedPayload(encryptedPayload)
        } finally {
            plainText.fill(0)
        }
    }

    suspend fun getPinSecurityRecord(): PinSecurityRecord? {

        // Step 1: Decrypt stored payload
        val plainText = decryptStoredPayload() ?: return null
        try {
            // Step 2: Decode plaintext ByteArray
            return PinSecurityRecordCodec.decode(plainText)
        } finally {
            plainText.fill(0)
        }
    }
}
