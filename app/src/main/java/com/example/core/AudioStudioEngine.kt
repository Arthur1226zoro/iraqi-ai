package com.example.core

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.ai.IraqiAiEngine
import com.example.model.AnimalSoundPreset
import com.example.model.HumanVoicePersona
import com.example.model.VoiceCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class GeneratedAudioOutput(
    val wavFile: File,
    val fileName: String,
    val durationSec: Float,
    val engineNote: String
)

object AudioStudioEngine {

    private const val STANDARD_SAMPLE_RATE = 24_000
    private val RATE_REGEX = Regex("rate=(\\d+)")

    suspend fun generateProcessedWav(
        context: Context,
        text: String,
        category: VoiceCategory,
        humanPersona: HumanVoicePersona,
        pitch: Float,
        speed: Float,
        animalPreset: AnimalSoundPreset,
        phoneCallMode: Boolean,
        isArabic: Boolean,
        aiEngine: IraqiAiEngine
    ): Result<GeneratedAudioOutput> = withContext(Dispatchers.Default) {
        try {
            val cleanText = text.trim()
            val wantAnimalOnly = category == VoiceCategory.ANIMAL &&
                animalPreset != AnimalSoundPreset.NONE &&
                cleanText.isBlank()

            if (cleanText.isBlank() && !wantAnimalOnly) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        if (isArabic) "يرجى إدخال نص أو اختيار صوت حيوان للتوليد."
                        else "Please enter text or choose an animal sound preset."
                    )
                )
            }

            var sampleRate = STANDARD_SAMPLE_RATE
            var baseSamples = ShortArray(0)
            var engineNote: String

            if (cleanText.isNotBlank()) {
                val geminiRes = aiEngine.synthesizeGeminiSpeech(
                    text = cleanText,
                    geminiVoiceName = humanPersona.geminiVoiceName,
                    isArabicHint = isArabic || containsArabicScript(cleanText)
                )

                if (geminiRes.isSuccess) {
                    val (rawBytes, mime) = geminiRes.getOrThrow()
                    val decoded = decodePcmOrWavBytes(rawBytes, mime)
                    sampleRate = decoded.second
                    baseSamples = decoded.first
                    engineNote = if (isArabic) {
                        "تم التوليد عبر Gemini Flash TTS (${humanPersona.labelAr})"
                    } else {
                        "Synthesized via Gemini Flash TTS (${humanPersona.labelEn})"
                    }
                } else {
                    val localTtsRes = synthesizeViaAndroidTts(
                        context = context,
                        text = cleanText,
                        pitch = pitch,
                        speed = speed,
                        preferArabic = isArabic || containsArabicScript(cleanText)
                    )
                    if (localTtsRes.isFailure) {
                        return@withContext Result.failure(
                            localTtsRes.exceptionOrNull()
                                ?: geminiRes.exceptionOrNull()
                                ?: IllegalStateException("TTS synthesis failed")
                        )
                    }
                    val wavBytes = localTtsRes.getOrThrow()
                    val decoded = decodePcmOrWavBytes(wavBytes, "audio/wav")
                    sampleRate = decoded.second
                    baseSamples = decoded.first
                    engineNote = if (isArabic) {
                        "تم التوليد بمحرك الصوت المحلي (Android TTS)"
                    } else {
                        "Synthesized via On-Device TTS"
                    }
                }

                // Apply Pitch & Speed shaping if synthesized at neutral 1.0/1.0 (e.g. Gemini TTS)
                if (engineNote.contains("Gemini") && (kotlin.math.abs(pitch - 1.0f) > 0.03f || kotlin.math.abs(speed - 1.0f) > 0.03f)) {
                    baseSamples = applyPitchAndSpeed(baseSamples, pitch, speed)
                }
            } else {
                engineNote = if (isArabic) "محاكاة مؤثر حيواني بتقنية DSP (ليست تسجيلاً واقعياً)" else "DSP animal-effect simulation (not a realistic recording)"
            }

            // Apply Animal Bio-Acoustic synthesis if chosen (or active in Animal category)
            val effectiveAnimal = when {
                animalPreset != AnimalSoundPreset.NONE -> animalPreset
                category == VoiceCategory.ANIMAL -> AnimalSoundPreset.CAT
                else -> AnimalSoundPreset.NONE
            }
            if (effectiveAnimal != AnimalSoundPreset.NONE) {
                val animalClip = synthesizeAnimalSound(effectiveAnimal, sampleRate)
                baseSamples = if (baseSamples.isEmpty()) {
                    animalClip
                } else {
                    concatWithGap(baseSamples, animalClip, (sampleRate * 0.25f).toInt())
                }
                val animalTag = if (isArabic) effectiveAnimal.labelAr else effectiveAnimal.labelEn
                engineNote = "$engineNote • $animalTag"
            }

            // Apply Authentic Phone Call Bandpass DSP (300Hz - 3400Hz + soft telephonic warmth)
            val applyPhoneFilter = phoneCallMode || category == VoiceCategory.PHONE_CALL
            if (applyPhoneFilter && baseSamples.isNotEmpty()) {
                baseSamples = applyPhoneCallFilter(baseSamples, sampleRate)
                val phoneTag = if (isArabic) "فلتر مكالمة هاتفية 300-3400Hz" else "Phone Call Bandpass 300-3400Hz"
                engineNote = "$engineNote • $phoneTag"
            }

            if (baseSamples.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Generated audio sample buffer was empty"))
            }

            val fileName = "IraqiAI_Audio_${System.currentTimeMillis()}.wav"
            val outFile = File(context.cacheDir, fileName)
            writeWavFile(outFile, baseSamples, sampleRate)
            val durationSec = baseSamples.size.toFloat() / sampleRate.toFloat()

            Result.success(
                GeneratedAudioOutput(
                    wavFile = outFile,
                    fileName = fileName,
                    durationSec = durationSec,
                    engineNote = engineNote
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun containsArabicScript(s: String): Boolean =
        s.any { it in '\u0600'..'\u06FF' }

    private suspend fun synthesizeViaAndroidTts(
        context: Context,
        text: String,
        pitch: Float,
        speed: Float,
        preferArabic: Boolean
    ): Result<ByteArray> = suspendCancellableCoroutine { cont ->
        var tts: TextToSpeech? = null
        val tempFile = File(context.cacheDir, "tts_raw_${System.currentTimeMillis()}.wav")

        val cleanup = {
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
        }
        cont.invokeOnCancellation {
            cleanup()
            tempFile.delete()
        }

        tts = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                cleanup()
                if (cont.isActive) {
                    cont.resume(Result.failure(IllegalStateException("Device TextToSpeech engine unavailable")))
                }
                return@TextToSpeech
            }
            val instance = tts ?: return@TextToSpeech
            val targetLocale = if (preferArabic) Locale("ar", "IQ") else Locale.US
            val res = instance.setLanguage(targetLocale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                instance.setLanguage(if (preferArabic) Locale("ar") else Locale.getDefault())
            }
            instance.setPitch(pitch.coerceIn(0.6f, 1.5f))
            instance.setSpeechRate(speed.coerceIn(0.6f, 1.5f))

            val utteranceId = UUID.randomUUID().toString()
            instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    val bytes = if (tempFile.exists()) tempFile.readBytes() else ByteArray(0)
                    tempFile.delete()
                    cleanup()
                    if (cont.isActive) {
                        if (bytes.size > 44) {
                            cont.resume(Result.success(bytes))
                        } else {
                            cont.resume(Result.failure(IllegalStateException("Local TTS produced empty audio")))
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    tempFile.delete()
                    cleanup()
                    if (cont.isActive) {
                        cont.resume(Result.failure(IllegalStateException("Local TTS synthesis error")))
                    }
                }
            })

            val synthStatus = instance.synthesizeToFile(
                text.take(3500),
                Bundle(),
                tempFile,
                utteranceId
            )
            if (synthStatus != TextToSpeech.SUCCESS) {
                tempFile.delete()
                cleanup()
                if (cont.isActive) {
                    cont.resume(Result.failure(IllegalStateException("TTS synthesizeToFile rejected request")))
                }
            }
        }
    }

    private fun decodePcmOrWavBytes(bytes: ByteArray, mimeType: String): Pair<ShortArray, Int> {
        if (bytes.size >= 44 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()
        ) {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val wavRate = buf.getInt(24).coerceIn(8000, 48000)
            // Find "data" chunk cleanly
            var pos = 12
            var dataOffset = 44
            var dataLen = (bytes.size - 44).coerceAtLeast(0)
            while (pos + 8 <= bytes.size) {
                val id = String(bytes, pos, 4, Charsets.US_ASCII)
                val chunkSize = buf.getInt(pos + 4).coerceAtLeast(0)
                if (id == "data") {
                    dataOffset = pos + 8
                    dataLen = chunkSize.coerceAtMost(bytes.size - dataOffset)
                    break
                }
                pos += 8 + chunkSize + (chunkSize and 1)
            }
            val sampleCount = dataLen / 2
            val samples = ShortArray(sampleCount)
            val dataBuf = ByteBuffer.wrap(bytes, dataOffset, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                samples[i] = dataBuf.short
            }
            return samples to wavRate
        }

        val parsedRate = RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(8000, 48000) ?: STANDARD_SAMPLE_RATE
        val sampleCount = bytes.size / 2
        val samples = ShortArray(sampleCount)
        ByteBuffer.wrap(bytes, 0, sampleCount * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .get(samples)
        return samples to parsedRate
    }

    /**
     * Shapes pitch via resampling and preserves tempo proportionally, or shifts speed cleanly.
     */
    private fun applyPitchAndSpeed(input: ShortArray, pitch: Float, speed: Float): ShortArray {
        if (input.isEmpty()) return input
        // Combine pitch & speed into clean rate-factor for crisp vocal shaping without metallic artifacts
        val factor = (speed * (0.65f + 0.35f * pitch)).coerceIn(0.65f, 1.65f)
        val outLen = (input.size / factor).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * factor
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = srcPos - idx0
            val v = input[idx0] * (1f - frac) + input[idx1] * frac
            out[i] = v.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /**
     * Telephonic Phone-Call Bandpass DSP: 300 Hz HPF -> 3400 Hz LPF -> soft vocal saturation + subtle landline comfort tone.
     */
    private fun applyPhoneCallFilter(input: ShortArray, sampleRate: Int): ShortArray {
        val out = ShortArray(input.size)

        // Simple 2-pole Butterworth high-pass @ 320 Hz
        val hp = BiquadFilter.highPass(sampleRate.toDouble(), 320.0, 0.707)
        // Simple 2-pole Butterworth low-pass @ 3300 Hz
        val lp1 = BiquadFilter.lowPass(sampleRate.toDouble(), 3300.0, 0.707)
        val lp2 = BiquadFilter.lowPass(sampleRate.toDouble(), 3100.0, 0.9)

        for (i in input.indices) {
            val norm = input[i] / 32768.0
            val bp = lp2.process(lp1.process(hp.process(norm)))
            // Soft telephonic compression/warmth + tiny carbon-mic noise floor
            val compressed = tanh(bp * 2.15) * 0.88
            val noise = (((i * 1103515245 + 12345) ushr 16) and 0x7FFF) / 32768.0 - 0.5
            val sampleVal = ((compressed + noise * 0.004) * 32767.0)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sampleVal.toShort()
        }
        return out
    }

    private fun synthesizeAnimalSound(preset: AnimalSoundPreset, sampleRate: Int): ShortArray {
        val durationSec = when (preset) {
            AnimalSoundPreset.NONE -> return ShortArray(0)
            AnimalSoundPreset.CAT -> 1.4
            AnimalSoundPreset.DOG -> 1.6
            AnimalSoundPreset.BIRD -> 1.9
            AnimalSoundPreset.LION -> 2.3
            AnimalSoundPreset.HORSE -> 1.8
        }
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        var phase1 = 0.0
        var phase2 = 0.0
        var phase3 = 0.0

        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val progress = t / durationSec
            val signal = when (preset) {
                AnimalSoundPreset.CAT -> {
                    // Rising-then-falling nasal formant "Meee-owww"
                    val env = sin(PI * progress) * (0.4 + 0.6 * sin(PI * progress.coerceIn(0.0, 1.0)))
                    val f0 = 420.0 + 260.0 * sin(PI * progress) - 140.0 * progress
                    phase1 += 2.0 * PI * f0 / sampleRate
                    phase2 += 2.0 * PI * (f0 * 2.0) / sampleRate
                    phase3 += 2.0 * PI * (f0 * 3.0) / sampleRate
                    env * (0.55 * sin(phase1) + 0.30 * sin(phase2) + 0.15 * sin(phase3))
                }
                AnimalSoundPreset.DOG -> {
                    // Double crisp bark bursts "Woof! Woof!"
                    val bark1 = if (t in 0.05..0.38) exp(-11.0 * (t - 0.05)) * sin(PI * (t - 0.05) / 0.33) else 0.0
                    val bark2 = if (t in 0.62..1.05) exp(-9.5 * (t - 0.62)) * sin(PI * (t - 0.62) / 0.43) else 0.0
                    val env = bark1 + bark2
                    val f0 = 185.0 - 55.0 * ((t % 0.6) / 0.6)
                    val noise = (sin(i * 0.71) + cos(i * 1.37)) * 0.18
                    phase1 += 2.0 * PI * f0 / sampleRate
                    phase2 += 2.0 * PI * (f0 * 2.3) / sampleRate
                    env * (0.65 * tanh(2.2 * sin(phase1)) + 0.25 * sin(phase2) + noise)
                }
                AnimalSoundPreset.BIRD -> {
                    // Melodic FM chirps & trills
                    val chirpCycle = (t * 3.2) % 1.0
                    val env = if (chirpCycle < 0.65) sin(PI * (chirpCycle / 0.65)) else 0.0
                    val freq = 2150.0 + 950.0 * sin(2.0 * PI * chirpCycle * 2.0) + 220.0 * sin(2.0 * PI * t * 28.0)
                    phase1 += 2.0 * PI * freq / sampleRate
                    phase2 += 2.0 * PI * (freq * 1.5) / sampleRate
                    env * (0.78 * sin(phase1) + 0.18 * sin(phase2))
                }
                AnimalSoundPreset.LION -> {
                    // Deep chest roar with sub-harmonic growl modulation
                    val env = sin(PI * progress) * (1.0 - 0.25 * progress)
                    val growlAm = 0.65 + 0.35 * sin(2.0 * PI * 24.0 * t)
                    val f0 = 92.0 - 26.0 * progress
                    val breathNoise = sin(i * 0.413) * cos(i * 0.917) * 0.28
                    phase1 += 2.0 * PI * f0 / sampleRate
                    phase2 += 2.0 * PI * (f0 * 2.0) / sampleRate
                    phase3 += 2.0 * PI * (f0 * 3.0) / sampleRate
                    env * growlAm * (0.55 * tanh(2.5 * sin(phase1)) + 0.25 * sin(phase2) + 0.15 * sin(phase3) + breathNoise)
                }
                AnimalSoundPreset.HORSE -> {
                    // High tremolo whinny descending in pitch
                    val env = sin(PI * progress)
                    val flutter = 0.65 + 0.35 * sin(2.0 * PI * 14.0 * t)
                    val f0 = (780.0 - 380.0 * progress) + 55.0 * sin(2.0 * PI * 14.0 * t)
                    phase1 += 2.0 * PI * f0 / sampleRate
                    phase2 += 2.0 * PI * (f0 * 2.0) / sampleRate
                    env * flutter * (0.60 * sin(phase1) + 0.32 * tanh(1.8 * sin(phase2)))
                }
                AnimalSoundPreset.NONE -> 0.0
            }
            out[i] = (signal * 24_000.0).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun concatWithGap(a: ShortArray, b: ShortArray, gapSamples: Int): ShortArray {
        val result = ShortArray(a.size + gapSamples + b.size)
        System.arraycopy(a, 0, result, 0, a.size)
        System.arraycopy(b, 0, result, a.size + gapSamples, b.size)
        return result
    }

    private fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int) {
        val byteDataLen = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + byteDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(1.toShort()) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // ByteRate = SampleRate * 1 * 2
            putShort(2.toShort()) // BlockAlign
            putShort(16.toShort()) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(byteDataLen)
        }.array()

        val pcmBytes = ByteBuffer.allocate(byteDataLen).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            pcmBytes.putShort(s)
        }

        RandomAccessFile(file, "rw").use { raf ->
            raf.setLength(0)
            raf.write(header)
            raf.write(pcmBytes.array())
        }
    }

    private class BiquadFilter(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        companion object {
            fun lowPass(fs: Double, fc: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * fc / fs
                val alpha = sin(w0) / (2.0 * q)
                val cosW0 = cos(w0)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = ((1.0 - cosW0) / 2.0) / a0,
                    b1 = (1.0 - cosW0) / a0,
                    b2 = ((1.0 - cosW0) / 2.0) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }

            fun highPass(fs: Double, fc: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * fc / fs
                val alpha = sin(w0) / (2.0 * q)
                val cosW0 = cos(w0)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = ((1.0 + cosW0) / 2.0) / a0,
                    b1 = (-(1.0 + cosW0)) / a0,
                    b2 = ((1.0 + cosW0) / 2.0) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }
        }
    }
}
