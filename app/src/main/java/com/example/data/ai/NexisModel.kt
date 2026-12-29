package com.example.data.ai

import com.google.firebase.ai.type.ThinkingLevel

enum class NexisModel(
    val id: String,
    val displayName: String,
    val shortName: String,
    val tagline: String,
    val speedTier: String,
    val thinkingLevel: ThinkingLevel,
    val creditWeight: Int,
    val requiresPlan: Boolean = false,
) {
    FLASH_LITE(
        id = "gemini-4-hydrogen",
        displayName = "MAKI V2",
        shortName = "MAKI V2",
        tagline = "Free for now · Supreme multi-step reasoning built to tackle anything",
        speedTier = "Free · Supreme",
        thinkingLevel = ThinkingLevel.HIGH,
        creditWeight = 3,
        requiresPlan = false,
    ),
    FLASH(
        id = "gemini-3.8-flash",
        displayName = "Zarb Flash",
        shortName = "Flash",
        tagline = "Sharp synthesis · Fast balanced thinking",
        speedTier = "Fast",
        thinkingLevel = ThinkingLevel.MEDIUM,
        creditWeight = 2,
        requiresPlan = false,
    ),
    HYDROGEN(
        id = "gemini-3.5-flash-lite",
        displayName = "Zarb Swift",
        shortName = "Swift",
        tagline = "Faster than ChatGPT · Ultra-fast instant clarity",
        speedTier = "Hyper-Fast",
        thinkingLevel = ThinkingLevel.LOW,
        creditWeight = 1,
        requiresPlan = false,
    );

    fun resolvedDisplayName(hasPlan: Boolean): String = when {
        this == HYDROGEN && hasPlan -> "Zarb Ultra-Swift"
        else -> displayName
    }

    fun resolvedShortName(hasPlan: Boolean): String = when {
        this == HYDROGEN && hasPlan -> "Ultra-Swift"
        else -> shortName
    }

    fun resolvedTagline(hasPlan: Boolean): String = when {
        this == HYDROGEN && hasPlan -> "Hyper-fast streaming unlocked"
        else -> tagline
    }

    companion object {
        fun fromId(id: String): NexisModel =
            entries.firstOrNull { it.id == id } ?: HYDROGEN
    }
}

enum class ResponseStyle(
    val id: String,
    val label: String,
    val description: String,
    val instructionSuffix: String,
) {
    BALANCED(
        id = "balanced",
        label = "Balanced",
        description = "Clear, thoughtful, natural prose",
        instructionSuffix = "Respond clearly with well-structured, natural, warm prose and practical depth.",
    ),
    CONCISE(
        id = "concise",
        label = "Concise",
        description = "Direct answers, zero fluff",
        instructionSuffix = "Be direct and brief. Lead with the answer in short paragraphs or crisp bullets.",
    ),
    CREATIVE(
        id = "creative",
        label = "Creative",
        description = "Expressive, vivid, imaginative",
        instructionSuffix = "Write with vivid elegance, original metaphors, and imaginative clarity.",
    ),
    TECHNICAL(
        id = "technical",
        label = "Technical",
        description = "Precise architecture & clean code",
        instructionSuffix = "Provide rigorous technical precision, clean code blocks when helpful, and explicit trade-offs.",
    );

    companion object {
        fun fromId(id: String): ResponseStyle =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}
