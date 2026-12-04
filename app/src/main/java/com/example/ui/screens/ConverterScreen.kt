package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ConverterTab
import com.example.model.ConverterUiState
import com.example.model.DocumentFontChoice
import com.example.model.DocumentStyleConfig
import com.example.model.MarginPreset
import com.example.model.TargetImageFormat
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.IraqiGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ReadexProFontFamily
import com.example.ui.theme.TajawalFontFamily
import com.example.viewmodel.IraqiAiViewModel
import kotlin.math.roundToInt

private val TEXT_COLOR_SWATCHES = listOf(
    0xFF111827.toInt() to "Ink",
    0xFF000000.toInt() to "Black",
    0xFFF8FAFC.toInt() to "White",
    0xFF007A3D.toInt() to "Iraqi Green",
    0xFF1E3A8A.toInt() to "Navy",
    0xFF991B1B.toInt() to "Crimson"
)

private val BG_COLOR_SWATCHES = listOf(
    0xFFFFFFFF.toInt() to "White",
    0xFFFAF6EE.toInt() to "Warm Paper",
    0xFF0F172A.toInt() to "Dark Slate",
    0xFF0A0E12.toInt() to "Midnight",
    0xFFECFDF5.toInt() to "Mint",
    0xFFF1F5F9.toInt() to "Soft Gray"
)

@Composable
fun ConverterScreen(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val activeTab by viewModel.converterTab.collectAsStateWithLifecycle()
    val uiState by viewModel.converterUiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isDarkUi = prefs.darkModeOverride ?: isSystemInDarkTheme()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 760.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = if (isArabic) "محول الصيغ ومنشئ PDF" else "Format Converter & PDF Studio",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Mode Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConverterTab.entries.forEach { tab ->
                FilterChip(
                    selected = tab == activeTab,
                    onClick = { viewModel.setConverterTab(tab) },
                    label = { Text(if (isArabic) tab.labelAr else tab.labelEn) },
                    modifier = Modifier.testTag("converter_tab_${tab.name}")
                )
            }
        }

        // Status Banner
        AnimatedVisibility(visible = uiState !is ConverterUiState.Idle) {
            ConverterStatusBanner(
                state = uiState,
                onDismiss = { viewModel.clearConverterStatus() }
            )
        }

        when (activeTab) {
            ConverterTab.TEXT_TO_PDF -> TextToPdfAndImageTab(
                viewModel = viewModel,
                isArabic = isArabic,
                isDarkUi = isDarkUi
            )
            ConverterTab.PDF_TO_IMAGES -> PdfToImagesTab(
                viewModel = viewModel,
                isArabic = isArabic
            )
            ConverterTab.IMAGE_FORMAT -> ImageFormatTab(
                viewModel = viewModel,
                isArabic = isArabic
            )
            ConverterTab.DATA_AND_OCR -> DataAndOcrTab(
                viewModel = viewModel,
                isArabic = isArabic
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TextToPdfAndImageTab(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean,
    isDarkUi: Boolean
) {
    val title by viewModel.converterTitle.collectAsStateWithLifecycle()
    val text by viewModel.converterText.collectAsStateWithLifecycle()
    val style by viewModel.converterStyle.collectAsStateWithLifecycle()
    val uiState by viewModel.converterUiState.collectAsStateWithLifecycle()
    var cardExportFormat by remember { mutableStateOf(TargetImageFormat.PNG) }

    val textFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadTextFileIntoConverter(uri)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "تحويل النص إلى PDF أو صورة" else "Text / Reply to PDF or Image",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = { textFilePicker.launch(arrayOf("text/*", "application/json")) },
                    modifier = Modifier.testTag("pick_text_file_for_pdf")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "استيراد ملف" else "Load File")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { viewModel.updateConverterTitle(it) },
                label = { Text(if (isArabic) "عنوان المستند (اختياري)" else "Document Title (Optional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = text,
                onValueChange = { viewModel.updateConverterText(it) },
                label = {
                    Text(
                        if (isArabic) "النص أو رد Iraqi AI المراد تحويله"
                        else "Text or Iraqi AI response to export"
                    )
                },
                minLines = 5,
                maxLines = 10,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("converter_text_input")
            )
        }
    }

    // Style & Typography Controls
    StyleCustomizationPanel(
        style = style,
        isArabic = isArabic,
        onUpdateStyle = { updater -> viewModel.updateConverterStyle(updater) }
    )

    // Live WYSIWYG Preview
    LiveDocumentPreviewCard(
        title = title,
        text = text,
        style = style,
        isArabic = isArabic,
        isDarkUi = isDarkUi
    )

    // Export Actions
    val isBusy = uiState is ConverterUiState.Busy
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = { viewModel.exportTextToPdf(isDarkUi) },
            enabled = text.isNotBlank() && !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("export_pdf_button")
        ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isArabic) "توليد وتحميل ملف PDF" else "Build & Download PDF")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TargetImageFormat.entries.forEach { fmt ->
                FilterChip(
                    selected = cardExportFormat == fmt,
                    onClick = { cardExportFormat = fmt },
                    label = { Text(fmt.label) }
                )
            }
            OutlinedButton(
                onClick = { viewModel.exportTextToStyledImage(cardExportFormat, isDarkUi) },
                enabled = text.isNotBlank() && !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_text_image_button")
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isArabic) "حفظ كصورة" else "Save Image",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StyleCustomizationPanel(
    style: DocumentStyleConfig,
    isArabic: Boolean,
    onUpdateStyle: ((DocumentStyleConfig) -> DocumentStyleConfig) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = if (isArabic) "حفظ التنسيق والألوان الأصلية" else "Preserve Original Style & Colors",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isArabic) "أوقف التبديل لتخصيص الخط والألوان والهوامش" else "Turn off to customize font, colors & margins",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = style.preserveOriginalStyle,
                    onCheckedChange = { checked ->
                        onUpdateStyle { it.copy(preserveOriginalStyle = checked) }
                    },
                    modifier = Modifier.testTag("preserve_style_switch")
                )
            }

            // Font Family Selection (always usable, highlighted in custom mode)
            Text(
                text = if (isArabic) "الخط" else "Font Family",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DocumentFontChoice.entries.forEach { font ->
                    FilterChip(
                        selected = style.fontChoice == font,
                        onClick = { onUpdateStyle { it.copy(fontChoice = font) } },
                        label = { Text(if (isArabic) font.labelAr else font.labelEn) }
                    )
                }
            }

            // Font Size Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isArabic) "حجم الخط: ${style.fontSizeSp.roundToInt()} pt" else "Font Size: ${style.fontSizeSp.roundToInt()} pt",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val dirLabel = when (style.forceRtl) {
                        null -> if (isArabic) "اتجاه تلقائي" else "Auto Dir"
                        true -> "RTL"
                        false -> "LTR"
                    }
                    FilterChip(
                        selected = style.forceRtl != null,
                        onClick = {
                            onUpdateStyle {
                                val next = when (it.forceRtl) {
                                    null -> true
                                    true -> false
                                    false -> null
                                }
                                it.copy(forceRtl = next)
                            }
                        },
                        label = { Text(dirLabel) }
                    )
                }
            }
            Slider(
                value = style.fontSizeSp,
                onValueChange = { size -> onUpdateStyle { it.copy(fontSizeSp = size) } },
                valueRange = 10f..24f
            )

            // Margin Preset
            Text(
                text = if (isArabic) "الهوامش" else "Page Margins",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MarginPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = style.marginPreset == preset,
                        onClick = { onUpdateStyle { it.copy(marginPreset = preset) } },
                        label = { Text(if (isArabic) preset.labelAr else preset.labelEn) }
                    )
                }
            }

            // Custom Colors (enabled when preserveOriginalStyle == false)
            AnimatedVisibility(visible = !style.preserveOriginalStyle) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    Text(
                        text = if (isArabic) "لون النص" else "Text Color",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TEXT_COLOR_SWATCHES.forEach { (argb, name) ->
                            ColorSwatchDot(
                                color = Color(argb),
                                selected = style.textColorArgb == argb,
                                label = name,
                                onClick = { onUpdateStyle { it.copy(textColorArgb = argb) } }
                            )
                        }
                    }

                    Text(
                        text = if (isArabic) "لون الخلفية" else "Background Color",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BG_COLOR_SWATCHES.forEach { (argb, name) ->
                            ColorSwatchDot(
                                color = Color(argb),
                                selected = style.backgroundColorArgb == argb,
                                label = name,
                                onClick = { onUpdateStyle { it.copy(backgroundColorArgb = argb) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchDot(
    color: Color,
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) IraqiGreen else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun LiveDocumentPreviewCard(
    title: String,
    text: String,
    style: DocumentStyleConfig,
    isArabic: Boolean,
    isDarkUi: Boolean
) {
    val previewBg = if (style.preserveOriginalStyle) {
        if (isDarkUi) Color(0xFF111820) else Color.White
    } else {
        Color(style.backgroundColorArgb)
    }
    val previewFg = if (style.preserveOriginalStyle) {
        if (isDarkUi) Color(0xFFF1F5F9) else Color(0xFF111827)
    } else {
        Color(style.textColorArgb)
    }
    val fontFamily: FontFamily = when (style.fontChoice) {
        DocumentFontChoice.CAIRO -> CairoFontFamily
        DocumentFontChoice.TAJAWAL -> TajawalFontFamily
        DocumentFontChoice.AMIRI -> AmiriFontFamily
        DocumentFontChoice.READEX_PRO -> ReadexProFontFamily
        DocumentFontChoice.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    }
    val sampleText = text.ifBlank {
        if (isArabic) "معاينة حية للمستند قبل التحميل النهائي — Iraqi AI يدعم العربية RTL والإنجليزية بسلاسة."
        else "Live document preview before final export — Iraqi AI supports Arabic RTL and English cleanly."
    }
    val isRtlPreview = style.forceRtl ?: Regex("[\\u0600-\\u06FF]").containsMatchIn(sampleText)
    val previewDir = if (isRtlPreview) LayoutDirection.Rtl else LayoutDirection.Ltr
    val marginDp = (style.marginPreset.marginPt * 0.45f).dp

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (isArabic) "معاينة المستند قبل التحميل" else "Live Preview Before Download",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        CompositionLocalProvider(LocalLayoutDirection provides previewDir) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = previewBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 260.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(marginDp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(IraqiGreen)
                    )
                    Spacer(Modifier.height(10.dp))
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            color = previewFg,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (style.fontSizeSp + 3f).sp
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = sampleText.take(650),
                        color = previewFg,
                        fontFamily = fontFamily,
                        fontSize = style.fontSizeSp.sp,
                        lineHeight = (style.fontSizeSp * 1.45f).sp,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ConverterStatusBanner(
    state: ConverterUiState,
    onDismiss: () -> Unit
) {
    val bg = when (state) {
        is ConverterUiState.Busy -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        is ConverterUiState.Success -> IraqiGreen.copy(alpha = 0.16f)
        is ConverterUiState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
        ConverterUiState.Idle -> Color.Transparent
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state) {
                is ConverterUiState.Busy -> {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
                is ConverterUiState.Success -> {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = IraqiGreen)
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
                is ConverterUiState.Error -> {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
                ConverterUiState.Idle -> Unit
            }
        }
    }
}
