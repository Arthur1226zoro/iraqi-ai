package com.example.core

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth

/**
 * Initializes Firebase only from the real google-services.json configuration.
 *
 * Never fabricate Firebase project identifiers or ship a placeholder API key:
 * doing so creates an app that builds but cannot authenticate with Firebase.
 */
object SafeFirebase {
    @Volatile
    private var initialized = false

    @Synchronized
    fun ensureInitialized(context: Context): Boolean {
        val appContext = context.applicationContext

        return try {
            val existingApps = FirebaseApp.getApps(appContext)
            if (existingApps.isNotEmpty()) {
                initialized = true
                return true
            }

            val configuredApp = FirebaseApp.initializeApp(appContext)
            initialized = configuredApp != null
            initialized
        } catch (_: Exception) {
            initialized = false
            false
        }
    }

    fun authOrNull(context: Context): FirebaseAuth? {
        return try {
            if (!ensureInitialized(context)) return null
            FirebaseAuth.getInstance()
        } catch (_: Exception) {
            null
        }
    }
}
