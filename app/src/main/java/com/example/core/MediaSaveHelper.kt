package com.example.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.TargetImageFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class SavedExportResult(
    val fileName: String,
    val uri: Uri?
)

object MediaSaveHelper {
    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String = "IraqiAI"
    ): Result<String> = saveBitmapWithFormat(
        context = context,
        bitmap = bitmap,
        format = TargetImageFormat.PNG,
        quality = 100,
        fileNamePrefix = fileNamePrefix
    ).map { it.fileName }

    suspend fun saveBitmapWithFormat(
        context: Context,
        bitmap: Bitmap,
        format: TargetImageFormat,
        quality: Int = 92,
        fileNamePrefix: String = "IraqiAI"
    ): Result<SavedExportResult> = withContext(Dispatchers.IO) {
        try {
            val fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.${format.extension}"
            val compressFormat = when (format) {
                TargetImageFormat.PNG -> Bitmap.CompressFormat.PNG
                TargetImageFormat.JPG -> Bitmap.CompressFormat.JPEG
                TargetImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            val safeQuality = if (format == TargetImageFormat.PNG) 100 else quality.coerceIn(20, 100)
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/IraqiAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Failed to create MediaStore entry"))

                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(compressFormat, safeQuality, out)
                } ?: return@withContext Result.failure(IllegalStateException("Failed to open output stream"))

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(SavedExportResult(fileName, uri))
            } else {
                val picturesDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    ?: context.filesDir
                val targetDir = File(picturesDir, "IraqiAI").apply { mkdirs() }
                val file = File(targetDir, fileName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(compressFormat, safeQuality, out)
                }
                Result.success(SavedExportResult(fileName, Uri.fromFile(file)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveDocumentBytesToDownloads(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String
    ): Result<SavedExportResult> = withContext(Dispatchers.IO) {
        try {
            val cleanName = fileName.replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF]"), "_")
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/IraqiAI")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Failed to create Downloads entry"))

                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: return@withContext Result.failure(IllegalStateException("Failed to open Downloads stream"))

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(SavedExportResult(cleanName, uri))
            } else {
                val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                val targetDir = File(downloadsDir, "IraqiAI").apply { mkdirs() }
                val file = File(targetDir, cleanName)
                FileOutputStream(file).use { out ->
                    out.write(bytes)
                }
                Result.success(SavedExportResult(cleanName, Uri.fromFile(file)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveVideoFileToGallery(
        context: Context,
        sourceFile: File,
        fileNamePrefix: String = "IraqiAI_Video"
    ): Result<SavedExportResult> = withContext(Dispatchers.IO) {
        try {
            val fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.mp4"
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/IraqiAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Failed to create MediaStore Video entry"))
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return@withContext Result.failure(IllegalStateException("Failed to open video output stream"))
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(SavedExportResult(fileName, uri))
            } else {
                val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
                val targetDir = File(moviesDir, "IraqiAI").apply { mkdirs() }
                val dest = File(targetDir, fileName)
                sourceFile.copyTo(dest, overwrite = true)
                Result.success(SavedExportResult(fileName, Uri.fromFile(dest)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveAudioFileToMusic(
        context: Context,
        sourceFile: File,
        fileNamePrefix: String = "IraqiAI_Voice"
    ): Result<SavedExportResult> = withContext(Dispatchers.IO) {
        try {
            val fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.wav"
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/IraqiAI")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Failed to create MediaStore Audio entry"))
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return@withContext Result.failure(IllegalStateException("Failed to open audio output stream"))
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(SavedExportResult(fileName, uri))
            } else {
                val musicDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
                val targetDir = File(musicDir, "IraqiAI").apply { mkdirs() }
                val dest = File(targetDir, fileName)
                sourceFile.copyTo(dest, overwrite = true)
                Result.success(SavedExportResult(fileName, Uri.fromFile(dest)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
