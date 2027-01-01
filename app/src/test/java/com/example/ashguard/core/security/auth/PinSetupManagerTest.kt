package com.example.ashguard.core.security.auth

import com.example.ashguard.core.security.crypto.KeystoreException
import com.example.ashguard.core.security.crypto.PinHasher
import com.example.ashguard.core.security.crypto.SaltGenerator
import com.example.ashguard.core.security.model.PinSecurityRecord
import com.example.ashguard.core.security.storage.PinAlreadySetException
import com.example.ashguard.core.security.storage.PinRecordStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PinSetupManagerTest {
    private lateinit var saltGenerator: SaltGenerator
    private lateinit var pinHasher: PinHasher
    private lateinit var pinRecordStore: PinRecordStore
    private lateinit var setupManager: PinSetupManager

    private val generatedSalt = ByteArray(16) { index -> (index + 1).toByte() }
    private val generatedHash = ByteArray(32) { index -> (0xA0 + index).toByte() }

    @Before
    fun setUp() {
        saltGenerator = mockk()
        pinHasher = mockk()
        pinRecordStore = mockk()
        coEvery { pinRecordStore.hasPinSecurityRecord() } returns false
        every { pinHasher.iterationCount } returns TEST_ITERATION_COUNT
        setupManager = PinSetupManager(
            saltGenerator = saltGenerator,
            pinHasher = pinHasher,
            pinRecordStore = pinRecordStore,
            workDispatcher = Dispatchers.Unconfined,
        )
    }

    @Test
    fun setupPin_generatesSalt() = runTest {
        stubSuccessfulSetup()

        setupManager.setupPin(VALID_PIN)

        verify(exactly = 1) { saltGenerator.generate() }
    }

    @Test
    fun setupPin_passesEnteredPinAndGeneratedSaltToPinHasher() = runTest {
        stubSuccessfulSetup()

        setupManager.setupPin(VALID_PIN)

        verify(exactly = 1) {
            pinHasher.hash(
                pin = VALID_PIN,
                salt = generatedSalt,
            )
        }
    }

    @Test
    fun setupPin_createsPinSecurityRecordWithExpectedFields() = runTest {
        stubSaltAndHash()
        val savedRecord = slot<PinSecurityRecord>()
        coEvery { pinRecordStore.savePinSecurityRecord(capture(savedRecord)) } returns Unit

        setupManager.setupPin(VALID_PIN)

        val record = savedRecord.captured
        assertArrayEquals(generatedSalt, record.salt)
        assertArrayEquals(generatedHash, record.derivedPinHash)
        assertEquals(
            PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            record.hashAlgorithm,
        )
        assertEquals(TEST_ITERATION_COUNT, record.iterationCount)
        assertEquals(PinSecurityRecord.CURRENT_FORMAT_VERSION, record.formatVersion)
    }

    @Test
    fun setupPin_savesExpectedRecordExactlyOnce() = runTest {
        stubSaltAndHash()
        val savedRecord = slot<PinSecurityRecord>()
        coEvery { pinRecordStore.savePinSecurityRecord(capture(savedRecord)) } returns Unit
        val expectedRecord = PinSecurityRecord(
            salt = generatedSalt,
            derivedPinHash = generatedHash,
            hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
            iterationCount = TEST_ITERATION_COUNT,
            formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
        )

        setupManager.setupPin(VALID_PIN)

        coVerify(exactly = 1) {
            pinRecordStore.savePinSecurityRecord(expectedRecord)
        }
        assertEquals(expectedRecord, savedRecord.captured)
    }

    @Test
    fun setupPin_whenPinAlreadyExists_throwsWithoutGeneratingSaltOrHashing() {
        coEvery { pinRecordStore.hasPinSecurityRecord() } returns true

        val thrown = assertThrows(PinAlreadySetException::class.java) {
            runTest {
                setupManager.setupPin(VALID_PIN)
            }
        }

        assertEquals("A PIN is already configured.", thrown.message)
        coVerify(exactly = 1) { pinRecordStore.hasPinSecurityRecord() }
        verify(exactly = 0) { saltGenerator.generate() }
        verify(exactly = 0) { pinHasher.hash(any(), any()) }
        coVerify(exactly = 0) { pinRecordStore.savePinSecurityRecord(any()) }
    }

    @Test
    fun setupPin_whenHashingThrows_propagatesExceptionAndDoesNotSave() {
        every { saltGenerator.generate() } returns generatedSalt
        coEvery { pinRecordStore.savePinSecurityRecord(any()) } returns Unit
        val failure = IllegalArgumentException("PIN must contain exactly 6 numeric digits.")
        every { pinHasher.hash(VALID_PIN, generatedSalt) } throws failure

        val thrown = assertThrows(IllegalArgumentException::class.java) {
            runTest {
                setupManager.setupPin(VALID_PIN)
            }
        }

        assertSame(failure, thrown)
        coVerify(exactly = 0) {
            pinRecordStore.savePinSecurityRecord(any())
        }
    }

    @Test
    fun setupPin_clearsDerivedHashReturnedByHasherAfterSuccessfulSave() = runTest {
        val returnedHash = generatedHash.copyOf()
        every { saltGenerator.generate() } returns generatedSalt
        every { pinHasher.hash(VALID_PIN, generatedSalt) } returns returnedHash
        coEvery { pinRecordStore.savePinSecurityRecord(any()) } returns Unit

        setupManager.setupPin(VALID_PIN)

        assertTrue(returnedHash.all { it == 0.toByte() })
    }

    @Test
    fun setupPin_clearsDerivedHashReturnedByHasherWhenSaveFails() {
        val returnedHash = generatedHash.copyOf()
        every { saltGenerator.generate() } returns generatedSalt
        every { pinHasher.hash(VALID_PIN, generatedSalt) } returns returnedHash
        coEvery { pinRecordStore.savePinSecurityRecord(any()) } throws
            KeystoreException("Unable to store PIN record.")

        assertThrows(KeystoreException::class.java) {
            runTest {
                setupManager.setupPin(VALID_PIN)
            }
        }

        assertTrue(returnedHash.all { it == 0.toByte() })
    }

    @Test
    fun setupPin_whenStorageThrows_propagatesException() {
        every { saltGenerator.generate() } returns generatedSalt
        every { pinHasher.hash(VALID_PIN, generatedSalt) } answers {
            generatedHash.copyOf()
        }
        val failure = KeystoreException("Unable to store PIN record.")
        coEvery { pinRecordStore.savePinSecurityRecord(any()) } throws failure

        val thrown = assertThrows(KeystoreException::class.java) {
            runTest {
                setupManager.setupPin(VALID_PIN)
            }
        }

        assertSame(failure, thrown)
        verify(exactly = 1) {
            pinHasher.hash(VALID_PIN, generatedSalt)
        }
        coVerify(exactly = 1) {
            pinRecordStore.savePinSecurityRecord(any())
        }
    }

    private fun stubSuccessfulSetup() {
        stubSaltAndHash()
        coEvery { pinRecordStore.savePinSecurityRecord(any()) } returns Unit
    }

    private fun stubSaltAndHash() {
        every { saltGenerator.generate() } returns generatedSalt
        every { pinHasher.hash(VALID_PIN, generatedSalt) } answers {
            generatedHash.copyOf()
        }
    }

    private companion object {
        const val VALID_PIN = "246810"
        const val TEST_ITERATION_COUNT = 2_000
    }
}
