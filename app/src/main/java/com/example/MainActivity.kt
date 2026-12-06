package com.example

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.SafeFirebase
import com.example.core.configureAppCheck
import com.example.core.requestDebugAppCheckToken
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
    private var debugAppCheckToken by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SafeFirebase.ensureInitialized(this)

        configureAppCheck(this, intent)

        // The debug secret is generated/loaded only by the Debug provider.
        // Never request or expose it from a Release build.
        if (BuildConfig.DEBUG) {
            requestDebugAppCheckToken(this) { token ->
                runOnUiThread { debugAppCheckToken = token }
            }
        }

        enableEdgeToEdge()
        setContent {
            IraqiAiRoot(
                debugAppCheckToken = debugAppCheckToken,
                onDismissDebugAppCheckToken = { debugAppCheckToken = null }
            )
        }
    }
}

@Composable
private fun IraqiAiRoot(
    debugAppCheckToken: String?,
    onDismissDebugAppCheckToken: () -> Unit
) {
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

        if (BuildConfig.DEBUG && !debugAppCheckToken.isNullOrBlank()) {
            DebugAppCheckTokenDialog(
                token = debugAppCheckToken,
                onDismiss = onDismissDebugAppCheckToken
            )
        }
    }
}

@Composable
private fun DebugAppCheckTokenDialog(
    token: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = java.util.Locale.getDefault().language == "ar"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isArabic) "رمز Firebase App Check — وضع التطوير" else "Firebase App Check — Debug token")
        },
        text = {
            Column {
                Text(
                    if (isArabic) {
                        "انسخ هذا الرمز وأضفه إلى قائمة Debug tokens في Firebase Console لمشروع iraqi-e740b."
                    } else {
                        "Copy this token and register it under Firebase Console → App Check → Manage debug tokens for project iraqi-e740b."
                    }
                )
                Spacer(Modifier.height(12.dp))
                SelectionContainer {
                    Text(
                        text = token,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (isArabic) {
                        "تنبيه: هذا الرمز يمنح وصولاً للاختبار. لا تشاركه ولا تستخدم نسخة Debug مع المستخدمين."
                    } else {
                        "Warning: this token grants test access. Keep it private and never distribute a Debug build to end users."
                    },
                    color = androidx.compose.material3.MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText("Firebase App Check Debug Token", token)
                    )
                    Toast.makeText(
                        context,
                        if (isArabic) "تم نسخ رمز Debug" else "Debug token copied",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            ) {
                Text(if (isArabic) "نسخ الرمز" else "Copy token")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إغلاق" else "Close")
            }
        }
    )
}
