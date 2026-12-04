package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.VideoAspectPreset
import com.example.model.VideoCameraMotion
import com.example.model.VideoDurationPreset
import com.example.model.VideoGenUiState
import com.example.model.VideoQualityPreset
import com.example.model.VideoVisualStyle
import com.example.viewmodel.IraqiAiViewModel
import java.io.File

@Composable
fun VideoStudioScreen(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val promptText by viewModel.videoPromptInput.collectAsStateWithLifecycle()
    val enhanceEnabled by viewModel.videoEnhanceEnabled.collectAsStateWithLifecycle()
    val selectedStyle by viewModel.videoStyle.collectAsStateWithLifecycle()
    val selectedMotion by viewModel.videoMotion.collectAsStateWithLifecycle()
    val selectedAspect by viewModel.videoAspect.collectAsStateWithLifecycle()
    val selectedDuration by viewModel.videoDuration.collectAsStateWithLifecycle()
    val selectedQuality by viewModel.videoQuality.collectAsStateWithLifecycle()
    val genState by viewModel.videoGenState.collectAsStateWithLifecycle()
    val savedEndpoint by viewModel.videoApiEndpoint.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.videoApiKey.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }
    var endpointDraft by remember(savedEndpoint) { mutableStateOf(savedEndpoint) }
    var apiKeyDraft by remember(savedApiKey) { mutableStateOf(savedApiKey) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 760.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "استوديو تحويل النص إلى فيديو ✨" else "Text-to-Video Studio ✨",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) {
                            "حوّل أي فكرة أو حلم تكتبه إلى مشهد فيديو سينمائي MP4 مع حركة كاميرا وتحميل مباشر."
                        } else {
                            "Turn any scene, idea, or dream you describe into a playable MP4 video with camera motion."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Prompt input card
            OutlinedTextField(
                value = promptText,
                onValueChange = { viewModel.updateVideoPrompt(it) },
                label = {
                    Text(if (isArabic) "صف المشهد أو الحلم بكل تفاصيله" else "Describe your scene or dream in full detail")
                },
                placeholder = {
                    Text(
                        if (isArabic) {
                            "مثال: قارب خشبي قديم يعبر نهر دجلة وقت الغروب الذهبي مع أضواء بغداد المتلألئة..."
                        } else {
                            "Example: A glowing lantern boat gliding across the Tigris River at golden sunset..."
                        }
                    )
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_prompt_input")
            )

            // Enhance Prompt toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isArabic) "تحسين الوصف لأقصى جودة" else "Enhance Prompt for Max Quality",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = if (isArabic) {
                                "يضيف تفاصيل إخراجية وإضاءة سينمائية مع الحفاظ التام على كل تفاصيل فكرتك."
                            } else {
                                "Enriches lighting and camera direction while preserving 100% of your exact idea."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enhanceEnabled,
                        onCheckedChange = { viewModel.setVideoEnhanceEnabled(it) },
                        modifier = Modifier.testTag("video_enhance_switch")
                    )
                }
            }

            // Visual Style
            Text(
                text = if (isArabic) "النمط البصري" else "Visual Style",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoVisualStyle.entries.forEach { style ->
                    FilterChip(
                        selected = style == selectedStyle,
                        onClick = { viewModel.setVideoStyle(style) },
                        label = { Text(if (isArabic) style.labelAr else style.labelEn) },
                        modifier = Modifier.testTag("video_style_${style.name}")
                    )
                }
            }

            // Camera Motion
            Text(
                text = if (isArabic) "حركة الكاميرا" else "Camera Motion",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoCameraMotion.entries.forEach { motion ->
                    FilterChip(
                        selected = motion == selectedMotion,
                        onClick = { viewModel.setVideoMotion(motion) },
                        label = { Text(if (isArabic) motion.labelAr else motion.labelEn) },
                        modifier = Modifier.testTag("video_motion_${motion.name}")
                    )
                }
            }

            // Aspect Ratio, Duration & Quality
            Text(
                text = if (isArabic) "الأبعاد والمدة والجودة" else "Aspect Ratio, Duration & Quality",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoAspectPreset.entries.forEach { aspect ->
                    FilterChip(
                        selected = aspect == selectedAspect,
                        onClick = { viewModel.setVideoAspect(aspect) },
                        label = { Text(aspect.label) },
                        modifier = Modifier.testTag("video_aspect_${aspect.name}")
                    )
                }
                VideoDurationPreset.entries.forEach { dur ->
                    FilterChip(
                        selected = dur == selectedDuration,
                        onClick = { viewModel.setVideoDuration(dur) },
                        label = { Text(if (isArabic) dur.labelAr else dur.labelEn) },
                        modifier = Modifier.testTag("video_duration_${dur.name}")
                    )
                }
                VideoQualityPreset.entries.forEach { q ->
                    FilterChip(
                        selected = q == selectedQuality,
                        onClick = { viewModel.setVideoQuality(q) },
                        label = { Text(if (isArabic) q.labelAr else q.labelEn) },
                        modifier = Modifier.testTag("video_quality_${q.name}")
                    )
                }
            }

            // Optional External Video Model / Key Settings
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isArabic) {
                                    "إعدادات موديل الفيديو الخارجي (اختياري)"
                                } else {
                                    "External Video Model API Settings (Optional)"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        TextButton(
                            onClick = { showSettings = !showSettings },
                            modifier = Modifier.testTag("video_api_settings_toggle")
                        ) {
                            Icon(
                                imageVector = if (showSettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle Video API settings"
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSettings) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text(
                                text = if (isArabic) {
                                    "بدون هذا الإعداد، يستخدم التطبيق محرك Iraqi AI Storyboard MP4 المدمج. يمكنك ربط رابط API ومفتاح موديل فيديو خارجي (HTTPS) محفوظ بشكل مشفر عبر AndroidKeyStore."
                                } else {
                                    "By default Iraqi AI uses the built-in Storyboard MP4 engine. Optionally connect an external HTTPS video generation endpoint and AES-encrypted API key."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = endpointDraft,
                                onValueChange = { endpointDraft = it },
                                label = { Text(if (isArabic) "رابط API (HTTPS)" else "Video API Endpoint (https://...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("video_api_endpoint_input")
                            )
                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { apiKeyDraft = it },
                                label = { Text(if (isArabic) "مفتاح API (مشفّر محلياً)" else "API Key (Encrypted locally)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("video_api_key_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.saveVideoApiSettings(endpointDraft, apiKeyDraft) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("video_api_save_button")
                                ) {
                                    Text(if (isArabic) "حفظ الإعدادات" else "Save API Settings")
                                }
                                if (savedEndpoint.isNotBlank() || savedApiKey.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.clearVideoApiSettings()
                                            endpointDraft = ""
                                            apiKeyDraft = ""
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isArabic) "مسح" else "Clear")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Generate Button
            val isBusy = genState is VideoGenUiState.Generating
            Button(
                onClick = { viewModel.generateVideoFromPrompt() },
                enabled = promptText.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_video_button")
            ) {
                Icon(Icons.Rounded.VideoCall, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "توليد الفيديو الآن (MP4)" else "Generate Video Now (MP4)",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // Progress / Result / Error Card
            when (val st = genState) {
                is VideoGenUiState.Idle -> {}
                is VideoGenUiState.Generating -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = st.status,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(st.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { st.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }

                is VideoGenUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = st.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                is VideoGenUiState.Ready -> {
                    VideoResultPlayerCard(
                        state = st,
                        aspect = selectedAspect,
                        isArabic = isArabic,
                        onSaveToGallery = { viewModel.saveCurrentVideoToGallery() }
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoResultPlayerCard(
    state: VideoGenUiState.Ready,
    aspect: VideoAspectPreset,
    isArabic: Boolean,
    onSaveToGallery: () -> Unit
) {
    var replayTrigger by remember { mutableStateOf(0) }
    val videoAspectFloat = aspect.width.toFloat() / aspect.height.toFloat()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isArabic) "الفيديو جاهز للمشاهدة والتحميل" else "Video Ready to Watch & Download",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(videoAspectFloat.coerceIn(0.55f, 1.85f))
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center
            ) {
                val fileUri = remember(state.filePath) { Uri.fromFile(File(state.filePath)) }
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                            setVideoURI(fileUri)
                        }
                    },
                    update = { view ->
                        if (replayTrigger > 0) {
                            view.seekTo(0)
                            view.start()
                        }
                    },
                    modifier = Modifier.fillMaxSize().testTag("generated_video_player")
                )
            }

            if (state.promptUsed.isNotBlank()) {
                Text(
                    text = state.promptUsed,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { replayTrigger++ },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("replay_video_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "إعادة تشغيل" else "Replay")
                }

                Button(
                    onClick = onSaveToGallery,
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("download_video_button")
                ) {
                    Icon(
                        imageVector = if (state.savedGalleryName != null) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.savedGalleryName != null) {
                            if (isArabic) "تم الحفظ في المعرض" else "Saved to Gallery"
                        } else {
                            if (isArabic) "تنزيل MP4" else "Download MP4"
                        }
                    )
                }
            }
        }
    }
}
