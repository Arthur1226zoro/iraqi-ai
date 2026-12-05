package com.example.quota

import android.content.Context
import java.security.MessageDigest

/**
 * Local background quota accounting for Iraqi AI.
 *
 * Usage and cycle metadata are stored per local user. This manager exposes
 * no UI counters or reset-date presentation methods.
 *
 * IMPORTANT:
 * Local preferences are not tamper-proof. Enforce real usage limits and
 * billing on a trusted backend for production.
 */
class QuotaManager(
    context: Context,
    userId: String
) {
    enum class Feature(
        internal val storageKey: String,
        internal val limit: Long
    ) {
        CHAT("chat_used", 3_000_000_000L),
        IMAGE("image_used", 5_000_000_000L),
        VIDEO("video_used", 5_000_000_000L),
        VOICE("voice_used", 3_000_000_000L)
    }

    companion object {
        private const val CYCLE_DURATION_MS =
            5L * 24L * 60L * 60L * 1000L

        private const val KEY_CYCLE_END = "cycle_end_millis"
        private const val KEY_CYCLE_VERSION = "cycle_version"
        private const val CURRENT_CYCLE_VERSION = 1
        private const val PREFS_PREFIX = "iraqi_ai_quota_"
    }

    private val userScope = sha256(
        userId.trim().ifBlank { "local_guest" }
    ).take(32)

    private val preferences = context.applicationContext.getSharedPreferences(
        "$PREFS_PREFIX$userScope",
        Context.MODE_PRIVATE
    )

    init {
        synchronized(this) {
            ensureActiveCycle(System.currentTimeMillis())
        }
    }

    /**
     * Attempts to consume usage units from one feature.
     *
     * The caller must pass the actual measured/estimated token count.
     * The default amount of one is intended only for simple operation units,
     * not as an assertion that a request costs one model token.
     */
    @Synchronized
    fun tryConsume(
        feature: Feature,
        amount: Long = 1L
    ): Boolean {
        if (amount <= 0L) return false

        val now = System.currentTimeMillis()
        ensureActiveCycle(now)

        val used = preferences.getLong(feature.storageKey, 0L)
            .coerceAtLeast(0L)

        // Avoid overflow by checking the remaining capacity first.
        if (amount > feature.limit || used > feature.limit - amount) {
            return false
        }

        return preferences.edit()
            .putLong(feature.storageKey, used + amount)
            .commit()
    }

    fun tryConsumeChat(amount: Long = 1L): Boolean =
        tryConsume(Feature.CHAT, amount)

    fun tryConsumeImage(amount: Long = 1L): Boolean =
        tryConsume(Feature.IMAGE, amount)

    fun tryConsumeVideo(amount: Long = 1L): Boolean =
        tryConsume(Feature.VIDEO, amount)

    fun tryConsumeVoice(amount: Long = 1L): Boolean =
        tryConsume(Feature.VOICE, amount)

    /**
     * Creates a new five-day cycle when no cycle exists or the previous
     * cycle has expired. A new cycle starts when expiration is detected.
     */
    @Synchronized
    private fun ensureActiveCycle(now: Long) {
        val version = preferences.getInt(
            KEY_CYCLE_VERSION,
            CURRENT_CYCLE_VERSION
        )
        val cycleEnd = preferences.getLong(KEY_CYCLE_END, 0L)

        val uninitialized = cycleEnd <= 0L ||
            version != CURRENT_CYCLE_VERSION
        val expired = !uninitialized && now >= cycleEnd

        if (!uninitialized && !expired) return

        val newCycleEnd = safeAdd(now, CYCLE_DURATION_MS)
        val editor = preferences.edit()
            .putLong(KEY_CYCLE_END, newCycleEnd)
            .putInt(KEY_CYCLE_VERSION, CURRENT_CYCLE_VERSION)

        Feature.values().forEach { feature ->
            editor.putLong(feature.storageKey, 0L)
        }

        // Persist the reset before allowing a new consumption.
        editor.commit()
    }

    private fun safeAdd(first: Long, second: Long): Long {
        return if (first > Long.MAX_VALUE - second) {
            Long.MAX_VALUE
        } else {
            first + second
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
    }
}
