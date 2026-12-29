package com.example.data.ai.maki

import android.graphics.Bitmap
import com.google.firebase.ai.type.ThinkingLevel

/**
 * Modular capability declaration so UI and orchestration never pretend
 * a connected AI provider supports features it does not actually expose.
 */
data class MakiCapabilities(
    val streaming: Boolean,
    val visionImage: Boolean,
    val videoInline: Boolean,
    val audioInline: Boolean,
    val imageGeneration: Boolean,
    val liveWebSearch: Boolean,
)

/**
 * Selectable MAKI V2 engine tiers backed by supported Firebase AI Logic Gemini models.
 * ThinkingLevel values strictly match each model's valid range to prevent HTTP 400 errors.
 */
enum class MakiEngineOption(
    val id: String,
    val displayName: String,
    val shortName: String,
    val tagline: String,
    val thinkingLevel: ThinkingLevel,
    val capabilities: MakiCapabilities,
) {
    MAKI_V2(
        id = "gemini-4-hydrogen",
        displayName = "MAKI V2",
        shortName = "MAKI V2",
        tagline = "Flagship reasoning, coding, multimodal & web research",
        thinkingLevel = ThinkingLevel.LOW,
        capabilities = MakiCapabilities(
            streaming = true,
            visionImage = true,
            videoInline = true,
            audioInline = true,
            imageGeneration = true,
            liveWebSearch = true,
        ),
    ),
    MAKI_FLASH(
        id = "gemini-3.8-flash",
        displayName = "MAKI V2 Flash",
        shortName = "Flash",
        tagline = "Balanced speed for daily chat, search & code",
        thinkingLevel = ThinkingLevel.LOW,
        capabilities = MakiCapabilities(
            streaming = true,
            visionImage = true,
            videoInline = true,
            audioInline = true,
            imageGeneration = true,
            liveWebSearch = true,
        ),
    ),
    MAKI_SWIFT(
        id = "gemini-3.5-flash-lite",
        displayName = "MAKI V2 Swift",
        shortName = "Swift",
        tagline = "Ultra-fast responses for low-latency chat & voice",
        thinkingLevel = ThinkingLevel.MINIMAL,
        capabilities = MakiCapabilities(
            streaming = true,
            visionImage = true,
            videoInline = true,
            audioInline = true,
            imageGeneration = true,
            liveWebSearch = true,
        ),
    );

    companion object {
        fun fromId(id: String): MakiEngineOption =
            entries.firstOrNull { it.id == id } ?: MAKI_V2
    }
}

data class MakiConversationTurn(
    val role: String, // "user" or "model"
    val text: String,
)

data class MakiWebSource(
    val title: String,
    val url: String,
    val snippet: String = "",
)

enum class MakiAttachmentKind(val id: String, val label: String) {
    IMAGE("image", "Image"),
    VIDEO("video", "Video"),
    AUDIO("audio", "Audio"),
}

data class MakiAttachment(
    val uri: String,
    val kind: MakiAttachmentKind,
    val mimeType: String? = null,
    val displayName: String = kind.label,
)

data class MakiResponseResult(
    val text: String,
    val sources: List<MakiWebSource>,
    val usedEngine: MakiEngineOption,
    val usedFallback: Boolean,
    val performedWebSearch: Boolean,
)

data class MakiImageResult(
    val localFileUri: String,
    val prompt: String,
    val modelLabel: String,
)

enum class MakiImageAspect(val id: String, val label: String) {
    SQUARE("1:1", "1:1"),
    LANDSCAPE("16:9", "16:9"),
    PORTRAIT("9:16", "9:16"),
}

/**
 * Provider contract for MAKI V2 so the underlying model backend can be swapped
 * cleanly without rebuilding the Android UI layer.
 */
interface MakiAiProvider {
    val providerName: String

    suspend fun streamResponse(
        engine: MakiEngineOption,
        history: List<MakiConversationTurn>,
        prompt: String,
        attachment: MakiAttachment? = null,
        screenFrame: Bitmap? = null,
        forceWebSearch: Boolean = false,
        isVoiceMode: Boolean = false,
        userDisplayName: String = "",
        userEmail: String = "",
        onPartial: (accumulatedText: String, engineUsed: MakiEngineOption, sources: List<MakiWebSource>) -> Unit,
    ): MakiResponseResult

    suspend fun generateImage(
        prompt: String,
        sourceImageUri: String? = null,
        aspect: MakiImageAspect = MakiImageAspect.SQUARE,
    ): MakiImageResult

    fun formatUserError(error: Exception): String
}
