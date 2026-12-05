package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppDestination
import com.example.model.Conversation
import com.example.ui.components.IraqiAiLogo
import com.example.viewmodel.IraqiAiViewModel
import com.example.viewmodel.StreamState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IraqiAiWorkspace(
    viewModel: IraqiAiViewModel,
    userEmail: String,
    isDarkTheme: Boolean
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val selectedDomain by viewModel.selectedDomain.collectAsStateWithLifecycle()
    val selectedMood by viewModel.selectedMood.collectAsStateWithLifecycle()
    var showChatSettings by remember { mutableStateOf(false) }

    val isArabic = prefs.isArabic
    val conversations = (conversationsState as? StreamState.Success)?.data.orEmpty()
    val activeConversation = conversations.firstOrNull { it.id == activeConvId }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val layoutDir = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        BackHandler(enabled = destination != AppDestination.CHAT) {
            viewModel.navigateTo(AppDestination.CHAT)
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 840.dp

            val drawerBody: @Composable () -> Unit = {
                IraqiAiSidebarContent(
                    isArabic = isArabic,
                    isDarkTheme = isDarkTheme,
                    isGuestMode = viewModel.isGuestMode,
                    destination = destination,
                    conversations = conversations,
                    activeConvId = activeConvId,
                    userEmail = userEmail,
                    onNewChat = {
                        viewModel.startNewConversation()
                        scope.launch { drawerState.close() }
                    },
                    onSelectDestination = { dest ->
                        viewModel.navigateTo(dest)
                        scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { conv ->
                        viewModel.selectConversation(conv)
                        scope.launch { drawerState.close() }
                    },
                    onDeleteConversation = { id ->
                        viewModel.deleteConversation(id)
                    },
                    onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                    onToggleLanguage = { viewModel.toggleLanguage() },
                    onExportGuestData = {
                        scope.launch {
                            val json = viewModel.exportGuestDataJson()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "Iraqi AI Backup")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    sendIntent,
                                    if (isArabic) "تصدير بيانات Iraqi AI" else "Export Iraqi AI Backup"
                                )
                            )
                        }
                    },
                    onOptionalGoogleSignIn = {
                        val cm = CredentialManager.create(context)
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = cm,
                            scope = scope,
                            onAuthSuccess = {
                                scope.launch { drawerState.close() }
                            },
                            onAuthError = { msg ->
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            },
                            onAuthCancelled = {}
                        )
                    },
                    onSignOut = {
                        scope.launch {
                            withContext(NonCancellable) {
                                try {
                                    CredentialManager.create(context)
                                        .clearCredentialState(ClearCredentialStateRequest())
                                } catch (_: Exception) {
                                } finally {
                                    Firebase.auth.signOut()
                                }
                            }
                        }
                    }
                )
            }

            val mainScaffold: @Composable () -> Unit = {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            navigationIcon = {
                                if (!isExpandedScreen) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_sidebar_button")
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Open Menu")
                                    }
                                }
                            },
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    IraqiAiLogo(size = 34.dp)
                                    Column {
                                        Text(
                                            text = "Iraqi AI",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = when (destination) {
                                                AppDestination.CHAT -> activeConversation?.title
                                                    ?: if (isArabic) "محادثة جديدة" else "New Conversation"
                                                AppDestination.IMAGE_STUDIO -> if (isArabic) "استوديو الصور 8K" else "Image Studio"
                                                AppDestination.VIDEO_STUDIO -> if (isArabic) "تحويل النص إلى فيديو" else "Text-to-Video Studio"
                                                AppDestination.VOICE_STUDIO -> if (isArabic) "تحويل النص إلى صوت" else "Voice & Audio Studio"
                                                AppDestination.CONVERTER -> if (isArabic) "محول الصيغ و PDF" else "Format Converter & PDF"
                                                AppDestination.INTEGRATIONS -> if (isArabic) "GitHub والتطبيقات" else "Integrations Bridge"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.toggleLanguage() },
                                    modifier = Modifier.testTag("topbar_language_toggle")
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = "Toggle Language")
                                }
                                IconButton(
                                    onClick = { viewModel.toggleDarkMode(isDarkTheme) },
                                    modifier = Modifier.testTag("topbar_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = "Toggle Theme"
                                    )
                                }
                                IconButton(
                                    onClick = { showChatSettings = true },
                                    modifier = Modifier.testTag("open_chat_settings")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = if (isArabic) "إعدادات المحادثة" else "Chat settings")
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        when (destination) {
                            AppDestination.CHAT -> ChatScreen(
                                viewModel = viewModel,
                                activeConversation = activeConversation,
                                isArabic = isArabic
                            )
                            AppDestination.IMAGE_STUDIO -> ImageStudioScreen(
                                viewModel = viewModel,
                                isArabic = isArabic
                            )
                            AppDestination.VIDEO_STUDIO -> VideoStudioScreen(
                                viewModel = viewModel,
                                isArabic = isArabic
                            )
                            AppDestination.VOICE_STUDIO -> VoiceStudioScreen(
                                viewModel = viewModel,
                                isArabic = isArabic
                            )
                            AppDestination.CONVERTER -> ConverterScreen(
                                viewModel = viewModel,
                                isArabic = isArabic
                            )
                            AppDestination.INTEGRATIONS -> IntegrationsScreen(
                                viewModel = viewModel,
                                isArabic = isArabic
                            )
                        }
                    }
                }
            }

            if (isExpandedScreen) {
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet(
                            drawerContainerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.width(300.dp)
                        ) {
                            drawerBody()
                        }
                    },
                    content = mainScaffold
                )
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.width(304.dp)
                        ) {
                            drawerBody()
                        }
                    },
                    content = mainScaffold
                )
            }
        }
    }

    if (showChatSettings) {
        ChatSettingsDialog(
            isArabic = isArabic,
            autoSpeak = prefs.autoSpeak,
            webSearch = prefs.webSearchEnabled,
            selectedDomain = selectedDomain,
            selectedMood = selectedMood,
            voiceProfile = prefs.voiceProfile,
            onAutoSpeakChange = viewModel::setAutoSpeak,
            onWebSearchChange = { enabled ->
                if (enabled != prefs.webSearchEnabled) viewModel.toggleWebSearch()
            },
            onDomainChange = viewModel::setDomain,
            onMoodChange = viewModel::setMood,
            onVoiceProfileChange = viewModel::setVoiceProfile,
            onDismiss = { showChatSettings = false }
        )
    }
}

@Composable
private fun IraqiAiSidebarContent(
    isArabic: Boolean,
    isDarkTheme: Boolean,
    isGuestMode: Boolean,
    destination: AppDestination,
    conversations: List<Conversation>,
    activeConvId: String,
    userEmail: String,
    onNewChat: () -> Unit,
    onSelectDestination: (AppDestination) -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onExportGuestData: () -> Unit,
    onOptionalGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        // Brand + New Chat
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IraqiAiLogo(size = 40.dp)
                Text(
                    text = "Iraqi AI",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("sidebar_new_chat_button")
            ) {
                Icon(Icons.Rounded.AddComment, contentDescription = "New Chat", tint = MaterialTheme.colorScheme.primary)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Quick Tools Navigation
        NavigationDrawerItem(
            selected = destination == AppDestination.CHAT,
            onClick = { onSelectDestination(AppDestination.CHAT) },
            icon = { Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null) },
            label = { Text(if (isArabic) "المحادثة والخبير الشامل" else "Smart Multi-Expert Chat") },
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("nav_chat_item")
        )
        NavigationDrawerItem(
            selected = destination == AppDestination.IMAGE_STUDIO,
            onClick = { onSelectDestination(AppDestination.IMAGE_STUDIO) },
            icon = { Icon(Icons.Rounded.Image, contentDescription = null) },
            label = { Text(if (isArabic) "استوديو الصور (حتى 8K)" else "Image Studio (Up to 8K)") },
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("nav_image_studio_item")
        )
        NavigationDrawerItem(
            selected = destination == AppDestination.VIDEO_STUDIO,
            onClick = { onSelectDestination(AppDestination.VIDEO_STUDIO) },
            icon = { Icon(Icons.Rounded.MovieCreation, contentDescription = null) },
            label = { Text(if (isArabic) "تحويل النص إلى فيديو ✨" else "Text-to-Video Studio ✨") },
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("nav_video_studio_item")
        )
        NavigationDrawerItem(
            selected = destination == AppDestination.VOICE_STUDIO,
            onClick = { onSelectDestination(AppDestination.VOICE_STUDIO) },
            icon = { Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null) },
            label = { Text(if (isArabic) "تحويل النص إلى صوت 🔊" else "Voice & Audio Studio 🔊") },
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("nav_voice_studio_item")
        )
        NavigationDrawerItem(
            selected = destination == AppDestination.CONVERTER,
            onClick = { onSelectDestination(AppDestination.CONVERTER) },
            icon = { Icon(Icons.Rounded.Transform, contentDescription = null) },
            label = { Text(if (isArabic) "محول الصيغ و PDF" else "Converter & PDF Studio") },
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("nav_converter_item")
        )
        NavigationDrawerItem(
            selected = destination == AppDestination.INTEGRATIONS,
            onClick = { onSelectDestination(AppDestination.INTEGRATIONS) },
            icon = { Icon(Icons.Rounded.Code, contentDescription = null) },
            label = { Text(if (isArabic) "GitHub والتطبيقات" else "GitHub & Integrations") },
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("nav_integrations_item")
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        Text(
            text = if (isArabic) "المحادثات المحفوظة" else "Saved Conversations",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(conversations, key = { it.id }) { conv ->
                val isSelected = conv.id == activeConvId && destination == AppDestination.CHAT
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectConversation(conv) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${conv.messageCount} ${if (isArabic) "رسالة" else "msgs"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDeleteConversation(conv.id) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete conversation",
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        // Export Data & Optional Google Sync Actions
        NavigationDrawerItem(
            selected = false,
            onClick = onExportGuestData,
            icon = { Icon(Icons.Rounded.Download, contentDescription = null) },
            label = {
                Text(
                    text = if (isArabic) "تصدير بياناتي (JSON)" else "Export Local Data (JSON)",
                    style = MaterialTheme.typography.labelLarge
                )
            },
            modifier = Modifier.testTag("export_guest_data_button")
        )

        if (isGuestMode) {
            NavigationDrawerItem(
                selected = false,
                onClick = onOptionalGoogleSignIn,
                icon = { Icon(Icons.Rounded.CloudSync, contentDescription = null) },
                label = {
                    Text(
                        text = if (isArabic) "مزامنة Google (اختياري)" else "Google Sync (Optional)",
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                modifier = Modifier.testTag("optional_google_sync_button")
            )
        }

        // Settings & Guest/Account Status Footer
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleLanguage) {
                Icon(Icons.Rounded.Language, contentDescription = "Switch Language")
            }
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle Theme"
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            ) {
                if (isGuestMode) {
                    Icon(
                        imageVector = Icons.Rounded.PersonOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = if (isGuestMode) {
                        if (isArabic) "ضيف • حفظ محلي" else "Guest • Local"
                    } else {
                        userEmail.ifBlank { "Google Sync" }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isGuestMode) {
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Return to Guest Mode",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
