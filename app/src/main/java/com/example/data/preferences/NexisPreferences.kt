package com.example.data.preferences

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.ai.NexisModel
import com.example.data.ai.ResponseStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.nexisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexis_preferences"
)

const val FREE_DAILY_SENTENCE_LIMIT = 1000
const val PLAN_TRIAL_DAYS = 7L
const val GUEST_SIGN_IN_PROMPT_THRESHOLD = 20

data class NexisUserSettings(
    // Profile
    val displayName: String = "Zarb-AI Guest",
    val accountHandle: String = "@zarb.guest",
    val accountEmail: String = "guest@zarb-ai.local",
    val bio: String = "Exploring ideas with Zarb-AI — The Better Version Of Lunar",
    // AI settings
    val selectedModelId: String = NexisModel.HYDROGEN.id,
    val responseStyleId: String = ResponseStyle.BALANCED.id,
    val streamingEnabled: Boolean = true,
    // Voice settings
    val autoSpeakVoiceReplies: Boolean = true,
    val speechRate: Float = 0.93f,
    val speechPitch: Float = 0.94f,
    val liveVoiceTranscript: Boolean = true,
    val voiceProfileId: String = LunarVoiceProfile.CLAUDE_WARM.id,
    // Appearance & Accessibility
    val fontScale: Float = 1.0f,
    val highContrastBorders: Boolean = false,
    val glowIntensity: Float = 1.25f,
    val reducedMotion: Boolean = false,
    val autoOptimizeLowEnd: Boolean = true,
    val orbStyleId: String = LunarOrbStyle.SANTA_MOON.id,
    val backdropThemeId: String = LunarBackdropTheme.DARK_WHITE_SNOW.id,
    val vfxPresetId: String = LunarVfxPreset.SNOWFALL.id,
    val customCupColorArgb: Int = 0,
    val customTopColorArgb: Int = 0,
    val desktopWindowMode: Boolean = false,
    // Safety & Privacy (default false = No-Filter Mode)
    val safeContentGuardrails: Boolean = false,
    val saveChatHistory: Boolean = true,
    val onDeviceVoicePrivacy: Boolean = false,
    // Usage, Subscription, Guest Prompt & Daily 12 AM Local Reset
    val planStatus: String = "free",
    val trialStartedAtMs: Long = 0L,
    val planCancelled: Boolean = false,
    val sentencesUsedToday: Int = 0,
    val voiceSessionsCount: Int = 0,
    val creditsUsedToday: Int = 0,
    val hydrogenMessages: Int = 0,
    val flashLiteMessages: Int = 0,
    val flashMessages: Int = 0,
    val lastUsageDayEpoch: Int = 0,
    val dailyCreditAllowance: Int = FREE_DAILY_SENTENCE_LIMIT,
    val guestMessagesSent: Int = 0,
    val hasCompletedTutorial: Boolean = false,
) {
    val selectedModel: NexisModel get() = NexisModel.fromId(selectedModelId)
    val responseStyle: ResponseStyle get() = ResponseStyle.fromId(responseStyleId)
    val orbStyle: LunarOrbStyle get() = LunarOrbStyle.fromId(orbStyleId)
    val backdropTheme: LunarBackdropTheme get() = LunarBackdropTheme.fromId(backdropThemeId)
    val vfxPreset: LunarVfxPreset get() = LunarVfxPreset.fromId(vfxPresetId)
    val voiceProfile: LunarVoiceProfile get() = LunarVoiceProfile.fromId(voiceProfileId)

    val effectiveCupColor: Color
        get() = if (customCupColorArgb != 0) Color(customCupColorArgb) else orbStyle.cupColor

    val effectiveTopColor: Color
        get() = if (customTopColorArgb != 0) Color(customTopColorArgb) else orbStyle.accentColor

    val trialDaysRemaining: Int
        get() {
            if (planStatus != "trial" || trialStartedAtMs <= 0L) return 0
            val elapsedDays = ((System.currentTimeMillis() - trialStartedAtMs) / 86_400_000L).toInt().coerceAtLeast(0)
            return (PLAN_TRIAL_DAYS.toInt() - elapsedDays).coerceAtLeast(0)
        }

    val isTrialActive: Boolean
        get() = planStatus == "trial" && !planCancelled && trialDaysRemaining > 0

    val hasActivePlan: Boolean
        get() = planStatus == "pro" || isTrialActive
}

class NexisPreferences(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val ACCOUNT_HANDLE = stringPreferencesKey("account_handle")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val BIO = stringPreferencesKey("bio")
        val SELECTED_MODEL = stringPreferencesKey("selected_model_id_v3")
        val RESPONSE_STYLE = stringPreferencesKey("response_style_id")
        val STREAMING_ENABLED = booleanPreferencesKey("streaming_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_voice_replies")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val LIVE_TRANSCRIPT = booleanPreferencesKey("live_voice_transcript")
        val VOICE_PROFILE = stringPreferencesKey("voice_profile_id")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast_borders")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val AUTO_OPTIMIZE_LOW_END = booleanPreferencesKey("auto_optimize_low_end")
        val ORB_STYLE = stringPreferencesKey("orb_style_id_v5_xmas")
        val BACKDROP_THEME = stringPreferencesKey("backdrop_theme_id_v5_xmas")
        val VFX_PRESET = stringPreferencesKey("vfx_preset_id_v5_xmas")
        val CUSTOM_CUP_COLOR_ARGB = intPreferencesKey("custom_cup_color_argb_xmas")
        val CUSTOM_TOP_COLOR_ARGB = intPreferencesKey("custom_top_color_argb_xmas")
        val DESKTOP_WINDOW_MODE = booleanPreferencesKey("desktop_window_mode")
        val SAFE_GUARDRAILS = booleanPreferencesKey("safe_content_guardrails_v2")
        val SAVE_HISTORY = booleanPreferencesKey("save_chat_history")
        val VOICE_PRIVACY = booleanPreferencesKey("on_device_voice_privacy_v2")
        val PLAN_STATUS = stringPreferencesKey("muffin_plan_status")
        val TRIAL_START_MS = longPreferencesKey("muffin_trial_start_ms")
        val PLAN_CANCELLED = booleanPreferencesKey("muffin_plan_cancelled")
        val SENTENCES_USED_TODAY = intPreferencesKey("sentences_used_today")
        val VOICE_SESSIONS = intPreferencesKey("voice_sessions_count")
        val CREDITS_USED_TODAY = intPreferencesKey("credits_used_today")
        val HYDROGEN_MSGS = intPreferencesKey("hydrogen_messages")
        val FLASH_LITE_MSGS = intPreferencesKey("flash_lite_messages")
        val FLASH_MSGS = intPreferencesKey("flash_messages")
        val LAST_USAGE_LOCAL_DAY = intPreferencesKey("last_usage_local_day_v2")
        val GUEST_MESSAGES_SENT = intPreferencesKey("guest_messages_sent_v1")
        val HAS_COMPLETED_TUTORIAL = booleanPreferencesKey("has_completed_tutorial_v1")
    }

    /**
     * Local calendar day integer in the device's active timezone (`YYYYDDD`),
     * so daily counters reset cleanly at 12:00 AM local time everywhere in the world.
     */
    private fun currentLocalDayKey(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    val settingsFlow: Flow<NexisUserSettings> = context.nexisDataStore.data.map { prefs ->
        val today = currentLocalDayKey()
        val storedDay = prefs[Keys.LAST_USAGE_LOCAL_DAY] ?: today
        val creditsToday = if (storedDay == today) prefs[Keys.CREDITS_USED_TODAY] ?: 0 else 0
        val sentencesToday = if (storedDay == today) prefs[Keys.SENTENCES_USED_TODAY] ?: 0 else 0
        NexisUserSettings(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Zarb-AI Guest",
            accountHandle = prefs[Keys.ACCOUNT_HANDLE] ?: "@zarb.guest",
            accountEmail = prefs[Keys.ACCOUNT_EMAIL] ?: "guest@zarb-ai.local",
            bio = prefs[Keys.BIO] ?: "Exploring ideas with Zarb-AI — The Better Version Of Lunar",
            selectedModelId = prefs[Keys.SELECTED_MODEL] ?: NexisModel.HYDROGEN.id,
            responseStyleId = prefs[Keys.RESPONSE_STYLE] ?: ResponseStyle.BALANCED.id,
            streamingEnabled = prefs[Keys.STREAMING_ENABLED] ?: true,
            autoSpeakVoiceReplies = prefs[Keys.AUTO_SPEAK] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 0.93f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 0.94f,
            liveVoiceTranscript = prefs[Keys.LIVE_TRANSCRIPT] ?: true,
            voiceProfileId = prefs[Keys.VOICE_PROFILE] ?: LunarVoiceProfile.CLAUDE_WARM.id,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            highContrastBorders = prefs[Keys.HIGH_CONTRAST] ?: false,
            glowIntensity = prefs[Keys.GLOW_INTENSITY] ?: 1.25f,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            autoOptimizeLowEnd = prefs[Keys.AUTO_OPTIMIZE_LOW_END] ?: true,
            orbStyleId = prefs[Keys.ORB_STYLE] ?: LunarOrbStyle.SANTA_MOON.id,
            backdropThemeId = prefs[Keys.BACKDROP_THEME] ?: LunarBackdropTheme.DARK_WHITE_SNOW.id,
            vfxPresetId = prefs[Keys.VFX_PRESET] ?: LunarVfxPreset.SNOWFALL.id,
            customCupColorArgb = prefs[Keys.CUSTOM_CUP_COLOR_ARGB] ?: 0,
            customTopColorArgb = prefs[Keys.CUSTOM_TOP_COLOR_ARGB] ?: 0,
            desktopWindowMode = prefs[Keys.DESKTOP_WINDOW_MODE] ?: false,
            safeContentGuardrails = prefs[Keys.SAFE_GUARDRAILS] ?: false,
            saveChatHistory = prefs[Keys.SAVE_HISTORY] ?: true,
            onDeviceVoicePrivacy = prefs[Keys.VOICE_PRIVACY] ?: false,
            planStatus = prefs[Keys.PLAN_STATUS] ?: "free",
            trialStartedAtMs = prefs[Keys.TRIAL_START_MS] ?: 0L,
            planCancelled = prefs[Keys.PLAN_CANCELLED] ?: false,
            sentencesUsedToday = sentencesToday,
            voiceSessionsCount = prefs[Keys.VOICE_SESSIONS] ?: 0,
            creditsUsedToday = creditsToday,
            hydrogenMessages = prefs[Keys.HYDROGEN_MSGS] ?: 0,
            flashLiteMessages = prefs[Keys.FLASH_LITE_MSGS] ?: 0,
            flashMessages = prefs[Keys.FLASH_MSGS] ?: 0,
            lastUsageDayEpoch = storedDay,
            guestMessagesSent = prefs[Keys.GUEST_MESSAGES_SENT] ?: 0,
            hasCompletedTutorial = prefs[Keys.HAS_COMPLETED_TUTORIAL] ?: false,
        )
    }

    suspend fun updateProfile(name: String, handle: String, email: String, bio: String) {
        context.nexisDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = name.trim().ifEmpty { "Zarb-AI Guest" }
            prefs[Keys.ACCOUNT_HANDLE] = handle.trim().ifEmpty { "@zarb.guest" }
            prefs[Keys.ACCOUNT_EMAIL] = email.trim().ifEmpty { "guest@zarb-ai.local" }
            prefs[Keys.BIO] = bio.trim()
        }
    }

    suspend fun setSelectedModel(model: NexisModel) {
        context.nexisDataStore.edit { it[Keys.SELECTED_MODEL] = model.id }
    }

    suspend fun setResponseStyle(style: ResponseStyle) {
        context.nexisDataStore.edit { it[Keys.RESPONSE_STYLE] = style.id }
    }

    suspend fun setStreamingEnabled(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.STREAMING_ENABLED] = enabled }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.nexisDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.nexisDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.4f) }
    }

    suspend fun setLiveVoiceTranscript(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.LIVE_TRANSCRIPT] = enabled }
    }

    suspend fun setFontScale(scale: Float) {
        context.nexisDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.9f, 1.25f) }
    }

    suspend fun setHighContrastBorders(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
    }

    suspend fun setGlowIntensity(intensity: Float) {
        context.nexisDataStore.edit { it[Keys.GLOW_INTENSITY] = intensity.coerceIn(0.4f, 1.65f) }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setAutoOptimizeLowEnd(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.AUTO_OPTIMIZE_LOW_END] = enabled }
    }

    suspend fun setOrbStyle(style: LunarOrbStyle) {
        context.nexisDataStore.edit { it[Keys.ORB_STYLE] = style.id }
    }

    suspend fun setBackdropTheme(theme: LunarBackdropTheme) {
        context.nexisDataStore.edit { it[Keys.BACKDROP_THEME] = theme.id }
    }

    suspend fun setVfxPreset(preset: LunarVfxPreset) {
        context.nexisDataStore.edit { it[Keys.VFX_PRESET] = preset.id }
    }

    suspend fun setCustomCupColor(argb: Int) {
        context.nexisDataStore.edit { it[Keys.CUSTOM_CUP_COLOR_ARGB] = argb }
    }

    suspend fun setCustomTopColor(argb: Int) {
        context.nexisDataStore.edit { it[Keys.CUSTOM_TOP_COLOR_ARGB] = argb }
    }

    suspend fun setVoiceProfile(profile: LunarVoiceProfile) {
        context.nexisDataStore.edit {
            it[Keys.VOICE_PROFILE] = profile.id
            it[Keys.SPEECH_RATE] = profile.rate
            it[Keys.SPEECH_PITCH] = profile.pitch
        }
    }

    suspend fun setDesktopWindowMode(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.DESKTOP_WINDOW_MODE] = enabled }
    }

    suspend fun setSafeGuardrails(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.SAFE_GUARDRAILS] = enabled }
    }

    suspend fun setSaveChatHistory(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun setOnDeviceVoicePrivacy(enabled: Boolean) {
        context.nexisDataStore.edit { it[Keys.VOICE_PRIVACY] = enabled }
    }

    suspend fun setTutorialCompleted(completed: Boolean) {
        context.nexisDataStore.edit { it[Keys.HAS_COMPLETED_TUTORIAL] = completed }
    }

    suspend fun incrementGuestMessagesSent(): Int {
        var next = 0
        context.nexisDataStore.edit { prefs ->
            next = (prefs[Keys.GUEST_MESSAGES_SENT] ?: 0) + 1
            prefs[Keys.GUEST_MESSAGES_SENT] = next
        }
        return next
    }

    suspend fun resetGuestMessagesSent() {
        context.nexisDataStore.edit { prefs ->
            prefs[Keys.GUEST_MESSAGES_SENT] = 0
        }
    }

    suspend fun startFreeTrial() {
        context.nexisDataStore.edit { prefs ->
            prefs[Keys.PLAN_STATUS] = "trial"
            prefs[Keys.TRIAL_START_MS] = System.currentTimeMillis()
            prefs[Keys.PLAN_CANCELLED] = false
        }
    }

    suspend fun subscribeProPlan() {
        context.nexisDataStore.edit { prefs ->
            prefs[Keys.PLAN_STATUS] = "pro"
            prefs[Keys.PLAN_CANCELLED] = false
        }
    }

    suspend fun cancelPlanOrTrial() {
        context.nexisDataStore.edit { prefs ->
            prefs[Keys.PLAN_STATUS] = "free"
            prefs[Keys.PLAN_CANCELLED] = true
        }
    }

    suspend fun recordAiUsage(model: NexisModel, isVoice: Boolean, sentenceCount: Int = 1) {
        context.nexisDataStore.edit { prefs ->
            val today = currentLocalDayKey()
            val storedDay = prefs[Keys.LAST_USAGE_LOCAL_DAY] ?: today
            val currentCredits = if (storedDay == today) prefs[Keys.CREDITS_USED_TODAY] ?: 0 else 0
            val currentSentences = if (storedDay == today) prefs[Keys.SENTENCES_USED_TODAY] ?: 0 else 0
            prefs[Keys.LAST_USAGE_LOCAL_DAY] = today
            prefs[Keys.CREDITS_USED_TODAY] = currentCredits + model.creditWeight
            prefs[Keys.SENTENCES_USED_TODAY] = currentSentences + sentenceCount.coerceAtLeast(1)
            if (isVoice) {
                prefs[Keys.VOICE_SESSIONS] = (prefs[Keys.VOICE_SESSIONS] ?: 0) + 1
            }
            when (model) {
                NexisModel.FLASH_LITE -> prefs[Keys.FLASH_LITE_MSGS] = (prefs[Keys.FLASH_LITE_MSGS] ?: 0) + 1
                NexisModel.FLASH -> prefs[Keys.FLASH_MSGS] = (prefs[Keys.FLASH_MSGS] ?: 0) + 1
                NexisModel.HYDROGEN -> prefs[Keys.HYDROGEN_MSGS] = (prefs[Keys.HYDROGEN_MSGS] ?: 0) + 1
            }
        }
    }

    suspend fun resetUsageCounters() {
        context.nexisDataStore.edit { prefs ->
            prefs[Keys.VOICE_SESSIONS] = 0
            prefs[Keys.CREDITS_USED_TODAY] = 0
            prefs[Keys.SENTENCES_USED_TODAY] = 0
            prefs[Keys.HYDROGEN_MSGS] = 0
            prefs[Keys.FLASH_LITE_MSGS] = 0
            prefs[Keys.FLASH_MSGS] = 0
        }
    }

    suspend fun resetPreferencesToDefault() {
        context.nexisDataStore.edit { prefs ->
            prefs[Keys.SELECTED_MODEL] = NexisModel.HYDROGEN.id
            prefs[Keys.RESPONSE_STYLE] = ResponseStyle.BALANCED.id
            prefs[Keys.STREAMING_ENABLED] = true
            prefs[Keys.AUTO_SPEAK] = true
            prefs[Keys.SPEECH_RATE] = 0.93f
            prefs[Keys.SPEECH_PITCH] = 0.94f
            prefs[Keys.LIVE_TRANSCRIPT] = true
            prefs[Keys.VOICE_PROFILE] = LunarVoiceProfile.CLAUDE_WARM.id
            prefs[Keys.FONT_SCALE] = 1.0f
            prefs[Keys.HIGH_CONTRAST] = false
            prefs[Keys.GLOW_INTENSITY] = 1.25f
            prefs[Keys.REDUCED_MOTION] = false
            prefs[Keys.AUTO_OPTIMIZE_LOW_END] = true
            prefs[Keys.ORB_STYLE] = LunarOrbStyle.SANTA_MOON.id
            prefs[Keys.BACKDROP_THEME] = LunarBackdropTheme.DARK_WHITE_SNOW.id
            prefs[Keys.VFX_PRESET] = LunarVfxPreset.SNOWFALL.id
            prefs[Keys.CUSTOM_CUP_COLOR_ARGB] = 0
            prefs[Keys.CUSTOM_TOP_COLOR_ARGB] = 0
            prefs[Keys.DESKTOP_WINDOW_MODE] = false
            prefs[Keys.SAFE_GUARDRAILS] = false
            prefs[Keys.SAVE_HISTORY] = true
            prefs[Keys.VOICE_PRIVACY] = false
        }
    }
}
