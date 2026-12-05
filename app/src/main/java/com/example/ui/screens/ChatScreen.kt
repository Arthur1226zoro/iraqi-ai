package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AiMood
import com.example.model.AttachmentItem
import com.example.model.AttachmentStatus
import com.example.model.AttachmentType
import com.example.model.ChatMessage
import com.example.model.CitationCodec
import com.example.model.Conversation
import com.example.model.ExpertDomain
import com.example.model.VoiceProfile
import com.example.model.WebCitation
import com.example.ui.components.IraqiAiLogo
import com.example.ui.components.RichMarkdownText
import com.example.ui.theme.IraqiGold
import com.example.ui.theme.IraqiRed
import com.example.viewmodel.IraqiAiViewModel
import com.example.viewmodel.StreamState

@Composable
fun ChatScreen(
    viewModel: IraqiAiViewModel,
    activeConversation: Conversation?,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val streamingCitations by viewModel.streamingCitations.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingChat.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val selectedDomain by viewModel.selectedDomain.collectAsStateWithLifecycle()
    val selectedMood by viewModel.selectedMood.collectAsStateWithLifecycle()
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    val voiceChatMode by viewModel.voiceChatMode.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val isListening by viewModel.voiceManager.isListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceManager.partialTranscript.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.voiceManager.rmsLevel.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceManager.voiceError.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showMemoryDialog by remember { mutableStateOf(false) }
    var showVoiceMenu by remember { mutableStateOf(false) }
    var pendingVoicePermissionDenied by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Zero-permission Photo Picker for unlimited images
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.attachFiles(uris, areImages = true)
        }
    }

    // SAF Multi-document picker for unlimited code, PDFs, texts, datasets
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.attachFiles(uris, areImages = false)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingVoicePermissionDenied = false
            viewModel.setVoiceChatMode(true)
            viewModel.voiceManager.startListening(isArabic) { spoken ->
                viewModel.sendChatMessage(spoken)
            }
        } else {
            pendingVoicePermissionDenied = true
        }
    }

    val messages = (messagesState as? StreamState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size, streamingReply) {
        val total = messages.size + (if (streamingReply != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // 1. Expert Domain & AI Mood Ribbon + Long-Term Memory Pill
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                // Domains row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpertDomain.entries.forEach { domain ->
                        val selected = domain == selectedDomain
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setDomain(domain) },
                            label = {
                                Text(
                                    text = if (isArabic) domain.labelAr else domain.labelEn,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("domain_chip_${domain.name}")
                        )
                    }
                }

                // Moods + Voice Profile + Memory row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!activeConversation?.memorySummary.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = IraqiGold.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clickable { showMemoryDialog = true }
                                .testTag("memory_summary_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Memory,
                                    contentDescription = "Long Term Memory",
                                    tint = IraqiGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isArabic) "الذاكرة الطويلة نشطة" else "Memory Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IraqiGold
                                )
                            }
                        }
                    }

                    // Voice Profile dropdown chip
                    Box {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clickable { showVoiceMenu = true }
                                .testTag("voice_profile_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = "Voice Profile",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isArabic) prefs.voiceProfile.labelAr else prefs.voiceProfile.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showVoiceMenu,
                            onDismissRequest = { showVoiceMenu = false }
                        ) {
                            VoiceProfile.entries.forEach { profile ->
                                DropdownMenuItem(
                                    text = {
                                        Text(if (isArabic) profile.labelAr else profile.labelEn)
                                    },
                                    onClick = {
                                        viewModel.setVoiceProfile(profile)
                                        showVoiceMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Auto-Speak toggle pill
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (prefs.autoSpeak) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clickable { viewModel.setAutoSpeak(!prefs.autoSpeak) }
                            .testTag("auto_speak_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (prefs.autoSpeak) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = "Auto Speak",
                                tint = if (prefs.autoSpeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isArabic) "نطق تلقائي" else "Auto-Speak",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // AI Mood pills
                    AiMood.entries.forEach { mood ->
                        val selected = mood == selectedMood
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(20.dp)
                                )
                                .clickable { viewModel.setMood(mood) }
                                .testTag("mood_chip_${mood.name}")
                        ) {
                            Text(
                                text = if (isArabic) mood.labelAr else mood.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Chat Message List or Welcome Empty State
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty() && streamingReply == null && !isGenerating) {
                ChatEmptyState(
                    isArabic = isArabic,
                    onQuickPrompt = { prompt ->
                        inputText = prompt
                    }
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatMessageBubble(
                            message = msg,
                            isArabic = isArabic,
                            isSpeaking = isSpeaking,
                            onSpeak = { viewModel.voiceManager.speak(msg.text, prefs.voiceProfile, isArabic) },
                            onStopSpeak = { viewModel.voiceManager.stopSpeaking() },
                            onPushCodeToGitHub = { code, lang ->
                                viewModel.prepareCodePushToGitHub(code, lang)
                            },
                            onExportToPdf = { msgText ->
                                viewModel.openTextInConverter(
                                    text = msgText,
                                    title = activeConversation?.title.orEmpty()
                                )
                            },
                            onOpenInVideoStudio = { msgText ->
                                viewModel.openInVideoStudio(msgText)
                            },
                            onOpenInVoiceStudio = { msgText ->
                                viewModel.openInVoiceStudio(msgText)
                            }
                        )
                    }

                    if (streamingReply != null || isGenerating) {
                        item(key = "streaming_bubble") {
                            StreamingAssistantBubble(
                                text = streamingReply.orEmpty(),
                                citations = streamingCitations,
                                isArabic = isArabic,
                                onPushCodeToGitHub = { code, lang ->
                                    viewModel.prepareCodePushToGitHub(code, lang)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. Error / Voice Live Status Banners
        AnimatedVisibility(visible = chatError != null || voiceError != null || pendingVoicePermissionDenied) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = chatError ?: voiceError ?: if (isArabic) {
                            "يرجى منح صلاحية الميكروفون لاستخدام التحدث الصوتي."
                        } else {
                            "Please grant microphone permission to use Voice Chat."
                        },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        viewModel.clearChatError()
                        viewModel.voiceManager.clearError()
                        pendingVoicePermissionDenied = false
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Live Voice Chat Panel
        AnimatedVisibility(visible = voiceChatMode) {
            LiveVoicePanel(
                isListening = isListening,
                isSpeaking = isSpeaking,
                rmsLevel = rmsLevel,
                partialTranscript = partialTranscript,
                isArabic = isArabic,
                onToggleListen = {
                    if (isListening) {
                        viewModel.voiceManager.stopListening()
                    } else {
                        viewModel.voiceManager.startListening(isArabic) { spoken ->
                            viewModel.sendChatMessage(spoken)
                        }
                    }
                },
                onStopSpeaking = { viewModel.voiceManager.stopSpeaking() },
                onCloseVoiceMode = { viewModel.setVoiceChatMode(false) }
            )
        }

        // 4. Unlimited Attachments Queue & Batch Processing Status Bar
        AnimatedVisibility(visible = attachments.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                items(attachments, key = { it.id }) { item ->
                    AttachmentStatusCard(
                        item = item,
                        isArabic = isArabic,
                        onRemove = { viewModel.removeAttachment(item.id) }
                    )
                }
            }
        }

        // 5. Composer Bar (Unlimited Files + Unlimited Photos + Live Voice + Send)
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = if (isArabic) {
                                "اكتب رسالتك، اطلب كوداً، وصفة، أو أرفق ملفات وصوراً بلا حدود..."
                            } else {
                                "Ask Iraqi AI anything, write code, or attach unlimited files & photos..."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                        disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_prompt_input")
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        IconButton(
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("attach_unlimited_images_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Attach Unlimited Images",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                documentPickerLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.testTag("attach_unlimited_files_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "Attach Unlimited Files",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (!voiceChatMode) {
                                        viewModel.setVoiceChatMode(true)
                                        viewModel.voiceManager.startListening(isArabic) { spoken ->
                                            viewModel.sendChatMessage(spoken)
                                        }
                                    } else {
                                        viewModel.setVoiceChatMode(false)
                                    }
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("voice_chat_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (voiceChatMode) Icons.Rounded.MicOff else Icons.Rounded.GraphicEq,
                                contentDescription = "Voice Chat Mode",
                                tint = if (voiceChatMode) IraqiRed else MaterialTheme.colorScheme.tertiary
                            )
                        }

                        // Live Google Search Grounding toggle
                        val webSearchActive = prefs.webSearchEnabled
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (webSearchActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(
                                    1.dp,
                                    if (webSearchActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { viewModel.toggleWebSearch() }
                                .testTag("web_search_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TravelExplore,
                                    contentDescription = if (isArabic) "البحث في الويب" else "Web Search",
                                    tint = if (webSearchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (isArabic) {
                                        if (webSearchActive) "بحث الويب" else "بحث متوقف"
                                    } else {
                                        if (webSearchActive) "Web Search" else "Web Off"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (webSearchActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Text-to-Video Studio shortcut pill
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.openInVideoStudio(inputText) }
                                .testTag("composer_text_to_video_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MovieCreation,
                                    contentDescription = if (isArabic) "تحويل النص إلى فيديو" else "Text to Video",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (isArabic) "تحويل النص إلى فيديو" else "Text to Video",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        // Text-to-Voice Studio shortcut pill
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.openInVoiceStudio(inputText) }
                                .testTag("composer_text_to_voice_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = if (isArabic) "تحويل النص إلى صوت" else "Text to Voice",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (isArabic) "تحويل النص إلى صوت" else "Text to Voice",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        if (attachments.isNotEmpty()) {
                            Text(
                                text = "${attachments.count { it.status == AttachmentStatus.INDEXED }}/${attachments.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    val hasReadyAttachments = attachments.any { it.status == AttachmentStatus.INDEXED }
                    val canSend = !isGenerating && (inputText.isNotBlank() || hasReadyAttachments)
                    Surface(
                        shape = CircleShape,
                        color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canSend) {
                                val toSend = inputText
                                inputText = ""
                                viewModel.sendChatMessage(toSend)
                            }
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send Message",
                                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMemoryDialog && activeConversation != null) {
        AlertDialog(
            onDismissRequest = { showMemoryDialog = false },
            title = {
                Text(if (isArabic) "الذاكرة طويلة المدى للمحادثة" else "Long-Term Conversation Memory")
            },
            text = {
                Text(
                    text = activeConversation.memorySummary.ifBlank {
                        if (isArabic) "لم يتم تلخيص رسائل قديمة بعد." else "No older turns summarized yet."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showMemoryDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close")
                }
            }
        )
    }
}

@Composable
private fun ChatEmptyState(
    isArabic: Boolean,
    onQuickPrompt: (String) -> Unit
) {
    val suggestions = if (isArabic) {
        listOf(
            "ابنِ لي هيكل تطبيق Kotlin متكامل مع خطوات النشر على GitHub",
            "اشرح معادلات الطاقة الحركية مع جدول مقارنة وأمثلة محلولة",
            "حضر لي وصفة مسقوف عراقي أصيل مع مشروب باريستا بارد",
            "افحص الكود أو الصور التي سأرفعها الآن واقترح تحسينات"
        )
    } else {
        listOf(
            "Architect a complete modular app and prepare files for GitHub",
            "Explain quantum Fourier transform with equations & comparison table",
            "Craft an authentic Iraqi dinner recipe + specialty iced espresso",
            "Analyze the batch of code files & images I'm about to attach"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IraqiAiLogo(size = 76.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (isArabic) "أهلاً بك في Iraqi AI" else "Welcome to Iraqi AI",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isArabic) {
                "مساعدك الذكي في البرمجة، التعليم، الطبخ، الصيانة، الإرشاد الطبي، والصور."
            } else {
                "Your versatile expert for coding, study, cooking, repair, medical guidance & 8K art."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            suggestions.forEach { suggestion ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable { onQuickPrompt(suggestion) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isArabic: Boolean,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
    onPushCodeToGitHub: (String, String) -> Unit,
    onExportToPdf: (String) -> Unit,
    onOpenInVideoStudio: (String) -> Unit,
    onOpenInVoiceStudio: (String) -> Unit
) {
    val isUser = message.role == "user"
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            tonalElevation = if (isUser) 0.dp else 2.dp,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .border(
                    1.dp,
                    if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    RoundedCornerShape(18.dp)
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (message.attachmentCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = if (isArabic) {
                                "📎 مرفقات (${message.attachmentCount}): ${message.attachmentSummary.take(120)}"
                            } else {
                                "📎 Attachments (${message.attachmentCount}): ${message.attachmentSummary.take(120)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (isUser) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    RichMarkdownText(
                        markdown = message.text,
                        isArabicUi = isArabic,
                        onPushCodeToGitHub = onPushCodeToGitHub
                    )
                    val citations = remember(message.citationsJson) {
                        CitationCodec.decode(message.citationsJson)
                    }
                    if (citations.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        CitationsSection(citations = citations, isArabic = isArabic)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(message.text)) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy response",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { if (isSpeaking) onStopSpeak() else onSpeak() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                contentDescription = "Read response aloud",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { onOpenInVoiceStudio(message.text) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("convert_message_to_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = if (isArabic) "تحويل النص إلى صوت" else "Convert to Custom Voice Audio",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { onOpenInVideoStudio(message.text) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("convert_message_to_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = if (isArabic) "تحويل النص إلى فيديو" else "Convert response to Video",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { onExportToPdf(message.text) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("convert_message_to_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Convert response to PDF",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    text: String,
    citations: List<WebCitation>,
    isArabic: Boolean,
    onPushCodeToGitHub: (String, String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text(
                    text = if (isArabic) "Iraqi AI يكتب..." else "Iraqi AI is thinking...",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (text.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                RichMarkdownText(
                    markdown = "$text ▌",
                    isArabicUi = isArabic,
                    onPushCodeToGitHub = onPushCodeToGitHub
                )
            }
            if (citations.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                CitationsSection(citations = citations, isArabic = isArabic)
            }
        }
    }
}

@Composable
private fun CitationsSection(
    citations: List<WebCitation>,
    isArabic: Boolean
) {
    val uriHandler = LocalUriHandler.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.TravelExplore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isArabic) "المصادر" else "Sources",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
                Text(
                    text = "${citations.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            citations.forEachIndexed { idx, citation ->
                val hasVerifiedUrl = citation.uri.startsWith("https://", ignoreCase = true) &&
                    android.net.Uri.parse(citation.uri).host?.isNotBlank() == true &&
                    android.net.Uri.parse(citation.uri).userInfo == null
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            1.dp,
                            if (hasVerifiedUrl) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            RoundedCornerShape(12.dp)
                        )
                        .then(
                            if (hasVerifiedUrl) {
                                Modifier.clickable {
                                    try {
                                        uriHandler.openUri(citation.uri)
                                    } catch (_: Exception) {
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                        .testTag("citation_chip_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = citation.title.ifBlank { citation.domain.ifBlank { citation.uri } },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = when {
                                hasVerifiedUrl && citation.domain.isNotBlank() -> "${citation.domain} • ${citation.uri}"
                                hasVerifiedUrl -> citation.uri
                                citation.domain.isNotBlank() -> citation.domain
                                else -> if (isArabic) "مرجع موثق بدون رابط مباشر" else "Verified reference (no direct URL)"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasVerifiedUrl) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = if (hasVerifiedUrl) Icons.Rounded.OpenInNew else Icons.Rounded.MenuBook,
                            contentDescription = if (hasVerifiedUrl) "Open source in browser" else "Named reference",
                            tint = if (hasVerifiedUrl) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentStatusCard(
    item: AttachmentItem,
    isArabic: Boolean,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(184.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (item.type == AttachmentType.IMAGE && item.thumbnail != null) {
                        Image(
                            bitmap = item.thumbnail.asImageBitmap(),
                            contentDescription = item.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = item.displayName,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(14.dp))
                }
            }

            Spacer(Modifier.height(4.dp))
            when (item.status) {
                AttachmentStatus.QUEUED, AttachmentStatus.PROCESSING -> {
                    LinearProgressIndicator(
                        progress = { item.progress },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = if (isArabic) "جاري الفهرسة..." else "Indexing...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AttachmentStatus.INDEXED -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Ready",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.indexedSummary.ifBlank { if (isArabic) "جاهز" else "Ready" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                AttachmentStatus.FAILED -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Failed",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.errorMessage ?: "Error",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveVoicePanel(
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    partialTranscript: String,
    isArabic: Boolean,
    onToggleListen: () -> Unit,
    onStopSpeaking: () -> Unit,
    onCloseVoiceMode: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse"
    )

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isListening) IraqiRed else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .scale(if (isListening) pulse + (rmsLevel * 0.15f) else 1f)
                        .clickable { onToggleListen() }
                        .testTag("voice_mic_action_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = "Speak",
                            tint = Color.White
                        )
                    }
                }

                Column {
                    Text(
                        text = when {
                            isListening -> if (isArabic) "أستمع إليك الآن..." else "Listening..."
                            isSpeaking -> if (isArabic) "Iraqi AI يتحدث..." else "Iraqi AI is speaking..."
                            else -> if (isArabic) "اضغط الميكروفون للتحدث الحر" else "Tap mic to speak naturally"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (partialTranscript.isNotBlank()) {
                        Text(
                            text = partialTranscript,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row {
                if (isSpeaking) {
                    IconButton(onClick = onStopSpeaking) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop speaking", tint = IraqiRed)
                    }
                }
                IconButton(onClick = onCloseVoiceMode) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Voice Mode")
                }
            }
        }
    }
}
