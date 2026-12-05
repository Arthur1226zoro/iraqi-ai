package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.SafeFirebase
import com.example.core.configureAppCheck
import com.example.data.LocalPreferencesStore
import com.example.data.UserAppPreferences
import com.example.ui.screens.IraqiAiWorkspace
import com.example.ui.theme.IraqiAiTheme
import com.example.viewmodel.IraqiAiViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.ai.AttachmentProcessor
import com.example.ai.IraqiAiEngine
import com.example.voice.VoiceAssistantManager
import com.example.data.IraqiAiDataStoreContract
import com.example.data.IraqiAiRepository
import com.example.data.LocalGuestRepository
import com.example.data.LocalSecretStore
import com.example.integrations.GitHubAndWebhookBridge

internal fun FirebaseAuth?.safeAuthStateFlow(): Flow<FirebaseUser?> {
    val authInstance = this ?: return flowOf(null)
    return callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        try {
            authInstance.addAuthStateListener(listener)
            trySend(authInstance.currentUser)
        } catch (_: Throwable) {
            trySend(null)
        }
        awaitClose {
            try {
                authInstance.removeAuthStateListener(listener)
            } catch (_: Throwable) {
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SafeFirebase.ensureInitialized(this)

        try {
            configureAppCheck(this, intent)
        } catch (_: Throwable) {
        }

        enableEdgeToEdge()
        setContent {
            IraqiAiRoot()
        }
    }
}

@Composable
private fun IraqiAiRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val prefsStore = remember { LocalPreferencesStore(app) }
    val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserAppPreferences())
    val scope = rememberCoroutineScope()

    val isDarkTheme = prefs.darkModeOverride ?: isSystemInDarkTheme()
    val authClient = remember(app) { SafeFirebase.authOrNull(app) }

    val currentUser by remember(authClient) {
        try {
            authClient.safeAuthStateFlow()
        } catch (_: Throwable) {
            flowOf(null)
        }
    }.collectAsStateWithLifecycle(
        initialValue = try {
            authClient?.currentUser
        } catch (_: Throwable) {
            null
        }
    )

    IraqiAiTheme(darkTheme = isDarkTheme) {
        val user = currentUser
        val activeUid = user?.uid ?: "guest"
        val isGuestMode = user == null
            key(activeUid) {
                val vm: IraqiAiViewModel = viewModel(
                    key = activeUid,
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            val aiEngine = IraqiAiEngine()
                            val localGuestRepo = LocalGuestRepository(app)
                            val activeRepo: IraqiAiDataStoreContract = if (isGuestMode) {
                                localGuestRepo
                            } else {
                                IraqiAiRepository(app)
                            }
                            return IraqiAiViewModel(
                                app = app,
                                currentUserId = activeUid,
                                isGuestMode = isGuestMode,
                                repository = activeRepo,
                                localGuestRepo = localGuestRepo,
                                preferencesStore = LocalPreferencesStore(app),
                                secretStore = LocalSecretStore(app),
                                aiEngine = aiEngine,
                                attachmentProcessor = AttachmentProcessor(app, aiEngine),
                                voiceManager = VoiceAssistantManager(app),
                                integrationsBridge = GitHubAndWebhookBridge()
                            ) as T
                        }
                    }
                )

            IraqiAiWorkspace(
                viewModel = vm,
                userEmail = user?.email.orEmpty(),
                isDarkTheme = isDarkTheme
            )
        }
    }
}
