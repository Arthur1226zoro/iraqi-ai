package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.AttachmentItem
import com.example.model.AttachmentStatus
import com.example.model.AttachmentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

class AttachmentProcessor(
    private val context: Context,
    private val aiEngine: IraqiAiEngine
) {
    private val batchSemaphore = Semaphore(3)

    private val codeExtensions = setOf(
        "kt", "kts", "java", "py", "js", "jsx", "ts", "tsx", "html", "htm", "css",
        "json", "xml", "yaml", "yml", "md", "sql", "sh", "c", "cpp", "h", "hpp",
        "rs", "go", "dart", "swift", "rb", "php", "gradle", "properties", "toml"
    )

    fun createQueuedItem(uri: Uri, forceImage: Boolean = false): AttachmentItem {
        val cr = context.contentResolver
        var displayName = uri.lastPathSegment ?: "file"
        var sizeBytes = 0L
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

        val mime = cr.getType(uri).orEmpty()
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val type = when {
            forceImage || mime.startsWith("image/") -> AttachmentType.IMAGE
            ext in codeExtensions || mime.contains("json") || mime.contains("xml") || mime.contains("javascript") -> AttachmentType.CODE
            else -> AttachmentType.DOCUMENT
        }

        return AttachmentItem(
            id = UUID.randomUUID().toString(),
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mime,
            sizeBytes = sizeBytes,
            type = type,
            status = AttachmentStatus.QUEUED,
            progress = 0.05f
        )
    }

    suspend fun processBatch(
        items: List<AttachmentItem>,
        totalExistingImages: Int,
        onItemUpdated: (AttachmentItem) -> Unit
    ) = coroutineScope {
        items.mapIndexed { index, item ->
            async(Dispatchers.IO) {
                batchSemaphore.withPermit {
                    processSingle(
                        item = item,
                        needsVisualIndexOnly = (totalExistingImages + index) >= 6,
                        onItemUpdated = onItemUpdated
                    )
                }
            }
        }.awaitAll()
    }

    private suspend fun processSingle(
        item: AttachmentItem,
        needsVisualIndexOnly: Boolean,
        onItemUpdated: (AttachmentItem) -> Unit
    ) {
        onItemUpdated(item.copy(status = AttachmentStatus.PROCESSING, progress = 0.25f))
        try {
            val uri = Uri.parse(item.uriString)
            if (item.type == AttachmentType.IMAGE) {
                val (thumb, compressedBytes) = withContext(Dispatchers.IO) {
                    decodeAndCompressImage(uri)
                }
                if (thumb == null || compressedBytes == null) {
                    onItemUpdated(
                        item.copy(
                            status = AttachmentStatus.FAILED,
                            progress = 1f,
                            errorMessage = "Could not decode image"
                        )
                    )
                    return
                }
                onItemUpdated(item.copy(status = AttachmentStatus.PROCESSING, progress = 0.65f, thumbnail = thumb))
                val summary = if (needsVisualIndexOnly) {
                    aiEngine.summarizeImageForOverflow(item.displayName, thumb)
                } else {
                    "${thumb.width}x${thumb.height} (${compressedBytes.size / 1024} KB)"
                }
                onItemUpdated(
                    item.copy(
                        status = AttachmentStatus.INDEXED,
                        progress = 1f,
                        thumbnail = thumb,
                        imageBytes = if (needsVisualIndexOnly) null else compressedBytes,
                        indexedSummary = summary
                    )
                )
            } else {
                val textContent = withContext(Dispatchers.IO) {
                    readTextSafely(uri)
                }
                onItemUpdated(item.copy(status = AttachmentStatus.PROCESSING, progress = 0.65f))
                val summary = if (textContent.length > 3500) {
                    aiEngine.summarizeTextForIndexing(item.displayName, textContent)
                } else if (textContent.isNotBlank()) {
                    "${textContent.lines().size} lines"
                } else {
                    "Binary/Document file (${item.mimeType.ifBlank { "unknown" }})"
                }
                onItemUpdated(
                    item.copy(
                        status = AttachmentStatus.INDEXED,
                        progress = 1f,
                        extractedText = textContent.take(32_000),
                        indexedSummary = summary
                    )
                )
            }
        } catch (e: Exception) {
            onItemUpdated(
                item.copy(
                    status = AttachmentStatus.FAILED,
                    progress = 1f,
                    errorMessage = e.localizedMessage ?: "Processing failed"
                )
            )
        }
    }

    fun decodeAndCompressImage(uri: Uri, maxDim: Int = 1280): Pair<Bitmap?, ByteArray?> {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null to null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null to null

        val out = ByteArrayOutputStream()
        decoded.compress(Bitmap.CompressFormat.JPEG, 84, out)
        return decoded to out.toByteArray()
    }

    private fun readTextSafely(uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(128 * 1024) // Read up to 128 KB safely per file
            val out = ByteArrayOutputStream()
            var total = 0
            while (total < 128 * 1024) {
                val read = input.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
                total += read
            }
            out.toByteArray()
        } ?: return ""

        // Check if likely binary (null bytes in first 512 bytes)
        val sampleLen = minOf(512, bytes.size)
        val hasNullByte = (0 until sampleLen).any { bytes[it] == 0.toByte() }
        if (hasNullByte) {
            return "[Binary document attached: ${bytes.size} bytes read. Summarize or inspect metadata.]"
        }
        return String(bytes, Charsets.UTF_8)
    }
}
