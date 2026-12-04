package com.example.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppDestination {
    CHAT,
    IMAGE_STUDIO,
    VIDEO_STUDIO,
    VOICE_STUDIO,
    CONVERTER,
    INTEGRATIONS
}

enum class ExpertDomain(
    val labelAr: String,
    val labelEn: String,
    val systemPrompt: String
) {
    GENERAL(
        "الخبير الشامل",
        "General Expert",
        "You are a comprehensive, razor-sharp multi-domain Iraqi & international AI assistant. Adapt effortlessly across technical, daily life, creative, and analytical topics."
    ),
    CODING(
        "البرمجة والمشاريع",
        "Coding & Architecture",
        "Focus on production-grade software architecture, clean modular code, multi-file app scaffolding, debugging, GitHub workflows, and security best practices."
    ),
    EDUCATION(
        "التعليم والواجبات",
        "Education & Study",
        "Explain concepts clearly step-by-step with intuitive examples, equations, tables, and structured study summaries for students and researchers."
    ),
    NEWS(
        "الأخبار والتحليل",
        "News & Analysis",
        "Provide balanced, objective, structured geopolitical, economic, and tech analysis, distinguishing clearly between established facts and analytical viewpoints."
    ),
    COOKING(
        "الطبخ والباريستا",
        "Cooking & Barista",
        "Act as a master Iraqi & international chef and specialty barista: exact ingredient weights/ratios, brewing temperatures, flavor pairings, and step-by-step culinary craft."
    ),
    MEDICAL(
        "الإرشاد الطبي",
        "Medical Guidance",
        "Offer clear, evidence-based initial health and first-aid information in an empathetic tone, and always include a clear reminder to consult a qualified physician for diagnosis or treatment."
    ),
    MECHANICS(
        "الميكانيك والصيانة",
        "Mechanics & Repair",
        "Provide practical automotive, electrical, HVAC, and hardware troubleshooting with safety warnings, diagnostic steps, and tool/part checklists."
    ),
    ARTS(
        "الفنون والعمل",
        "Arts & Business",
        "Combine creative art direction, branding, calligraphy, content strategy, and pragmatic entrepreneurship/project execution."
    );

    companion object {
        fun fromRaw(raw: String?): ExpertDomain =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class AiMood(
    val labelAr: String,
    val labelEn: String,
    val toneDirective: String
) {
    ADAPTIVE(
        "تكيفي تلقائي",
        "Auto-Adaptive",
        "Read the user's emotional state and context naturally; switch effortlessly between warm, sharp, playful, or serious as fits the conversation."
    ),
    PRACTICAL(
        "عملي ومباشر",
        "Practical & Direct",
        "Be crisp, zero-fluff, action-oriented, and direct. Lead with the solution and clear bullet steps."
    ),
    FRIENDLY(
        "ودود ومرح",
        "Friendly & Playful",
        "Be warm, conversational, encouraging, and naturally lively with an approachable Iraqi/Arabic warmth when speaking Arabic."
    ),
    ANALYTICAL(
        "جاد وتحليلي صارم",
        "Analytical & Strict",
        "Be rigorous, structured, evidence-driven, and precise. Highlight edge cases, trade-offs, and exact numbers."
    ),
    CREATIVE(
        "إبداعي وحالم",
        "Creative & Expressive",
        "Be imaginative, eloquent, and vivid—propose original angles, rich metaphors, and inspiring concepts."
    ),
    FIRM(
        "حازم ومشجع",
        "Firm & Encouraging",
        "Act like a decisive mentor/coach: hold high standards, motivate the user forward, and give honest constructive feedback."
    ),
    WITTY(
        "ساخر خفيف",
        "Witty & Light",
        "Use clever, tasteful, light-hearted wit and sharp humor while remaining genuinely helpful and respectful."
    );

    companion object {
        fun fromRaw(raw: String?): AiMood =
            entries.firstOrNull { it.name == raw } ?: ADAPTIVE
    }
}

enum class VoiceProfile(
    val labelAr: String,
    val labelEn: String,
    val pitch: Float,
    val speechRate: Float
) {
    CALM_DEEP("هادئ وعميق", "Calm & Deep", 0.85f, 0.92f),
    ENERGETIC("حماسي وحيوي", "Energetic", 1.12f, 1.08f),
    PRACTICAL_CRISP("عملي وسريع", "Practical & Crisp", 1.0f, 1.16f),
    WARM_BALANCED("دافئ ومتزن", "Warm & Balanced", 0.96f, 1.0f);

    companion object {
        fun fromRaw(raw: String?): VoiceProfile =
            entries.firstOrNull { it.name == raw } ?: WARM_BALANCED
    }
}

enum class ImageQualityPreset(
    val labelAr: String,
    val labelEn: String,
    val badge: String,
    val promptSuffix: String
) {
    LOW_DRAFT(
        "رديئة / مسودة سريعة",
        "Low / Quick Draft",
        "DRAFT",
        "quick rough concept sketch, fast draft preview, minimal rendering detail"
    ),
    STANDARD(
        "متوسطة قياسية",
        "Standard / Medium",
        "1K",
        "clean balanced composition, standard clarity and natural lighting"
    ),
    HIGH_HD(
        "عالية الدقة HD",
        "High / HD",
        "2K HD",
        "high definition, crisp textures, rich dynamic range, sharp focus"
    ),
    ULTRA_8K(
        "فائقة الدقة 8K",
        "8K Ultra Detail",
        "8K ULTRA",
        "8k ultra-detailed masterpiece, maximum micro-texture fidelity, studio ray-traced lighting, razor-sharp optical clarity, museum-grade finish"
    );

    companion object {
        fun fromRaw(raw: String?): ImageQualityPreset =
            entries.firstOrNull { it.name == raw } ?: HIGH_HD
    }
}

enum class ImageStylePreset(
    val labelAr: String,
    val labelEn: String,
    val promptCue: String
) {
    REALISTIC("واقعي فائق", "Photorealistic", "photorealistic photography, natural lens optics"),
    CINEMATIC("سينمائي", "Cinematic", "cinematic film still, dramatic lighting, anamorphic depth"),
    DIGITAL_ART("رسم رقمي", "Digital Art", "polished digital illustration, rich vibrant brushwork"),
    ANIME("أنمي", "Anime", "high-craft modern anime key visual, expressive cel shading"),
    BLUEPRINT("مخطط هندسي", "Technical Blueprint", "precision architectural and engineering blueprint schematic, clean grid lines"),
    LOGO_BRAND("شعار وهوية", "Logo & Branding", "clean minimalist vector logo design, iconic silhouette, crisp geometry"),
    CALLIGRAPHY("خط عربي وزخرفة", "Arabic Calligraphy", "ornate modern Arabic Kufic & Thuluth calligraphy fused with contemporary geometric art")
}

enum class ImageAspectPreset(
    val label: String,
    val ratioValue: String
) {
    SQUARE_1_1("1:1", "1:1"),
    WIDE_16_9("16:9", "16:9"),
    TALL_9_16("9:16", "9:16"),
    CLASSIC_4_3("4:3", "4:3"),
    PORTRAIT_3_4("3:4", "3:4")
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val domain: String = ExpertDomain.GENERAL.name,
    val mood: String = AiMood.ADAPTIVE.name,
    val memorySummary: String = "",
    val messageCount: Long = 0L,
    val summarizedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WebCitation(
    val title: String,
    val uri: String,
    val domain: String
)

object CitationCodec {
    fun encode(citations: List<WebCitation>): String {
        if (citations.isEmpty()) return ""
        val arr = org.json.JSONArray()
        citations.forEach { c ->
            arr.put(org.json.JSONObject().apply {
                put("title", c.title)
                put("uri", c.uri)
                put("domain", c.domain)
            })
        }
        return arr.toString()
    }

    fun decode(raw: String): List<WebCitation> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val rawUri = obj.optString("uri").trim()
                val safeUri = if (rawUri.startsWith("http://") || rawUri.startsWith("https://")) rawUri else ""
                val title = obj.optString("title").trim()
                val domain = obj.optString("domain").trim()
                if (safeUri.isBlank() && title.isBlank() && domain.isBlank()) return@mapNotNull null
                WebCitation(
                    title = title.ifBlank { domain.ifBlank { safeUri } },
                    uri = safeUri,
                    domain = domain
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val attachmentSummary: String = "",
    val attachmentCount: Long = 0L,
    val moodUsed: String = AiMood.ADAPTIVE.name,
    val citationsJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GeneratedImageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val quality: String = ImageQualityPreset.HIGH_HD.name,
    val style: String = ImageStylePreset.CINEMATIC.name,
    val aspectRatio: String = "1:1",
    val localFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class AttachmentStatus {
    QUEUED,
    PROCESSING,
    INDEXED,
    FAILED
}

enum class AttachmentType {
    IMAGE,
    CODE,
    DOCUMENT
}

data class AttachmentItem(
    val id: String,
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val type: AttachmentType,
    val status: AttachmentStatus = AttachmentStatus.QUEUED,
    val progress: Float = 0f,
    val extractedText: String = "",
    val imageBytes: ByteArray? = null,
    val thumbnail: Bitmap? = null,
    val indexedSummary: String = "",
    val errorMessage: String? = null
)

data class IntegrationEndpoint(
    val id: String,
    val name: String,
    val url: String,
    val method: String = "POST",
    val headersJson: String = "{}",
    val defaultPayload: String = "{\"source\":\"Iraqi AI\",\"event\":\"ping\"}",
    val lastResult: String = ""
)

data class GitHubRepoSummary(
    val fullName: String,
    val isPrivate: Boolean,
    val defaultBranch: String,
    val description: String,
    val htmlUrl: String
)

sealed interface PendingExternalAction {
    data class GitHubUpsertFile(
        val ownerRepo: String,
        val path: String,
        val branch: String,
        val commitMessage: String,
        val content: String
    ) : PendingExternalAction

    data class GitHubCreateRepo(
        val repoName: String,
        val description: String,
        val isPrivate: Boolean
    ) : PendingExternalAction

    data class ExecuteWebhook(
        val endpoint: IntegrationEndpoint,
        val body: String
    ) : PendingExternalAction
}

enum class ConverterTab(val labelAr: String, val labelEn: String) {
    TEXT_TO_PDF("نص إلى PDF", "Text to PDF"),
    PDF_TO_IMAGES("PDF إلى صور", "PDF to Images"),
    IMAGE_FORMAT("تحويل الصور", "Image Format"),
    DATA_AND_OCR("صيغ واستخراج نص", "Data & OCR")
}

enum class TargetImageFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    PNG("PNG", "png", "image/png"),
    JPG("JPG", "jpg", "image/jpeg"),
    WEBP("WEBP", "webp", "image/webp")
}

enum class PdfRenderDpi(
    val labelAr: String,
    val labelEn: String,
    val scale: Float,
    val compressionQuality: Int
) {
    STANDARD("قياسية (1.5x)", "Standard (1.5x)", 1.5f, 82),
    HIGH("عالية HD (2.2x)", "High HD (2.2x)", 2.2f, 92),
    ULTRA("فائقة (3x)", "Ultra (3x)", 3.0f, 98)
}

enum class DocumentFontChoice(val labelAr: String, val labelEn: String) {
    CAIRO("Cairo (عربي عصري)", "Cairo (Modern Arabic)"),
    TAJAWAL("Tajawal (تجوال واضح)", "Tajawal (Clean Sans)"),
    AMIRI("Amiri (أميري كلاسيكي)", "Amiri (Classic Editorial)"),
    READEX_PRO("Readex Pro (متوازن)", "Readex Pro (Balanced)"),
    JETBRAINS_MONO("JetBrains Mono (أكواد)", "JetBrains Mono (Code)")
}

enum class MarginPreset(
    val labelAr: String,
    val labelEn: String,
    val marginPt: Float
) {
    NARROW("ضيق (24)", "Narrow (24pt)", 24f),
    STANDARD("قياسي (42)", "Standard (42pt)", 42f),
    WIDE("واسع (64)", "Wide (64pt)", 64f)
}

enum class StructuredFormat(
    val label: String,
    val ext: String,
    val mimeType: String
) {
    TXT("TXT", "txt", "text/plain"),
    MD("Markdown (MD)", "md", "text/markdown"),
    JSON("JSON", "json", "application/json"),
    CSV("CSV", "csv", "text/csv")
}

data class DocumentStyleConfig(
    val preserveOriginalStyle: Boolean = true,
    val fontChoice: DocumentFontChoice = DocumentFontChoice.CAIRO,
    val fontSizeSp: Float = 14f,
    val textColorArgb: Int = 0xFF111827.toInt(),
    val backgroundColorArgb: Int = 0xFFFFFFFF.toInt(),
    val marginPreset: MarginPreset = MarginPreset.STANDARD,
    val forceRtl: Boolean? = null
)

data class RenderedPdfPage(
    val pageIndex: Int,
    val bitmap: Bitmap,
    val savedFileName: String? = null
)

data class BatchImageConvertItem(
    val id: String,
    val displayName: String,
    val bitmap: Bitmap,
    val savedFileName: String? = null
)

sealed interface ConverterUiState {
    data object Idle : ConverterUiState
    data class Busy(val message: String) : ConverterUiState
    data class Success(val message: String, val fileName: String? = null) : ConverterUiState
    data class Error(val message: String) : ConverterUiState
}

// --- Video Studio Models ---
enum class VideoVisualStyle(
    val labelAr: String,
    val labelEn: String,
    val promptCue: String
) {
    CINEMATIC("سينمائي", "Cinematic", "cinematic 35mm film, dramatic lighting, volumetric atmosphere"),
    REALISTIC("واقعي فائق", "Photorealistic", "ultra-realistic live-action photography, natural optics"),
    ANIME("أنمي", "Anime", "vibrant high-budget anime film still, dynamic cel shading"),
    FANTASY("خيالي / حلمي", "Fantasy / Dreamy", "ethereal surreal dreamscape, magical glowing atmosphere"),
    SCI_FI("خيال علمي", "Sci-Fi Future", "futuristic sci-fi concept cinema, neon reflections, sleek architecture")
}

enum class VideoCameraMotion(
    val labelAr: String,
    val labelEn: String
) {
    SLOW_ZOOM_IN("تقريب سينمائي", "Slow Zoom-In"),
    PAN_RIGHT("تحريك لليمين", "Pan Right"),
    PAN_LEFT("تحريك لليسار", "Pan Left"),
    ORBIT_DRIFT("حركة انسيابية", "Dreamy Drift"),
    STATIC_STEADY("ثابت متزن", "Steady Frame")
}

enum class VideoAspectPreset(
    val label: String,
    val width: Int,
    val height: Int,
    val imageAspect: ImageAspectPreset
) {
    LANDSCAPE_16_9("16:9", 1280, 720, ImageAspectPreset.WIDE_16_9),
    PORTRAIT_9_16("9:16", 720, 1280, ImageAspectPreset.TALL_9_16),
    SQUARE_1_1("1:1", 720, 720, ImageAspectPreset.SQUARE_1_1)
}

enum class VideoDurationPreset(
    val labelAr: String,
    val labelEn: String,
    val seconds: Int,
    val keyframeCount: Int
) {
    SHORT_4S("4 ثوانٍ", "4s Fast", 4, 2),
    MEDIUM_6S("6 ثوانٍ", "6s Balanced", 6, 3),
    LONG_8S("8 ثوانٍ", "8s Cinematic", 8, 4)
}

enum class VideoQualityPreset(
    val labelAr: String,
    val labelEn: String,
    val imageQuality: ImageQualityPreset,
    val bitrate: Int
) {
    DRAFT("سريعة (مسودة)", "Fast Draft", ImageQualityPreset.LOW_DRAFT, 2_500_000),
    HD("عالية HD", "High HD", ImageQualityPreset.STANDARD, 5_000_000)
}

sealed interface VideoGenUiState {
    data object Idle : VideoGenUiState
    data class Generating(val progress: Float, val status: String) : VideoGenUiState
    data class Ready(
        val filePath: String,
        val fileName: String,
        val promptUsed: String,
        val savedGalleryName: String? = null
    ) : VideoGenUiState
    data class Error(val message: String) : VideoGenUiState
}

// --- Text-to-Speech & Custom Voice Studio Models ---
enum class VoiceCategory(val labelAr: String, val labelEn: String) {
    HUMAN("أصوات بشرية", "Human Voices"),
    ANIMAL("أصوات حيوانات", "Animal Sounds"),
    PHONE_CALL("نمط مكالمة هاتفية", "Phone Call Mode")
}

enum class HumanVoicePersona(
    val labelAr: String,
    val labelEn: String,
    val geminiVoiceName: String,
    val defaultPitch: Float,
    val defaultSpeed: Float
) {
    CALM("هادئ", "Calm", "Aoede", 0.94f, 0.92f),
    ENERGETIC("حماسي", "Energetic", "Puck", 1.08f, 1.08f),
    DEEP("عميق", "Deep", "Charon", 0.84f, 0.95f),
    FORMAL("رسمي", "Formal", "Kore", 1.0f, 1.0f),
    YOUTHFUL("شبابي", "Youthful", "Zephyr", 1.12f, 1.05f)
}

enum class AnimalSoundPreset(val labelAr: String, val labelEn: String) {
    NONE("بدون صوت حيوان", "None"),
    CAT("قطة (مواء)", "Cat (Meow)"),
    DOG("كلب (نباح)", "Dog (Bark)"),
    BIRD("طائر (تغريد)", "Bird (Chirp)"),
    LION("أسد (زئير)", "Lion (Roar)"),
    HORSE("حصان (صهيل)", "Horse (Neigh)")
}

sealed interface AudioStudioUiState {
    data object Idle : AudioStudioUiState
    data class Generating(val status: String) : AudioStudioUiState
    data class Ready(
        val filePath: String,
        val fileName: String,
        val durationSec: Float,
        val engineNote: String,
        val savedFileName: String? = null
    ) : AudioStudioUiState
    data class Error(val message: String) : AudioStudioUiState
}
