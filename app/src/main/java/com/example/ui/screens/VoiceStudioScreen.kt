package com.example.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AnimalSoundPreset
import com.example.model.AudioStudioUiState
import com.example.model.HumanVoicePersona
import com.example.model.VoiceCategory
import com.example.viewmodel.IraqiAiViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun VoiceStudioScreen(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val inputText by viewModel.voiceStudioText.collectAsStateWithLifecycle()
    val category by viewModel.voiceCategory.collectAsStateWithLifecycle()
    val humanPersona by viewModel.humanVoicePersona.collectAsStateWithLifecycle()
    val pitch by viewModel.voicePitch.collectAsStateWithLifecycle()
    val speed by viewModel.voiceSpeed.collectAsStateWithLifecycle()
    val animalPreset by viewModel.animalSoundPreset.collectAsStateWithLifecycle()
    val phoneCallEnabled by viewModel.phoneCallEffectEnabled.collectAsStateWithLifecycle()
    val audioState by viewModel.audioStudioState.collectAsStateWithLifecycle()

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
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "تحويل النص إلى صوت والأصوات المخصصة 🔊" else "Text-to-Speech & Custom Voice Studio 🔊",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) {
                            "اختر نبرة بشرية، أصوات حيوانات، أو نمط مكالمة هاتفية واقعي مع تنزيل فوري WAV."
                        } else {
                            "Pick human voice personas, animal sound presets, or realistic phone-call bandpass audio."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Text input
            OutlinedTextField(
                value = inputText,
                onValueChange = { viewModel.updateVoiceStudioText(it) },
                label = {
                    Text(if (isArabic) "النص المراد تحويله إلى صوت" else "Text to convert to speech")
                },
                placeholder = {
                    Text(
                        if (isArabic) {
                            "اكتب أو الصق أي رسالة هنا، أو اتركه فارغاً لتوليد صوت حيوان مباشر..."
                        } else {
                            "Type or paste text here, or leave blank to synthesize an animal sound preset directly..."
                        }
                    )
                },
                minLines = 3,
                maxLines = 7,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_studio_text_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isArabic) {
                        "تمييز ذكي للطلب: النصوص تُقرأ بصوت، أما المؤثرات مثل المطر والصفارات فلا يحوّلها TTS إلى تسجيل واقعي. أصوات الحيوانات المتاحة محاكاة صوتية DSP وليست تسجيلات أصلية."
                    } else {
                        "Smart intent handling: text is spoken by TTS, while effects such as rain or whistles are not realistic TTS recordings. Available animal sounds are DSP simulations, not original recordings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Voice Category selector
            Text(
                text = if (isArabic) "فئة الصوت الرئيسية" else "Voice Category",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = cat == category,
                        onClick = { viewModel.setVoiceCategory(cat) },
                        leadingIcon = {
                            Icon(
                                imageVector = when (cat) {
                                    VoiceCategory.HUMAN -> Icons.Rounded.RecordVoiceOver
                                    VoiceCategory.ANIMAL -> Icons.Rounded.Pets
                                    VoiceCategory.PHONE_CALL -> Icons.Rounded.Call
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (isArabic) cat.labelAr else cat.labelEn) },
                        modifier = Modifier.testTag("voice_category_${cat.name}")
                    )
                }
            }

            // Human Voice Personas + Pitch & Speed Sliders
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isArabic) "الشخصية الصوتية (أصوات بشرية)" else "Human Voice Persona",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HumanVoicePersona.entries.forEach { persona ->
                            FilterChip(
                                selected = persona == humanPersona,
                                onClick = { viewModel.setHumanVoicePersona(persona) },
                                label = { Text(if (isArabic) persona.labelAr else persona.labelEn) },
                                modifier = Modifier.testTag("voice_persona_${persona.name}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isArabic) "طبقة الصوت (Pitch): ${String.format(Locale.US, "%.2f", pitch)}" else "Pitch: ${String.format(Locale.US, "%.2f", pitch)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = if (isArabic) "السرعة (Speed): ${String.format(Locale.US, "%.2fx", speed)}" else "Speed: ${String.format(Locale.US, "%.2fx", speed)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Slider(
                        value = pitch,
                        onValueChange = { viewModel.setVoicePitch(it) },
                        valueRange = 0.65f..1.45f,
                        modifier = Modifier.testTag("voice_pitch_slider")
                    )
                    Slider(
                        value = speed,
                        onValueChange = { viewModel.setVoiceSpeed(it) },
                        valueRange = 0.70f..1.45f,
                        modifier = Modifier.testTag("voice_speed_slider")
                    )
                }
            }

            // Animal Sounds Presets
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isArabic) "أصوات الحيوانات (مباشرة أو مدمجة بعد الكلام)" else "Animal Sounds (Standalone or Appended to Speech)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimalSoundPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = preset == animalPreset,
                                onClick = { viewModel.setAnimalSoundPreset(preset) },
                                label = { Text(if (isArabic) preset.labelAr else preset.labelEn) },
                                modifier = Modifier.testTag("animal_preset_${preset.name}")
                            )
                        }
                    }
                }
            }

            // Phone Call Effect Toggle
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (isArabic) "نمط مكالمة هاتفية واقعي" else "Phone Call Bandpass Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isArabic) {
                                    "ترددات 300Hz–3400Hz وضغط سماعة الهاتف عبر DSP الحقيقي."
                                } else {
                                    "300Hz–3400Hz telephonic bandpass filter with earpiece warmth."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = phoneCallEnabled || category == VoiceCategory.PHONE_CALL,
                        onCheckedChange = { viewModel.setPhoneCallEffectEnabled(it) },
                        modifier = Modifier.testTag("phone_call_mode_switch")
                    )
                }
            }

            // Generate Audio Button
            val isGenerating = audioState is AudioStudioUiState.Generating
            Button(
                onClick = { viewModel.generateVoiceStudioAudio() },
                enabled = !isGenerating && (inputText.isNotBlank() || animalPreset != AnimalSoundPreset.NONE || category == VoiceCategory.ANIMAL),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_voice_audio_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text((audioState as AudioStudioUiState.Generating).status)
                } else {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "توليد المقطع الصوتي (WAV)" else "Generate Audio Clip (WAV)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            when (val st = audioState) {
                is AudioStudioUiState.Idle,
                is AudioStudioUiState.Generating -> {}
                is AudioStudioUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = st.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is AudioStudioUiState.Ready -> {
                    AudioPlaybackCard(
                        state = st,
                        isArabic = isArabic,
                        onDownload = { viewModel.saveCurrentAudioToDevice() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioPlaybackCard(
    state: AudioStudioUiState.Ready,
    isArabic: Boolean,
    onDownload: () -> Unit
) {
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var currentSec by remember { mutableIntStateOf(0) }
    var totalSec by remember { mutableIntStateOf(state.durationSec.toInt().coerceAtLeast(1)) }

    DisposableEffect(state.filePath) {
        val player = MediaPlayer().apply {
            setDataSource(state.filePath)
            prepare()
            setOnCompletionListener {
                isPlaying = false
                progress = 1f
            }
        }
        mediaPlayer = player
        totalSec = (player.duration / 1000).coerceAtLeast(1)
        progress = 0f
        currentSec = 0
        isPlaying = false

        onDispose {
            try {
                if (player.isPlaying) player.stop()
                player.release()
            } catch (_: Exception) {
            }
            mediaPlayer = null
        }
    }

    LaunchedEffect(isPlaying, state.filePath) {
        while (isPlaying) {
            val mp = mediaPlayer ?: break
            try {
                if (mp.duration > 0) {
                    val pos = mp.currentPosition
                    progress = (pos.toFloat() / mp.duration.toFloat()).coerceIn(0f, 1f)
                    currentSec = pos / 1000
                }
            } catch (_: Exception) {
                break
            }
            delay(150L)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "المقطع الصوتي جاهز" else "Audio Clip Ready",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.engineNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", currentSec / 60, currentSec % 60),
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = String.format(Locale.US, "%02d:%02d", totalSec / 60, totalSec % 60),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val mp = mediaPlayer ?: return@OutlinedButton
                        if (isPlaying) {
                            mp.pause()
                            isPlaying = false
                        } else {
                            if (progress >= 0.99f) {
                                mp.seekTo(0)
                                progress = 0f
                            }
                            mp.start()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("play_pause_generated_audio_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isPlaying) {
                            if (isArabic) "إيقاف" else "Pause"
                        } else {
                            if (isArabic) "تشغيل" else "Play"
                        }
                    )
                }

                Button(
                    onClick = onDownload,
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("download_generated_audio_button")
                ) {
                    Icon(
                        imageVector = if (state.savedFileName != null) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (state.savedFileName != null) {
                            if (isArabic) "تم الحفظ في الموسيقى" else "Saved to Music"
                        } else {
                            if (isArabic) "تنزيل WAV" else "Download WAV"
                        }
                    )
                }
            }
        }
    }
}
