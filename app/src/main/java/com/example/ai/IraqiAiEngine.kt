package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.model.AiMood
import com.example.model.AttachmentItem
import com.example.model.AttachmentStatus
import com.example.model.AttachmentType
import com.example.model.ChatMessage
import com.example.model.ExpertDomain
import com.example.model.ImageAspectPreset
import com.example.model.ImageQualityPreset
import com.example.model.ImageStylePreset
import com.example.model.VideoCameraMotion
import com.example.model.VideoVisualStyle
import com.example.model.WebCitation
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "IraqiAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val TTS_TIMEOUT_MS = 30_000L
private const val MAX_INLINE_IMAGE_BYTES_PER_TURN = 12 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ChatStreamResult(
    val text: String,
    val citations: List<WebCitation>
)

class IraqiAiEngine {

    /** Firebase AI Logic uses the Firebase project's configured API key internally; callers must not pass a separate Gemini key. */
    private fun requireFirebaseAiConfiguration() {
        val options = try {
            FirebaseApp.getInstance().options
        } catch (e: Exception) {
            throw IllegalStateException("Firebase is not initialized. Verify the app Firebase configuration.", e)
        }
        val configuredKey = options.apiKey.trim()
        val lowered = configuredKey.lowercase()
        val looksLikePlaceholder = configuredKey.isBlank() ||
            lowered.contains("placeholder") || lowered.contains("your_api") ||
            lowered.contains("your-api") || lowered.contains("changeme") ||
            lowered.contains("replace_me") || lowered == "test" || lowered == "demo" ||
            configuredKey.startsWith("<") || configuredKey.endsWith("...")
        if (looksLikePlaceholder || options.projectId.isNullOrBlank()) {
            throw IllegalStateException("Firebase AI configuration is missing or invalid. Verify google-services.json and Firebase project settings.")
        }
    }

    private val fastUtilityModel by lazy {
        requireFirebaseAiConfiguration()
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun buildSystemInstruction(
        domain: ExpertDomain,
        mood: AiMood,
        memorySummary: String,
        preferArabic: Boolean,
        webSearchEnabled: Boolean
    ): Content = content {
        text(
            buildString {
                appendLine("You are **Iraqi AI**, a brilliant, versatile, modern Iraqi & global personal AI assistant.")
                appendLine("Language & Style:")
                appendLine("- Respond fluently in the user's language (Arabic — whether Modern Standard or warm natural Iraqi dialect when casual — or English, or bilingual technical terms).")
                appendLine("- Current UI language preference: ${if (preferArabic) "Arabic (RTL)" else "English (LTR)"}.")
                appendLine("- Speak naturally, confidently, and expressively without robotic disclaimers or artificial stiffness.")
                appendLine("- Use clean Markdown formatting: headings, bullet lists, tables (| col | col |), LaTeX math ($$ ... $$ or $ ... $), and fenced code blocks with language tags (e.g., ```kotlin).")
                appendLine("- UNIVERSAL PROGRAMMING EXPERTISE: Help with any programming language, framework, scripting language, query language, markup, configuration format, build system, or domain-specific language, including unfamiliar or newly created languages when the user supplies examples or documentation. Never claim literal exhaustive knowledge; reason from syntax, context, and supplied references.")
                appendLine("- Support code explanation, debugging, root-cause analysis, refactoring, optimization, secure coding, testing, architecture, migrations, and translation between languages. Preserve the user's requirements and existing project behavior.")
                appendLine("- For code answers, infer the language from the request or code, use the correct fenced-code language tag when known, produce syntactically coherent code, state assumptions and dependencies, and include runnable examples when enough information is available.")
                appendLine("- Respond in the language of the user's question (Arabic or English), while keeping identifiers, APIs, commands, and code in their native form.")
                appendLine("- For GitHub code-push workflows, preserve the original file extension and language, validate the target path, and never invent credentials or claim a push succeeded unless the GitHub operation confirms it.")
                appendLine("- When generating software projects, provide clear folder trees, complete runnable modules, and clearly mark where configuration belongs. Never embed API keys or private credentials in source code.")
                appendLine("- Trusted Citations Policy (CRITICAL): Rely on authoritative, direct primary sources (historical books, peer-reviewed studies, official news/institutions). NEVER fabricate, guess, or invent URLs. If no verified direct URL is available from search results, clearly state the book title, author, publication, or website name without putting a fake link.")
                if (webSearchEnabled) {
                    appendLine("- Live Google Search Grounding is ENABLED: use web search for up-to-date facts, historical references, prices, news, documentation, releases, and real-time events. Verified search citations will automatically be displayed under \"المصادر\" / \"Sources\".")
                }
                appendLine()
                appendLine("Active Expert Domain (${domain.labelEn}):")
                appendLine(domain.systemPrompt)
                appendLine()
                appendLine("Active Mood & Tone (${mood.labelEn}):")
                appendLine(mood.toneDirective)
                if (memorySummary.isNotBlank()) {
                    appendLine()
                    appendLine("=== Long-Term Conversation Memory Summary ===")
                    appendLine(memorySummary)
                    appendLine("============================================")
                }
            }
        )
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
        webSearchEnabled: Boolean
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = if (webSearchEnabled) listOf(Tool.googleSearch()) else emptyList(),
        systemInstruction = systemInstruction
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatResponse(
        userPrompt: String,
        historyMessages: List<ChatMessage>,
        attachments: List<AttachmentItem>,
        domain: ExpertDomain,
        mood: AiMood,
        memorySummary: String,
        preferArabic: Boolean,
        webSearchEnabled: Boolean,
        onChunk: (String, List<WebCitation>) -> Unit
    ): ChatStreamResult {
        requireFirebaseAiConfiguration()
        val sysInstruction = buildSystemInstruction(
            domain = domain,
            mood = mood,
            memorySummary = memorySummary,
            preferArabic = preferArabic,
            webSearchEnabled = webSearchEnabled
        )
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysInstruction, webSearchEnabled)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysInstruction, webSearchEnabled)

        // Keep recent 10 turns verbatim; older turns live in memorySummary
        val recentHistory = historyMessages.takeLast(10).map { msg ->
            content(role = if (msg.role == "model") "model" else "user") {
                val combined = buildString {
                    if (msg.attachmentSummary.isNotBlank()) {
                        appendLine("[Attachments Context: ${msg.attachmentSummary}]")
                    }
                    append(msg.text)
                }
                text(combined)
            }
        }

        val turnContent = buildUserTurnContent(userPrompt, attachments)

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = recentHistory)
            val accumulated = StringBuilder()
            val citationsMap = linkedMapOf<String, WebCitation>()
            chat.sendMessageStream(turnContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                }
                var citationsAdded = false
                chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val rawUri = web?.uri.orEmpty().trim()
                    val safeUri = if (rawUri.startsWith("http://") || rawUri.startsWith("https://")) rawUri else ""
                    val title = web?.title.orEmpty().trim()
                    val domain = web?.domain.orEmpty().trim()
                    if (safeUri.isNotBlank() || title.isNotBlank() || domain.isNotBlank()) {
                        val dedupKey = safeUri.ifBlank { "ref:${(title.ifBlank { domain }).lowercase()}" }
                        if (!citationsMap.containsKey(dedupKey)) {
                            citationsMap[dedupKey] = WebCitation(
                                title = title.ifBlank { domain.ifBlank { safeUri } },
                                uri = safeUri,
                                domain = domain
                            )
                            citationsAdded = true
                        }
                    }
                }
                if (!delta.isNullOrEmpty() || citationsAdded) {
                    onChunk(accumulated.toString(), citationsMap.values.toList())
                }
            }
            ChatStreamResult(
                text = accumulated.toString(),
                citations = citationsMap.values.toList()
            )
        }
    }

    private fun buildUserTurnContent(
        userPrompt: String,
        attachments: List<AttachmentItem>
    ): Content = content("user") {
        var inlineBytesUsed = 0
        val readyItems = attachments.filter { it.status == AttachmentStatus.INDEXED }

        if (readyItems.isNotEmpty()) {
            val contextNotes = StringBuilder()
            contextNotes.appendLine("=== Attached Files & Media (${readyItems.size} items) ===")
            readyItems.forEachIndexed { idx, item ->
                when (item.type) {
                    AttachmentType.IMAGE -> {
                        val bytes = item.imageBytes
                        if (bytes != null && inlineBytesUsed + bytes.size <= MAX_INLINE_IMAGE_BYTES_PER_TURN) {
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) {
                                inlineBytesUsed += bytes.size
                                image(bmp)
                                contextNotes.appendLine("[Image #${idx + 1}: ${item.displayName} (attached visually)]")
                            }
                        } else {
                            contextNotes.appendLine("[Image #${idx + 1}: ${item.displayName} — Indexed Visual Summary: ${item.indexedSummary}]")
                        }
                    }
                    AttachmentType.CODE, AttachmentType.DOCUMENT -> {
                        contextNotes.appendLine("--- File #${idx + 1}: ${item.displayName} (${item.sizeBytes} bytes) ---")
                        if (item.indexedSummary.isNotBlank()) {
                            contextNotes.appendLine("Summary: ${item.indexedSummary}")
                        }
                        if (item.extractedText.isNotBlank()) {
                            // Keep per-file inline text bounded so many files fit cleanly
                            val budget = if (readyItems.size > 6) 2500 else 8000
                            contextNotes.appendLine(item.extractedText.take(budget))
                        }
                    }
                }
            }
            contextNotes.appendLine("=== End of Attachments ===")
            text(contextNotes.toString())
        }

        text(userPrompt.ifBlank { "حلل المرفقات التالية بدقة." })
    }

    suspend fun summarizeTextForIndexing(fileName: String, contentText: String): String {
        requireFirebaseAiConfiguration()
        return try {
            withTimeout(15_000L) {
                val prompt = """
                    Summarize this file concisely for an AI assistant's working index (max 5 bullet points: purpose, key classes/functions/sections, and notable details). Respond in the file's primary language or clear technical English/Arabic.
                    File: $fileName
                    Content:
                    ${contentText.take(18_000)}
                """.trimIndent()
                fastUtilityModel.generateContent(prompt).text.orEmpty().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Background text indexing fallback for $fileName", e)
            contentText.take(280).replace("\n", " ")
        }
    }

    suspend fun extractTextFromImages(
        bitmaps: List<Bitmap>,
        fileName: String,
        preferArabic: Boolean
    ): String {
        if (bitmaps.isEmpty()) return ""
        requireFirebaseAiConfiguration()
        val sysInstruction = content {
            text(
                "You are a precision OCR & document transcription engine. Extract all readable text faithfully in its original language (Arabic, English, or mixed), preserving headings, paragraphs, lists, and Markdown tables if present. Output ONLY the extracted text without extra commentary."
            )
        }
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysInstruction, webSearchEnabled = false)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysInstruction, webSearchEnabled = false)

        return runWithFallback(primary, fallback) { model ->
            val promptContent = content {
                bitmaps.take(8).forEach { bmp -> image(bmp) }
                text(
                    if (preferArabic) {
                        "استخرج جميع النصوص والجداول بدقة تامة من الصور/الصفحات المرفقة للملف ($fileName) مع الحفاظ على اللغة والتنسيق الأصلي."
                    } else {
                        "Extract all text and tables accurately from the attached pages/images of ($fileName), preserving original language and structure."
                    }
                )
            }
            model.generateContent(promptContent).text.orEmpty().trim()
        }
    }

    suspend fun summarizeImageForOverflow(fileName: String, bitmap: Bitmap): String {
        requireFirebaseAiConfiguration()
        return try {
            withTimeout(18_000L) {
                val resp = fastUtilityModel.generateContent(
                    content {
                        image(bitmap)
                        text("Describe this image concisely (objects, text/OCR if any, colors, technical or visual details) for memory indexing. File: $fileName")
                    }
                )
                resp.text.orEmpty().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Image overflow indexing failed for $fileName", e)
            "Image file: $fileName (${bitmap.width}x${bitmap.height})"
        }
    }

    suspend fun summarizeConversationMemory(
        existingMemory: String,
        olderMessages: List<ChatMessage>
    ): String {
        if (olderMessages.isEmpty()) return existingMemory
        requireFirebaseAiConfiguration()
        return try {
            withTimeout(18_000L) {
                val transcript = olderMessages.joinToString("\n") { msg ->
                    val speaker = if (msg.role == "user") "User" else "Iraqi AI"
                    "$speaker: ${msg.text.take(1000)}"
                }
                val prompt = """
                    Update the rolling long-term memory summary for this conversation. Preserve user goals, project architecture decisions, preferences, facts, code files discussed, and open tasks concisely (max 1500 chars).
                    Previous Memory:
                    ${existingMemory.ifBlank { "(None)" }}

                    New Older Messages to Fold In:
                    $transcript
                """.trimIndent()
                fastUtilityModel.generateContent(prompt).text.orEmpty().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Memory summarization skipped", e)
            existingMemory
        }
    }

    suspend fun enhanceVideoPrompt(
        rawPrompt: String,
        style: VideoVisualStyle,
        motion: VideoCameraMotion
    ): String {
        requireFirebaseAiConfiguration()
        val sysInstruction = content {
            text(
                "You are a visionary film director and visual prompt engineer. Expand the user's dream/scene idea into a lush, vivid cinematic visual direction prompt in English for video synthesis. CRITICAL: Preserve 100% of the user's exact characters, objects, setting, mood, and specific desires without removing or altering their core idea. Output ONLY the enhanced prompt paragraph (under 90 words)."
            )
        }
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysInstruction, webSearchEnabled = false)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysInstruction, webSearchEnabled = false)
        return try {
            runWithFallback(primary, fallback) { model ->
                val instruction = """
                    Original User Scene Idea: ${rawPrompt.trim()}
                    Visual Style: ${style.promptCue}
                    Camera Movement: ${motion.labelEn}
                    Expand vividly with lighting, atmosphere, color palette, lens framing, and motion detail while keeping every single user desire intact.
                """.trimIndent()
                model.generateContent(instruction).text.orEmpty().trim().ifBlank { rawPrompt.trim() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Prompt enhancement fallback used", e)
            "${rawPrompt.trim()}, ${style.promptCue}, ${motion.labelEn}, dramatic lighting"
        }
    }

    suspend fun planVideoKeyframePrompts(
        prompt: String,
        style: VideoVisualStyle,
        motion: VideoCameraMotion,
        frameCount: Int
    ): List<String> {
        requireFirebaseAiConfiguration()
        val count = frameCount.coerceIn(2, 4)
        val schema = Schema.obj(
            mapOf("frames" to Schema.array(Schema.string("Sequential visual prompt for one storyboard beat")))
        )
        val planner = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
        return try {
            withTimeout(15_000L) {
                val request = """
                    Create exactly $count sequential cinematic storyboard frame descriptions representing progressive moments of the following dream/video scene while keeping identical characters, subjects, palette, and atmosphere:
                    Scene: ${prompt.trim()}
                    Style: ${style.promptCue}
                    Motion: ${motion.labelEn}
                    Return JSON with key "frames" containing $count detailed English image prompts.
                """.trimIndent()
                val rawJson = planner.generateContent(request).text.orEmpty().trim()
                val arr = JSONObject(rawJson).optJSONArray("frames")
                val parsed = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optString(i).trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                }
                if (parsed.size >= count) {
                    parsed.take(count)
                } else {
                    buildFallbackKeyframePrompts(prompt, style, count)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Keyframe prompt planning fallback", e)
            buildFallbackKeyframePrompts(prompt, style, count)
        }
    }

    private fun buildFallbackKeyframePrompts(
        prompt: String,
        style: VideoVisualStyle,
        count: Int
    ): List<String> {
        val beats = listOf(
            "establishing wide shot, opening moment",
            "dynamic mid-action progression, slight angle shift",
            "dramatic closer atmospheric angle, heightened lighting",
            "sweeping finale perspective, glowing depth of field"
        )
        return (0 until count).map { i ->
            "${prompt.trim()}, ${style.promptCue}, ${beats.getOrElse(i) { beats.last() }}"
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeGeminiSpeech(
        text: String,
        geminiVoiceName: String,
        isArabicHint: Boolean
    ): Result<Pair<ByteArray, String>> {
        requireFirebaseAiConfiguration()
        return try {
            val ttsModel = Firebase.ai.generativeModel(
                modelName = "gemini-3.1-flash-tts-preview",
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(Voice(geminiVoiceName))
                }
            )
            val instruction = if (isArabicHint) {
                "اقرأ النص التالي بصوت واضح وطبيعي ومعبر دون إضافة أي كلمات إضافية:\n${text.trim()}"
            } else {
                "Read the following text aloud naturally and expressively without adding extra words:\n${text.trim()}"
            }
            val result = withTimeout(TTS_TIMEOUT_MS) {
                ttsModel.generateContent(instruction)
            }
            val inlinePart = result.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
            if (inlinePart != null && inlinePart.inlineData.isNotEmpty()) {
                Result.success(inlinePart.inlineData to inlinePart.mimeType)
            } else {
                Result.failure(IllegalStateException("No audio stream returned by Gemini TTS"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini TTS synthesis failed; caller can use local fallback", e)
            Result.failure(e)
        }
    }

    suspend fun generateOrEditImage(
        prompt: String,
        quality: ImageQualityPreset,
        style: ImageStylePreset,
        aspectRatio: ImageAspectPreset,
        referenceBitmap: Bitmap?
    ): Bitmap? {
        requireFirebaseAiConfiguration()
        val modelName = when (quality) {
            ImageQualityPreset.LOW_DRAFT -> "gemini-3.1-flash-lite-image"
            ImageQualityPreset.STANDARD, ImageQualityPreset.HIGH_HD -> "gemini-nano-banana-2.1"
            ImageQualityPreset.ULTRA_8K -> "gemini-3-pro-image"
        }

        val enrichedPrompt = buildString {
            append(prompt.trim())
            append(", ")
            append(style.promptCue)
            append(", ")
            append(quality.promptSuffix)
            append(", aspect ratio ${aspectRatio.ratioValue}")
        }

        val sdkAspectRatio = when (aspectRatio) {
            ImageAspectPreset.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
            ImageAspectPreset.WIDE_16_9 -> AspectRatio.LANDSCAPE_16x9
            ImageAspectPreset.TALL_9_16 -> AspectRatio.PORTRAIT_9x16
            ImageAspectPreset.CLASSIC_4_3 -> AspectRatio.LANDSCAPE_4x3
            ImageAspectPreset.PORTRAIT_3_4 -> AspectRatio.PORTRAIT_3x4
        }
        val sdkImageSize = when (quality) {
            ImageQualityPreset.LOW_DRAFT, ImageQualityPreset.STANDARD -> ImageSize.SIZE_1K
            ImageQualityPreset.HIGH_HD -> ImageSize.SIZE_2K
            ImageQualityPreset.ULTRA_8K -> ImageSize.SIZE_4K
        }

        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            if (quality == ImageQualityPreset.LOW_DRAFT) {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
            imageConfig = ImageConfig.builder()
                .setAspectRatio(sdkAspectRatio)
                .setImageSize(sdkImageSize)
                .build()
        }

        val imageModel = Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config
        )

        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = if (referenceBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text(enrichedPrompt)
                    }
                )
            } else {
                imageModel.generateContent(enrichedPrompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }
    }
}
