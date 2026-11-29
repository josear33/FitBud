package com.fitbud.core.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the SQLCipher database passphrase using an Android Keystore AES-256-GCM wrapping key.
 * Never logs key material or plaintext passphrases.
 */
@Singleton
class KeystorePassphraseManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        /**
         * Returns the raw 32-byte passphrase needed by SQLCipher.
         * Callers must zero the returned [ByteArray] immediately after constructing the DB factory.
         */
        @Synchronized
        fun getOrCreateDatabasePassphrase(): ByteArray {
            val secretKey = getOrCreateWrappingKey()
            val keyFile = File(context.noBackupFilesDir, PASSPHRASE_FILE_NAME)
            return if (keyFile.exists()) {
                decryptPassphrase(secretKey, keyFile.readBytes())
            } else {
                val freshPassphrase = ByteArray(PASSPHRASE_SIZE_BYTES)
                SecureRandom().nextBytes(freshPassphrase)
                val encryptedBlob = encryptPassphrase(secretKey, freshPassphrase)
                keyFile.writeBytes(encryptedBlob)
                freshPassphrase
            }
        }

        private fun getOrCreateWrappingKey(): SecretKey {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existingKey = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existingKey != null) {
                return existingKey
            }
            val keyGenerator =
                KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    ANDROID_KEYSTORE,
                )
            val spec =
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(AES_KEY_SIZE_BITS)
                    .build()
            keyGenerator.init(spec)
            return keyGenerator.generateKey()
        }

        private fun encryptPassphrase(
            key: SecretKey,
            passphrase: ByteArray,
        ): ByteArray {
            val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(passphrase)
            return ByteArray(1 + iv.size + ciphertext.size).apply {
                this[0] = iv.size.toByte()
                iv.copyInto(destination = this, destinationOffset = 1)
                ciphertext.copyInto(destination = this, destinationOffset = 1 + iv.size)
            }
        }

        private fun decryptPassphrase(
            key: SecretKey,
            blob: ByteArray,
        ): ByteArray {
            require(blob.size > 1) { "Corrupted passphrase storage blob" }
            val ivLength = blob[0].toInt() and BYTE_MASK
            require(blob.size > 1 + ivLength) { "Invalid IV length in passphrase blob" }
            val iv = blob.copyOfRange(1, 1 + ivLength)
            val ciphertext = blob.copyOfRange(1 + ivLength, blob.size)
            val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            return cipher.doFinal(ciphertext)
        }

        private companion object {
            const val ANDROID_KEYSTORE = "AndroidKeyStore"
            const val KEYSTORE_ALIAS = "fitbud_sqlcipher_master_key_v1"
            const val PASSPHRASE_FILE_NAME = "fitbud_db_key.enc"
            const val PASSPHRASE_SIZE_BYTES = 32
            const val AES_KEY_SIZE_BITS = 256
            const val GCM_TAG_LENGTH_BITS = 128
            const val GCM_TRANSFORMATION = "AES/GCM/NoPadding"
            const val BYTE_MASK = 0xFF
        }
    }
