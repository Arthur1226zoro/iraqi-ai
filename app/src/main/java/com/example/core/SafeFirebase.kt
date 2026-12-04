package com.example.core

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase

object SafeFirebase {
    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context): Boolean {
        if (initialized) return true
        return try {
            val appContext = context.applicationContext
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                val defaultApp = FirebaseApp.initializeApp(appContext)
                if (defaultApp == null) {
                    val fallbackOptions = FirebaseOptions.Builder()
                        .setProjectId("iraqi-ai-local")
                        .setApplicationId("1:506154174676:android:0000000000000000")
                        .setApiKey("AIzaSyDummyFallbackKeyForInitOnly000000")
                        .build()
                    FirebaseApp.initializeApp(appContext, fallbackOptions)
                }
            }
            initialized = FirebaseApp.getApps(appContext).isNotEmpty()
            initialized
        } catch (_: Throwable) {
            false
        }
    }

    fun authOrNull(context: Context): FirebaseAuth? {
        return try {
            if (!ensureInitialized(context)) return null
            Firebase.auth
        } catch (_: Throwable) {
            null
        }
    }
}
