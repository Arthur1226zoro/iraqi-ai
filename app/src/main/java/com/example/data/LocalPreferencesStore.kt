package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiMood
import com.example.model.ExpertDomain
import com.example.model.IntegrationEndpoint
import com.example.model.VoiceProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.iraqiAiDataStore by preferencesDataStore(name = "iraqi_ai_prefs")

data class UserAppPreferences(
    val darkModeOverride: Boolean? = null,
    val isArabic: Boolean = true,
    val autoSpeak: Boolean = false,
    val webSearchEnabled: Boolean = true,
    val voiceProfile: VoiceProfile = VoiceProfile.WARM_BALANCED,
    val defaultMood: AiMood = AiMood.ADAPTIVE,
    val defaultDomain: ExpertDomain = ExpertDomain.GENERAL
)

class LocalPreferencesStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode_override")
        val IS_ARABIC = booleanPreferencesKey("is_arabic")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val WEB_SEARCH = booleanPreferencesKey("web_search_enabled")
        val VOICE_PROFILE = stringPreferencesKey("voice_profile")
        val DEFAULT_MOOD = stringPreferencesKey("default_mood")
        val DEFAULT_DOMAIN = stringPreferencesKey("default_domain")
    }

    val preferencesFlow: Flow<UserAppPreferences> = appContext.iraqiAiDataStore.data.map { prefs ->
        val darkOverride = when (prefs[Keys.DARK_MODE]) {
            "dark" -> true
            "light" -> false
            else -> null
        }
        UserAppPreferences(
            darkModeOverride = darkOverride,
            isArabic = prefs[Keys.IS_ARABIC] ?: true,
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: false,
            webSearchEnabled = prefs[Keys.WEB_SEARCH] ?: true,
            voiceProfile = VoiceProfile.fromRaw(prefs[Keys.VOICE_PROFILE]),
            defaultMood = AiMood.fromRaw(prefs[Keys.DEFAULT_MOOD]),
            defaultDomain = ExpertDomain.fromRaw(prefs[Keys.DEFAULT_DOMAIN])
        )
    }

    suspend fun setDarkMode(isDark: Boolean) {
        appContext.iraqiAiDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = if (isDark) "dark" else "light"
        }
    }

    suspend fun setIsArabic(arabic: Boolean) {
        appContext.iraqiAiDataStore.edit { prefs ->
            prefs[Keys.IS_ARABIC] = arabic
        }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        appContext.iraqiAiDataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK] = enabled
        }
    }

    suspend fun setWebSearchEnabled(enabled: Boolean) {
        appContext.iraqiAiDataStore.edit { prefs ->
            prefs[Keys.WEB_SEARCH] = enabled
        }
    }

    suspend fun setVoiceProfile(profile: VoiceProfile) {
        appContext.iraqiAiDataStore.edit { prefs ->
            prefs[Keys.VOICE_PROFILE] = profile.name
        }
    }

    suspend fun setDefaultMood(mood: AiMood) {
        appContext.iraqiAiDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_MOOD] = mood.name
        }
    }

    suspend fun setDefaultDomain(domain: ExpertDomain) {
        appContext.iraqiAiDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DOMAIN] = domain.name
        }
    }
}

/**
 * Hardware/AndroidKeyStore-backed AES-GCM encrypted local store for GitHub PATs and Webhook configs.
 * Credentials never leave the device except when explicitly confirmed by the user for an integration action.
 */
class LocalSecretStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "iraqi_ai_secure_integrations",
        Context.MODE_PRIVATE
    )

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(cipherText: String): String {
        if (cipherText.isEmpty()) return ""
        return try {
            val combined = Base64.decode(cipherText, Base64.NO_WRAP)
            val ivSize = combined[0].toInt()
            val iv = combined.copyOfRange(1, 1 + ivSize)
            val payload = combined.copyOfRange(1 + ivSize, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(payload), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun saveGitHubConfig(token: String, defaultRepo: String, defaultBranch: String) {
        prefs.edit()
            .putString(KEY_GH_TOKEN, encrypt(token.trim()))
            .putString(KEY_GH_REPO, defaultRepo.trim())
            .putString(KEY_GH_BRANCH, defaultBranch.trim().ifBlank { "main" })
            .apply()
    }

    fun loadGitHubToken(): String = decrypt(prefs.getString(KEY_GH_TOKEN, "").orEmpty())
    fun loadGitHubRepo(): String = prefs.getString(KEY_GH_REPO, "").orEmpty()
    fun loadGitHubBranch(): String = prefs.getString(KEY_GH_BRANCH, "main").orEmpty().ifBlank { "main" }

    fun clearGitHubConfig() {
        prefs.edit()
            .remove(KEY_GH_TOKEN)
            .remove(KEY_GH_REPO)
            .remove(KEY_GH_BRANCH)
            .apply()
    }

    fun saveEndpoints(endpoints: List<IntegrationEndpoint>) {
        val arr = JSONArray()
        endpoints.forEach { ep ->
            arr.put(JSONObject().apply {
                put("id", ep.id)
                put("name", ep.name)
                put("url", ep.url)
                put("method", ep.method)
                put("headersJson", ep.headersJson)
                put("defaultPayload", ep.defaultPayload)
            })
        }
        prefs.edit().putString(KEY_ENDPOINTS, encrypt(arr.toString())).apply()
    }

    fun loadEndpoints(): List<IntegrationEndpoint> {
        val raw = decrypt(prefs.getString(KEY_ENDPOINTS, "").orEmpty())
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                IntegrationEndpoint(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    url = obj.optString("url"),
                    method = obj.optString("method", "POST"),
                    headersJson = obj.optString("headersJson", "{}"),
                    defaultPayload = obj.optString("defaultPayload", "{}")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveVideoApiConfig(endpointUrl: String, apiKey: String) {
        prefs.edit()
            .putString(KEY_VIDEO_ENDPOINT, endpointUrl.trim())
            .putString(KEY_VIDEO_API_KEY, encrypt(apiKey.trim()))
            .apply()
    }

    fun loadVideoApiEndpoint(): String = prefs.getString(KEY_VIDEO_ENDPOINT, "").orEmpty()
    fun loadVideoApiKey(): String = decrypt(prefs.getString(KEY_VIDEO_API_KEY, "").orEmpty())

    fun clearVideoApiConfig() {
        prefs.edit()
            .remove(KEY_VIDEO_ENDPOINT)
            .remove(KEY_VIDEO_API_KEY)
            .apply()
    }

    private companion object {
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "iraqi_ai_local_secret_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_GH_TOKEN = "gh_token_enc"
        const val KEY_GH_REPO = "gh_default_repo"
        const val KEY_GH_BRANCH = "gh_default_branch"
        const val KEY_ENDPOINTS = "custom_endpoints_enc"
        const val KEY_VIDEO_ENDPOINT = "video_api_endpoint"
        const val KEY_VIDEO_API_KEY = "video_api_key_enc"
    }
}
