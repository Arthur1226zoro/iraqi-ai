package com.example.security

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Per-user local encryption utilities.
 *
 * Encryption keys are generated and retained by Android Keystore.
 * Only ciphertext is stored in app preferences; raw key material is never
 * written to preferences or embedded in source code.
 *
 * This protects app-managed local data. It is not a guarantee that the
 * entire device is protected against compromise.
 */
class SecurityShieldManager(
    context: Context,
    userId: String
) {
    private val appContext = context.applicationContext

    private val userScope = sha256(
        userId.trim().ifBlank { "local_guest" }
    ).take(32)

    private val keyAlias = "iraqi_ai_shield_$userScope"

    private val preferences = appContext.getSharedPreferences(
        "iraqi_ai_security_$userScope",
        Context.MODE_PRIVATE
    )

    companion object {
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val KEY_SIZE_BITS = 256
        private const val PROFILE_ID_KEY = "encrypted_shield_profile_id"
        private const val GCM_IV_LENGTH_BYTES = 12
    }

    private val secureRandom = SecureRandom()

    /**
     * Initializes this user's Keystore key and encrypted local profile.
     */
    @Synchronized
    fun initialize(): Boolean = try {
        getOrCreateSecretKey()
        getOrCreateShieldId()
        true
    } catch (_: Exception) {
        false
    }

    /**
     * Returns a stable random profile identifier for this app installation
     * and user. Keep it internal; do not display it in the UI.
     */
    @Synchronized
    fun getOrCreateShieldId(): String {
        val storedCiphertext = preferences.getString(PROFILE_ID_KEY, null)

        if (!storedCiphertext.isNullOrBlank()) {
            val decrypted = decryptString(storedCiphertext)
            if (!decrypted.isNullOrBlank()) return decrypted
        }

        val generatedId = generateRandomId()
        val encryptedId = encryptString(generatedId)
            ?: throw IllegalStateException("Unable to encrypt security profile")

        val saved = preferences.edit()
            .putString(PROFILE_ID_KEY, encryptedId)
            .commit()

        if (!saved) {
            throw IllegalStateException("Unable to save security profile")
        }

        return generatedId
    }

    /**
     * Encrypts UTF-8 text using AES-256-GCM.
     * Output format: Base64(12-byte IV || ciphertext || authentication tag).
     */
    @Synchronized
    fun encryptString(plainText: String): String? {
        if (plainText.isEmpty()) return null

        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            cipher.updateAAD(userScope.toByteArray(Charsets.UTF_8))

            val encrypted = cipher.doFinal(
                plainText.toByteArray(Charsets.UTF_8)
            )
            val iv = cipher.iv ?: return null

            if (iv.size != GCM_IV_LENGTH_BYTES) return null

            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)

            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Decrypts a value produced by encryptString().
     * Returns null if data is malformed, corrupted, or unauthenticated.
     */
    @Synchronized
    fun decryptString(encryptedText: String): String? {
        if (encryptedText.isBlank()) return null

        return try {
            val combined = Base64.decode(encryptedText, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return null

            val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(
                GCM_IV_LENGTH_BYTES,
                combined.size
            )

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            )
            cipher.updateAAD(userScope.toByteArray(Charsets.UTF_8))

            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Allows only HTTPS URLs with a host and without embedded credentials.
     */
    fun isSafeExternalUrl(value: String): Boolean {
        return try {
            val uri = Uri.parse(value.trim())
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Validates that a file is a regular file inside a trusted directory.
     * Pass a directory selected/created by the app as allowedRoot.
     */
    fun isSafeLocalFile(
        file: File,
        allowedRoot: File,
        maxSizeBytes: Long = 50L * 1024L * 1024L
    ): Boolean {
        return try {
            if (!file.exists() || !file.isFile) return false
            if (maxSizeBytes <= 0L || file.length() <= 0L ||
                file.length() > maxSizeBytes
            ) {
                return false
            }

            val rootPath = allowedRoot.canonicalFile.path
            val filePath = file.canonicalFile.path
            val requiredPrefix = rootPath + File.separator

            filePath.startsWith(requiredPrefix)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Computes SHA-256 only after validating the file against an allowed root.
     * A digest is useful for comparison, but is not proof of safety by itself.
     */
    fun sha256File(
        file: File,
        allowedRoot: File,
        maxSizeBytes: Long = 50L * 1024L * 1024L
    ): String? {
        if (!isSafeLocalFile(file, allowedRoot, maxSizeBytes)) return null

        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count > 0) digest.update(buffer, 0, count)
                }
            }

            digest.digest().joinToString("") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Safe, non-sensitive status for optional settings UI.
     */
    fun getProtectionStatus(): String {
        return if (initialize()) "protected" else "unavailable"
    }

    @Synchronized
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply {
            load(null)
        }

        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEY_STORE
        )

        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()

        generator.init(spec)
        return generator.generateKey()
    }

    private fun generateRandomId(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)

        return Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
    }
}
