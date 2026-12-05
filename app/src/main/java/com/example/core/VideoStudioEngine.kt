package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Base64
import com.example.model.VideoAspectPreset
import com.example.model.VideoCameraMotion
import com.example.model.VideoQualityPreset
import com.example.model.VideoVisualStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.cos

object VideoStudioEngine {

    /** Reject empty and obvious sample credentials before any outbound request. */
    fun isUsableApiKey(apiKey: String): Boolean {
        val value = apiKey.trim()
        val normalized = value.lowercase()
        return value.isNotEmpty() &&
            !normalized.contains("placeholder") &&
            !normalized.contains("your_api") &&
            !normalized.contains("your-api") &&
            !normalized.contains("changeme") &&
            !normalized.contains("replace_me") &&
            normalized != "test" && normalized != "demo" &&
            !value.startsWith("<") && !value.endsWith("...")
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun requestExternalVideoApi(
        context: Context,
        endpointUrl: String,
        apiKey: String,
        prompt: String,
        style: VideoVisualStyle,
        motion: VideoCameraMotion,
        aspect: VideoAspectPreset,
        durationSeconds: Int
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val trimmedUrl = endpointUrl.trim()
            if (!isUsableApiKey(apiKey)) {
                return@withContext Result.failure(IllegalArgumentException("VIDEO_API_KEY_MISSING_OR_PLACEHOLDER"))
            }
            if (!trimmedUrl.startsWith("https://")) {
                return@withContext Result.failure(
                    IllegalArgumentException("Video API URL must start with https://")
                )
            }
            val payload = JSONObject().apply {
                put("prompt", prompt)
                put("style", style.promptCue)
                put("camera_motion", motion.name.lowercase())
                put("aspect_ratio", aspect.label)
                put("duration_seconds", durationSeconds)
            }.toString()

            val reqBuilder = Request.Builder()
                .url(trimmedUrl)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Accept", "application/json, video/mp4")

            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val error = if (resp.code == 401 || resp.code == 403) {
                        "VIDEO_API_KEY_REJECTED"
                    } else {
                        "Video API HTTP ${resp.code}: ${resp.message}"
                    }
                    return@withContext Result.failure(IllegalStateException(error))
                }
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val rawBytes = resp.body?.bytes()
                    ?: return@withContext Result.failure(IllegalStateException("Empty response body from Video API"))

                val outFile = File(context.cacheDir, "iraqiai_ext_vid_${System.currentTimeMillis()}.mp4")
                if ("video/" in contentType) {
                    outFile.writeBytes(rawBytes)
                    return@withContext Result.success(outFile)
                }

                val json = JSONObject(String(rawBytes, Charsets.UTF_8))
                val b64 = json.optString("video_base64")
                    .ifBlank { json.optString("b64_mp4") }
                if (b64.isNotBlank()) {
                    outFile.writeBytes(Base64.decode(b64, Base64.DEFAULT))
                    return@withContext Result.success(outFile)
                }

                val videoUrl = json.optString("video_url")
                    .ifBlank { json.optString("url") }
                    .ifBlank { json.optJSONObject("data")?.optString("url").orEmpty() }
                if (videoUrl.startsWith("https://")) {
                    val downloadReq = Request.Builder().url(videoUrl).get().build()
                    httpClient.newCall(downloadReq).execute().use { dlResp ->
                        if (!dlResp.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("Failed downloading generated video (HTTP ${dlResp.code})")
                            )
                        }
                        val vidBytes = dlResp.body?.bytes()
                            ?: return@withContext Result.failure(IllegalStateException("Downloaded video file was empty"))
                        outFile.writeBytes(vidBytes)
                        return@withContext Result.success(outFile)
                    }
                }

                Result.failure(
                    IllegalStateException("External API response did not contain MP4 bytes, video_url, or video_base64.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun encodeKeyframesToMp4(
        context: Context,
        bitmaps: List<Bitmap>,
        aspect: VideoAspectPreset,
        motion: VideoCameraMotion,
        quality: VideoQualityPreset,
        durationSeconds: Int,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        if (bitmaps.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No storyboard frames to encode"))
        }

        val candidates = listOf(
            aspect.width to aspect.height,
            fallbackWidth(aspect) to fallbackHeight(aspect)
        )

        var lastError: Exception? = null
        for ((w, h) in candidates) {
            currentCoroutineContext().ensureActive()
            val outFile = File(context.cacheDir, "iraqiai_vid_${System.currentTimeMillis()}.mp4")
            try {
                encodeInternal(
                    outFile = outFile,
                    bitmaps = bitmaps,
                    width = w,
                    height = h,
                    bitrate = quality.bitrate,
                    motion = motion,
                    durationSeconds = durationSeconds,
                    onProgress = onProgress
                )
                if (outFile.exists() && outFile.length() > 1024L) {
                    return@withContext Result.success(outFile)
                }
            } catch (e: CancellationException) {
                outFile.delete()
                throw e
            } catch (e: Exception) {
                outFile.delete()
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("H.264 video encoding failed on this device"))
    }

    private fun fallbackWidth(aspect: VideoAspectPreset): Int = when (aspect) {
        VideoAspectPreset.LANDSCAPE_16_9 -> 640
        VideoAspectPreset.PORTRAIT_9_16 -> 368
        VideoAspectPreset.SQUARE_1_1 -> 512
    }

    private fun fallbackHeight(aspect: VideoAspectPreset): Int = when (aspect) {
        VideoAspectPreset.LANDSCAPE_16_9 -> 368
        VideoAspectPreset.PORTRAIT_9_16 -> 640
        VideoAspectPreset.SQUARE_1_1 -> 512
    }

    private suspend fun encodeInternal(
        outFile: File,
        bitmaps: List<Bitmap>,
        width: Int,
        height: Int,
        bitrate: Int,
        motion: VideoCameraMotion,
        durationSeconds: Int,
        onProgress: (Float) -> Unit
    ) {
        val fps = 24
        val totalFrames = (durationSeconds * fps).coerceAtLeast(fps * 2)
        val mime = MediaFormat.MIMETYPE_VIDEO_AVC
        val format = MediaFormat.createVideoFormat(mime, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null
        var muxerStarted = false
        var trackIndex = -1

        try {
            encoder = MediaCodec.createEncoderByType(mime)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val matrix = Matrix()

            val framesPerBeat = totalFrames.toFloat() / bitmaps.size.toFloat()
            val crossfadeFrames = (fps * 0.45f).coerceAtMost(framesPerBeat * 0.45f)

            for (frameIdx in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()

                val progress = frameIdx.toFloat() / (totalFrames - 1).coerceAtLeast(1)
                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    drawAnimatedFrame(
                        canvas = canvas,
                        width = width,
                        height = height,
                        bitmaps = bitmaps,
                        frameIdx = frameIdx,
                        framesPerBeat = framesPerBeat,
                        crossfadeFrames = crossfadeFrames,
                        globalProgress = progress,
                        motion = motion,
                        paint = paint,
                        matrix = matrix
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                // Drain available encoded buffers after posting frame
                val drained = drainEncoder(
                    encoder = encoder,
                    muxer = muxer,
                    bufferInfo = bufferInfo,
                    endOfStream = false,
                    trackIndex = trackIndex,
                    muxerStarted = muxerStarted
                )
                trackIndex = drained.first
                muxerStarted = drained.second

                if (frameIdx % 4 == 0 || frameIdx == totalFrames - 1) {
                    onProgress(progress)
                }
            }

            encoder.signalEndOfInputStream()
            drainEncoder(
                encoder = encoder,
                muxer = muxer,
                bufferInfo = bufferInfo,
                endOfStream = true,
                trackIndex = trackIndex,
                muxerStarted = muxerStarted
            )
        } finally {
            try {
                encoder?.stop()
            } catch (_: Exception) {
            }
            try {
                encoder?.release()
            } catch (_: Exception) {
            }
            try {
                inputSurface?.release()
            } catch (_: Exception) {
            }
            if (muxerStarted) {
                try {
                    muxer?.stop()
                } catch (_: Exception) {
                }
            }
            try {
                muxer?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun drawAnimatedFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        bitmaps: List<Bitmap>,
        frameIdx: Int,
        framesPerBeat: Float,
        crossfadeFrames: Float,
        globalProgress: Float,
        motion: VideoCameraMotion,
        paint: Paint,
        matrix: Matrix
    ) {
        canvas.drawColor(0xFF0A0D14.toInt())
        val rawBeatPos = frameIdx / framesPerBeat
        val idxA = rawBeatPos.toInt().coerceIn(0, bitmaps.lastIndex)
        val localBeatOffset = frameIdx - (idxA * framesPerBeat)
        val idxB = (idxA + 1).coerceAtMost(bitmaps.lastIndex)

        val remainingInBeat = framesPerBeat - localBeatOffset
        val blendAlpha = if (idxB != idxA && remainingInBeat < crossfadeFrames && crossfadeFrames > 0f) {
            val raw = 1f - (remainingInBeat / crossfadeFrames)
            // Smoothstep easing
            val t = raw.coerceIn(0f, 1f)
            t * t * (3f - 2f * t)
        } else {
            0f
        }

        drawBitmapWithKenBurns(
            canvas = canvas,
            bitmap = bitmaps[idxA],
            canvasW = width,
            canvasH = height,
            t = globalProgress,
            motion = motion,
            alpha = ((1f - blendAlpha) * 255f).toInt().coerceIn(0, 255),
            paint = paint,
            matrix = matrix
        )

        if (blendAlpha > 0.01f && idxB != idxA) {
            drawBitmapWithKenBurns(
                canvas = canvas,
                bitmap = bitmaps[idxB],
                canvasW = width,
                canvasH = height,
                t = globalProgress,
                motion = motion,
                alpha = (blendAlpha * 255f).toInt().coerceIn(0, 255),
                paint = paint,
                matrix = matrix
            )
        }

        // Fallback anti-clipping border safety (ensures frame rect fills fully)
        paint.alpha = 255
    }

    private fun drawBitmapWithKenBurns(
        canvas: Canvas,
        bitmap: Bitmap,
        canvasW: Int,
        canvasH: Int,
        t: Float,
        motion: VideoCameraMotion,
        alpha: Int,
        paint: Paint,
        matrix: Matrix
    ) {
        if (alpha <= 0) return
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val cw = canvasW.toFloat()
        val ch = canvasH.toFloat()

        val coverScale = maxOf(cw / bw, ch / bh)
        val zoomFactor = when (motion) {
            VideoCameraMotion.SLOW_ZOOM_IN -> 1.0f + 0.14f * t
            VideoCameraMotion.PAN_RIGHT,
            VideoCameraMotion.PAN_LEFT -> 1.12f
            VideoCameraMotion.ORBIT_DRIFT -> 1.08f + 0.05f * cos(t * Math.PI).toFloat().let { 0.5f - 0.5f * it }
            VideoCameraMotion.STATIC_STEADY -> 1.02f
        }
        val finalScale = coverScale * zoomFactor
        val scaledW = bw * finalScale
        val scaledH = bh * finalScale
        val excessX = (scaledW - cw).coerceAtLeast(0f)
        val excessY = (scaledH - ch).coerceAtLeast(0f)

        val panXFraction = when (motion) {
            VideoCameraMotion.PAN_RIGHT -> 0.5f - 0.45f * (t - 0.5f) * 2f
            VideoCameraMotion.PAN_LEFT -> 0.5f + 0.45f * (t - 0.5f) * 2f
            VideoCameraMotion.ORBIT_DRIFT -> 0.5f + 0.35f * kotlin.math.sin(t * Math.PI * 1.5).toFloat()
            VideoCameraMotion.SLOW_ZOOM_IN,
            VideoCameraMotion.STATIC_STEADY -> 0.5f
        }.coerceIn(0f, 1f)

        val panYFraction = when (motion) {
            VideoCameraMotion.ORBIT_DRIFT -> 0.5f + 0.30f * cos(t * Math.PI * 1.2).toFloat()
            else -> 0.5f
        }.coerceIn(0f, 1f)

        val tx = -excessX * panXFraction
        val ty = -excessY * panYFraction

        matrix.reset()
        matrix.postScale(finalScale, finalScale)
        matrix.postTranslate(tx, ty)

        paint.alpha = alpha
        canvas.drawBitmap(bitmap, matrix, paint)
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        trackIndex: Int,
        muxerStarted: Boolean
    ): Pair<Int, Boolean> {
        var currentTrack = trackIndex
        var started = muxerStarted
        val timeoutUs = if (endOfStream) 10_000L else 0L

        while (true) {
            val outIdx = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!started) {
                        currentTrack = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        started = true
                    }
                }
                outIdx >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIdx)
                    if (encodedData != null && bufferInfo.size > 0 && started &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(currentTrack, encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
        return currentTrack to started
    }
}
