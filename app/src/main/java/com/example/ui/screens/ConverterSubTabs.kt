package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ConverterUiState
import com.example.model.PdfRenderDpi
import com.example.model.StructuredFormat
import com.example.model.TargetImageFormat
import com.example.ui.theme.IraqiGreen
import com.example.viewmodel.IraqiAiViewModel

@Composable
fun PdfToImagesTab(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean
) {
    val pages by viewModel.pdfPages.collectAsStateWithLifecycle()
    val dpi by viewModel.pdfRenderDpi.collectAsStateWithLifecycle()
    val targetFormat by viewModel.pdfTargetFormat.collectAsStateWithLifecycle()
    val uiState by viewModel.converterUiState.collectAsStateWithLifecycle()
    val isBusy = uiState is ConverterUiState.Busy

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadPdfForImages(uri)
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
            Text(
                text = if (isArabic) "تحويل صفحات PDF إلى صور" else "PDF to Images (Page by Page)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = if (isArabic) "جودة ودقة التصدير" else "Export Quality / DPI",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PdfRenderDpi.entries.forEach { preset ->
                    FilterChip(
                        selected = dpi == preset,
                        onClick = { viewModel.setPdfRenderDpi(preset) },
                        label = { Text(if (isArabic) preset.labelAr else preset.labelEn) }
                    )
                }
            }

            Text(
                text = if (isArabic) "صيغة الصور الناتجة" else "Output Image Format",
                style = MaterialTheme.typography.labelLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetImageFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = targetFormat == fmt,
                        onClick = { viewModel.setPdfTargetFormat(fmt) },
                        label = { Text(fmt.label) }
                    )
                }
            }

            Button(
                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pick_pdf_to_images_button")
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isArabic) "اختيار ملف PDF وتحويله" else "Pick PDF & Render Pages")
            }

            if (pages.isNotEmpty()) {
                OutlinedButton(
                    onClick = { viewModel.exportAllPdfPagesZip() },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_pdf_pages_zip_button")
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isArabic) "تحميل جميع الصفحات كحزمة ZIP (${pages.size})"
                        else "Download All Pages as ZIP (${pages.size})"
                    )
                }
            }
        }
    }

    pages.forEach { page ->
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "الصفحة ${page.pageIndex + 1}" else "Page ${page.pageIndex + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { viewModel.saveSinglePdfPage(page.pageIndex) },
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (page.savedFileName != null) {
                                if (isArabic) "تم الحفظ ✓" else "Saved ✓"
                            } else {
                                if (isArabic) "حفظ ${targetFormat.label}" else "Save ${targetFormat.label}"
                            }
                        )
                    }
                }
                Image(
                    bitmap = page.bitmap.asImageBitmap(),
                    contentDescription = "PDF Page ${page.pageIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }
    }
}

@Composable
fun ImageFormatTab(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean
) {
    val images by viewModel.batchConvertImages.collectAsStateWithLifecycle()
    val targetFormat by viewModel.imageConvertTargetFormat.collectAsStateWithLifecycle()
    val quality by viewModel.imageConvertQuality.collectAsStateWithLifecycle()
    val uiState by viewModel.converterUiState.collectAsStateWithLifecycle()
    val isBusy = uiState is ConverterUiState.Busy

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.loadImagesForFormatConversion(uris)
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
            Text(
                text = if (isArabic) "تحويل صيغ الصور (PNG / JPG / WEBP)" else "Batch Image Format Converter",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetImageFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = targetFormat == fmt,
                        onClick = { viewModel.setImageConvertTargetFormat(fmt) },
                        label = { Text(fmt.label) }
                    )
                }
            }

            if (targetFormat != TargetImageFormat.PNG) {
                Text(
                    text = if (isArabic) "جودة الضغط: $quality%" else "Compression Quality: $quality%",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = quality.toFloat(),
                    onValueChange = { viewModel.setImageConvertQuality(it.toInt()) },
                    valueRange = 30f..100f
                )
            }

            Button(
                onClick = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pick_images_convert_button")
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isArabic) "اختيار صور للتحويل" else "Pick Images to Convert")
            }

            if (images.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.exportConvertedImages(asZip = false) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "حفظ الكل (${images.size})" else "Save All (${images.size})")
                    }
                    OutlinedButton(
                        onClick = { viewModel.exportConvertedImages(asZip = true) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ZIP")
                    }
                }
            }
        }
    }

    images.forEach { item ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    bitmap = item.bitmap.asImageBitmap(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.bitmap.width}×${item.bitmap.height} → ${targetFormat.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.savedFileName != null) {
                        Text(
                            text = "✓ ${item.savedFileName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = IraqiGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DataAndOcrTab(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean
) {
    val targetFormat by viewModel.targetStructuredFormat.collectAsStateWithLifecycle()
    val output by viewModel.structuredOutput.collectAsStateWithLifecycle()
    val uiState by viewModel.converterUiState.collectAsStateWithLifecycle()
    val isBusy = uiState is ConverterUiState.Busy
    var sourceInput by remember { mutableStateOf("") }

    val ocrPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.extractTextViaOcr(uri, isPdf = true)
    }
    val ocrImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.extractTextViaOcr(uri, isPdf = false)
    }

    // OCR Section (Extract text from PDF or Image)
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
            Text(
                text = if (isArabic) "استخراج النص من PDF أو الصور (OCR)" else "Extract Text from PDF or Image (OCR)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { ocrPdfLauncher.launch(arrayOf("application/pdf")) },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "من PDF" else "From PDF")
                }
                OutlinedButton(
                    onClick = {
                        ocrImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "من صورة" else "From Image")
                }
            }
        }
    }

    // Data Format Converter (TXT / MD / JSON / CSV)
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
            Text(
                text = if (isArabic) "تحويل الصيغ: TXT / MD / JSON / CSV" else "Data Converter: TXT / MD / JSON / CSV",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = sourceInput,
                onValueChange = { sourceInput = it },
                label = {
                    Text(
                        if (isArabic) "الصق نصاً أو جدول Markdown أو CSV أو JSON"
                        else "Paste text, Markdown table, CSV, or JSON"
                    )
                },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StructuredFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = targetFormat == fmt,
                        onClick = {
                            val toConvert = sourceInput.ifBlank { output }
                            viewModel.convertStructuredData(toConvert, fmt)
                        },
                        label = { Text(fmt.label) }
                    )
                }
            }

            Button(
                onClick = {
                    val toConvert = sourceInput.ifBlank { output }
                    viewModel.convertStructuredData(toConvert, targetFormat)
                },
                enabled = sourceInput.isNotBlank() || output.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.Transform, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "تحويل إلى ${targetFormat.label}" else "Convert to ${targetFormat.label}")
            }

            if (output.isNotBlank()) {
                OutlinedTextField(
                    value = output,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(if (isArabic) "النتيجة" else "Converted Result") },
                    minLines = 4,
                    maxLines = 9,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.exportStructuredFile(output, targetFormat) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "تحميل .${targetFormat.ext}" else "Save .${targetFormat.ext}")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.openTextInConverter(
                                text = output,
                                title = if (isArabic) "مستند مستخرج" else "Extracted Document"
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.TextSnippet, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "تصدير PDF" else "Send to PDF")
                    }
                }
            }
        }
    }
}
