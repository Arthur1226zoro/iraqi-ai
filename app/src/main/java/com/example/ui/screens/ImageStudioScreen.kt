package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppDestination
import com.example.model.ImageAspectPreset
import com.example.model.ImageQualityPreset
import com.example.model.ImageStylePreset
import com.example.ui.theme.IraqiGold
import com.example.viewmodel.ImageGenUiState
import com.example.viewmodel.IraqiAiViewModel
import com.example.viewmodel.StreamState

@Composable
fun ImageStudioScreen(
    viewModel: IraqiAiViewModel,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppDestination.CHAT)
    }

    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val quality by viewModel.selectedImageQuality.collectAsStateWithLifecycle()
    val style by viewModel.selectedImageStyle.collectAsStateWithLifecycle()
    val aspect by viewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val refBitmap by viewModel.imageReferenceBitmap.collectAsStateWithLifecycle()
    val historyState by viewModel.generatedImagesHistory.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var showFullscreenZoom by remember { mutableStateOf(false) }

    val refImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setImageReferenceUri(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = if (isArabic) "استوديو رسم وتوليد الصور (حتى 8K)" else "AI Image Generation & Editing Studio (Up to 8K)",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = {
                Text(if (isArabic) "صف الصورة أو التعديل المطلوب" else "Describe the image or edit instruction")
            },
            placeholder = {
                Text(
                    if (isArabic) {
                        "مثال: بغداد المستقبلية على ضفاف دجلة ليلاً بإضاءة سينمائية"
                    } else {
                        "e.g. Futuristic Baghdad along the Tigris river at dusk, cinematic lighting"
                    }
                )
            },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("image_studio_prompt_input")
        )

        // Optional Reference Image for Image-to-Image editing
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    refImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.testTag("pick_reference_image_button")
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isArabic) "إرفاق صورة للتعديل (اختياري)" else "Attach Image to Edit (Optional)"
                )
            }

            if (refBitmap != null) {
                Box {
                    Image(
                        bitmap = refBitmap!!.asImageBitmap(),
                        contentDescription = "Reference image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    IconButton(
                        onClick = { viewModel.setImageReferenceUri(null) },
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.TopEnd)
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear reference", tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }

        // Quality Selector (Low/Draft -> Standard -> HD -> 8K Ultra)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = IraqiGold, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isArabic) "جودة ودقة الصورة" else "Quality & Detail Level",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImageQualityPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preset == quality,
                        onClick = { viewModel.setImageQuality(preset) },
                        label = {
                            Text(if (isArabic) "${preset.labelAr} (${preset.badge})" else "${preset.labelEn} (${preset.badge})")
                        },
                        modifier = Modifier.testTag("quality_chip_${preset.name}")
                    )
                }
            }
        }

        // Artistic Style Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isArabic) "النمط الفني" else "Artistic Style",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImageStylePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preset == style,
                        onClick = { viewModel.setImageStyle(preset) },
                        label = { Text(if (isArabic) preset.labelAr else preset.labelEn) },
                        modifier = Modifier.testTag("style_chip_${preset.name}")
                    )
                }
            }
        }

        // Aspect Ratio Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isArabic) "أبعاد الصورة" else "Aspect Ratio",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImageAspectPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preset == aspect,
                        onClick = { viewModel.setImageAspectRatio(preset) },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("aspect_chip_${preset.name}")
                    )
                }
            }
        }

        Button(
            onClick = { viewModel.generateImage(prompt) },
            enabled = prompt.isNotBlank() && imageGenState !is ImageGenUiState.Loading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("generate_image_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (refBitmap != null) {
                    if (isArabic) "تعديل ورسم الصورة" else "Edit & Render Image"
                } else {
                    if (isArabic) "توليد الصورة الآن" else "Generate Image"
                },
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Output Stage
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                when (val state = imageGenState) {
                    is ImageGenUiState.Idle -> {
                        Text(
                            text = if (isArabic) {
                                "ستظهر الصورة المولّدة هنا مع خيارات التكبير والتحميل المباشر."
                            } else {
                                "Your generated image will appear here with zoom preview & direct download."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is ImageGenUiState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 32.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = if (isArabic) {
                                    "جاري رسم الصورة بجودة ${quality.badge} (قد يستغرق 30-60 ثانية)..."
                                } else {
                                    "Synthesizing ${quality.badge} artwork (may take 30-60s)..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    is ImageGenUiState.Error -> {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    is ImageGenUiState.Success -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showFullscreenZoom = true }
                            ) {
                                Image(
                                    bitmap = state.bitmap.asImageBitmap(),
                                    contentDescription = "Generated artwork",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom", tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${state.bitmap.width}×${state.bitmap.height}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.saveCurrentGeneratedImage() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("save_generated_image_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (state.savedFileName != null) {
                                            if (isArabic) "تم الحفظ في المعرض ✓" else "Saved to Gallery ✓"
                                        } else {
                                            if (isArabic) "تحميل وحفظ" else "Download & Save"
                                        }
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showFullscreenZoom = true },
                                    modifier = Modifier.testTag("zoom_generated_image_button")
                                ) {
                                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isArabic) "تكبير" else "Zoom")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Prompt History
        val records = (historyState as? StreamState.Success)?.data.orEmpty()
        if (records.isNotEmpty()) {
            Text(
                text = if (isArabic) "سجل الطلبات السابقة" else "Recent Generation Prompts",
                style = MaterialTheme.typography.titleMedium
            )
            records.take(6).forEach { rec ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { prompt = rec.prompt }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = rec.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${rec.quality} • ${rec.style} • ${rec.aspectRatio}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showFullscreenZoom && imageGenState is ImageGenUiState.Success) {
        val bmp = (imageGenState as ImageGenUiState.Success).bitmap
        var scale by remember { mutableFloatStateOf(1f) }
        var offsetX by remember { mutableFloatStateOf(0f) }
        var offsetY by remember { mutableFloatStateOf(0f) }

        Dialog(
            onDismissRequest = { showFullscreenZoom = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offsetX += pan.x
                            offsetY += pan.y
                        }
                    }
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Zoomed artwork",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f))
                        .align(Alignment.Center)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
                IconButton(
                    onClick = { showFullscreenZoom = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Zoom", tint = Color.White)
                }
            }
        }
    }
}
