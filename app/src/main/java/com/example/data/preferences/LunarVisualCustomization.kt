package com.example.data.preferences

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class WinterColorSwatch(
    val label: String,
    val color: Color,
)

val WinterMoonSwatches = listOf(
    WinterColorSwatch("Classic Velvet Red", Color(0xFFC62828)),
    WinterColorSwatch("Evergreen Pine", Color(0xFF15803D)),
    WinterColorSwatch("Glacier Blue", Color(0xFF1D5FD6)),
    WinterColorSwatch("Arctic Cyan", Color(0xFF0284C7)),
    WinterColorSwatch("Royal Plum", Color(0xFF7E22CE)),
    WinterColorSwatch("North Star Gold", Color(0xFFB45309)),
    WinterColorSwatch("Berry Rose", Color(0xFFE11D48)),
    WinterColorSwatch("Midnight Navy", Color(0xFF0F172A)),
)

val WinterTrimSwatches = listOf(
    WinterColorSwatch("Snow White Fur", Color(0xFFF8FAFC)),
    WinterColorSwatch("Warm Cream", Color(0xFFFEF3C7)),
    WinterColorSwatch("Ice Blue Trim", Color(0xFFBAE6FD)),
    WinterColorSwatch("Holly Gold", Color(0xFFF59E0B)),
    WinterColorSwatch("Mint Frost", Color(0xFFA7F3D0)),
    WinterColorSwatch("Rose Frost", Color(0xFFFECDD3)),
    WinterColorSwatch("Silver Tinsel", Color(0xFFCBD5E1)),
    WinterColorSwatch("Charcoal Velvet", Color(0xFF334155)),
)

enum class LunarOrbStyle(
    val id: String,
    val label: String,
    val emoji: String,
    val accentColor: Color,
    val cupColor: Color,
    val subtitle: String,
) {
    SANTA_MOON(
        id = "santa_moon",
        label = "Classic Santa",
        emoji = "🎅",
        accentColor = Color(0xFFC62828),
        cupColor = Color(0xFFF8FAFC),
        subtitle = "Plush velvet Santa hat with fluffy fur trim & pom-pom",
    ),
    CANDY_PEPPERMINT(
        id = "candy_peppermint",
        label = "Candy Striped",
        emoji = "🍬",
        accentColor = Color(0xFFE11D48),
        cupColor = Color(0xFFF8FAFC),
        subtitle = "Diagonal peppermint stripes with glossy winter sheen",
    ),
    HOLLY_PINE(
        id = "holly_pine",
        label = "Elf Bell Hat",
        emoji = "🔔",
        accentColor = Color(0xFF15803D),
        cupColor = Color(0xFFFEF3C7),
        subtitle = "Curly elf cap with scalloped brim & golden jingle bell",
    ),
    GLACIER_ICE(
        id = "glacier_ice",
        label = "Frost Crystal",
        emoji = "❄️",
        accentColor = Color(0xFF0284C7),
        cupColor = Color(0xFFBAE6FD),
        subtitle = "Glacial crystalline hat with snowflake pin & icicle sheen",
    ),
    NORTH_STAR(
        id = "north_star",
        label = "Royal Star",
        emoji = "⭐",
        accentColor = Color(0xFF991B1B),
        cupColor = Color(0xFFF59E0B),
        subtitle = "Velvet crown trimmed with a shining gold star & holly",
    ),
    AURORA_SOLSTICE(
        id = "aurora_solstice",
        label = "Knitted Beanie",
        emoji = "🧶",
        accentColor = Color(0xFF2563EB),
        cupColor = Color(0xFFE2E8F0),
        subtitle = "Cozy ribbed winter beanie with folded cuff & yarn puff",
    );

    companion object {
        fun fromId(id: String?): LunarOrbStyle =
            entries.firstOrNull { it.id == id } ?: SANTA_MOON
    }
}

enum class LunarBackdropTheme(
    val id: String,
    val label: String,
    val emoji: String,
    val previewTop: Color,
    val previewBottom: Color,
) {
    DARK_WHITE_SNOW("dark_white_snow", "Dark White Snow", "❄️", Color(0xFFD8E0EC), Color(0xFFC8D2E1)),
    GLACIER_MIST("glacier_mist", "Glacier Mist", "🧊", Color(0xFFCFE0EE), Color(0xFFBACCE1)),
    HOLLY_ALABASTER("holly_alabaster", "Holly Alabaster", "🎄", Color(0xFFE0DBDE), Color(0xFFCEC7CC)),
    SILVER_MOONBEAM("silver_moonbeam", "Silver Moonbeam", "🌕", Color(0xFFD0D7E3), Color(0xFFBCC5D5)),
    EVERGREEN_FROST("evergreen_frost", "Pine Frost", "🌲", Color(0xFFCFDCD8), Color(0xFFBCCEC8)),
    CANDLELIGHT_SNOW("candlelight_snow", "Warm Candle Snow", "🕯️", Color(0xFFE1DCD3), Color(0xFFD0C9BD));

    companion object {
        fun fromId(id: String?): LunarBackdropTheme =
            entries.firstOrNull { it.id == id } ?: DARK_WHITE_SNOW
    }
}

enum class LunarVfxPreset(
    val id: String,
    val label: String,
    val emoji: String,
) {
    SNOWFALL("snowfall", "Tilt Snowfall", "❄️"),
    ICE_CRYSTALS("ice_crystals", "Ice Crystals", "🧊"),
    HOLLY_SPARKLES("holly_sparkles", "Holly & Pine", "🎄"),
    CANDY_FLAKES("candy_flakes", "Peppermint Flakes", "🍬"),
    MOONLIGHT_DUST("moonlight_dust", "Moonlight Stardust", "✨"),
    MINIMAL("minimal", "Calm Frost (Clean)", "🕊️");

    companion object {
        fun fromId(id: String?): LunarVfxPreset =
            entries.firstOrNull { it.id == id } ?: SNOWFALL
    }
}

enum class LunarVoiceProfile(
    val id: String,
    val label: String,
    val subtitle: String,
    val rate: Float,
    val pitch: Float,
) {
    CLAUDE_WARM("claude_warm", "Warm Fireside", "Calm, poised winter evening cadence", 0.93f, 0.94f),
    BRIGHT_CRISP("bright_crisp", "Crisp Snowfall", "Upbeat, articulate & sparkling clarity", 1.02f, 1.03f),
    DEEP_STEADY("deep_steady", "Deep Midnight", "Grounded, calm & resonant delivery", 0.90f, 0.84f);

    companion object {
        fun fromId(id: String?): LunarVoiceProfile =
            entries.firstOrNull { it.id == id } ?: CLAUDE_WARM
    }
}

@Immutable
data class LunarVisualState(
    val orbStyle: LunarOrbStyle = LunarOrbStyle.SANTA_MOON,
    val backdropTheme: LunarBackdropTheme = LunarBackdropTheme.DARK_WHITE_SNOW,
    val vfxPreset: LunarVfxPreset = LunarVfxPreset.SNOWFALL,
    val customCupColorArgb: Int = 0,
    val customTopColorArgb: Int = 0,
    val desktopWindowMode: Boolean = false,
) {
    val effectiveCupColor: Color
        get() = if (customCupColorArgb != 0) Color(customCupColorArgb) else orbStyle.cupColor

    val effectiveTopColor: Color
        get() = if (customTopColorArgb != 0) Color(customTopColorArgb) else orbStyle.accentColor
}

fun Color.toCustomArgbInt(): Int = toArgb()
