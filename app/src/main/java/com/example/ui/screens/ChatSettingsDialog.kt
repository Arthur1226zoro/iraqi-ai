package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.AiMood
import com.example.model.ExpertDomain
import com.example.model.VoiceProfile

@Composable
fun ChatSettingsDialog(
    isArabic: Boolean,
    autoSpeak: Boolean,
    webSearch: Boolean,
    selectedDomain: ExpertDomain,
    selectedMood: AiMood,
    voiceProfile: VoiceProfile,
    onAutoSpeakChange: (Boolean) -> Unit,
    onWebSearchChange: (Boolean) -> Unit,
    onDomainChange: (ExpertDomain) -> Unit,
    onMoodChange: (AiMood) -> Unit,
    onVoiceProfileChange: (VoiceProfile) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isArabic) "إعدادات المحادثة" else "Chat settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isArabic) "النطق التلقائي للردود" else "Auto-read responses")
                    Switch(checked = autoSpeak, onCheckedChange = onAutoSpeakChange)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isArabic) "البحث في الويب" else "Web search")
                    Switch(checked = webSearch, onCheckedChange = onWebSearchChange)
                }
                Text(if (isArabic) "مجال الخبرة" else "Expert domain", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpertDomain.entries.forEach { item ->
                        FilterChip(selected = selectedDomain == item, onClick = { onDomainChange(item) },
                            label = { Text(if (isArabic) item.labelAr else item.labelEn) })
                    }
                }
                Text(if (isArabic) "أسلوب الرد" else "Response style", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiMood.entries.forEach { item ->
                        FilterChip(selected = selectedMood == item, onClick = { onMoodChange(item) },
                            label = { Text(if (isArabic) item.labelAr else item.labelEn) })
                    }
                }
                Text(if (isArabic) "الصوت المستخدم" else "Assistant voice", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoiceProfile.entries.forEach { item ->
                        FilterChip(selected = voiceProfile == item, onClick = { onVoiceProfileChange(item) },
                            label = { Text(if (isArabic) item.labelAr else item.labelEn) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isArabic) "تم" else "Done") }
        }
    )
}
