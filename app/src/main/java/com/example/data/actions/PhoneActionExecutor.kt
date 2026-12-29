package com.example.data.actions

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.util.Locale

private const val TAG = "PhoneActionExecutor"

private val ACTION_DIRECTIVE_REGEX = Regex("\\[\\[ACTION:(\\{.*?\\})\\]\\]", RegexOption.DOT_MATCHES_ALL)

private val KNOWN_APP_PACKAGES: Map<String, List<String>> = mapOf(
    "roblox" to listOf("com.roblox.client"),
    "tiktok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
    "youtube" to listOf("com.google.android.youtube"),
    "instagram" to listOf("com.instagram.android"),
    "whatsapp" to listOf("com.whatsapp"),
    "snapchat" to listOf("com.snapchat.android"),
    "spotify" to listOf("com.spotify.music"),
    "discord" to listOf("com.discord"),
    "chrome" to listOf("com.android.chrome"),
    "maps" to listOf("com.google.android.apps.maps"),
    "googlemaps" to listOf("com.google.android.apps.maps"),
    "messages" to listOf("com.google.android.apps.messaging", "com.samsung.android.messaging"),
    "netflix" to listOf("com.netflix.mediaclient"),
    "facebook" to listOf("com.facebook.katana"),
    "twitter" to listOf("com.twitter.android"),
    "x" to listOf("com.twitter.android"),
    "gmail" to listOf("com.google.android.gm"),
    "telegram" to listOf("org.telegram.messenger"),
    "minecraft" to listOf("com.mojang.minecraftpe"),
    "fortnite" to listOf("com.epicgames.fortnite"),
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
)

data class PhoneActionResult(
    val success: Boolean,
    val actionTitle: String,
    val detail: String,
    val needsPermissionSetting: String? = null, // "write_settings" | "dnd_policy" | "call_phone"
)

data class DevicePermissionsStatus(
    val micGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val callPhoneGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val dndPolicyGranted: Boolean = false,
) {
    val grantedCount: Int
        get() = listOf(
            micGranted,
            notificationsGranted,
            callPhoneGranted,
            writeSettingsGranted,
            dndPolicyGranted,
        ).count { it }

    val totalCount: Int = 5

    fun summaryForAi(): String = buildString {
        append("mic=").append(if (micGranted) "granted" else "missing")
        append(", call_phone=").append(if (callPhoneGranted) "granted" else "dialer_fallback")
        append(", system_write_settings=").append(if (writeSettingsGranted) "granted" else "needs_grant")
        append(", dnd_policy=").append(if (dndPolicyGranted) "granted" else "needs_grant")
        append(", notifications=").append(if (notificationsGranted) "granted" else "missing")
    }
}

sealed interface PhoneCommand {
    data class OpenApp(val appName: String) : PhoneCommand
    data class Flashlight(val turnOn: Boolean?) : PhoneCommand // null = toggle
    data class SetAlarm(val hour: Int, val minute: Int, val label: String = "Zarb-AI Alarm") : PhoneCommand
    data class SetTimer(val seconds: Int, val label: String = "Zarb-AI Timer") : PhoneCommand
    data class OpenSettings(val section: String) : PhoneCommand
    data class AdjustVolume(val mode: String, val percent: Int? = null, val stream: String = "music") : PhoneCommand
    data class SetBrightness(val percent: Int? = null, val auto: Boolean? = null) : PhoneCommand
    data class SetAutoRotate(val enabled: Boolean) : PhoneCommand
    data class SetScreenTimeout(val seconds: Int) : PhoneCommand
    data class SetDoNotDisturb(val enabled: Boolean) : PhoneCommand
    data class SetRingerMode(val mode: String) : PhoneCommand // "normal", "vibrate", "silent"
    data class MediaControl(val action: String) : PhoneCommand // "play_pause", "next", "previous", "stop"
    data class WebSearch(val query: String) : PhoneCommand
    data class OpenUrl(val url: String) : PhoneCommand
    data object OpenCamera : PhoneCommand
    data object RecordVideo : PhoneCommand
    data class DialPhone(val number: String, val directCall: Boolean = true) : PhoneCommand
    data class DraftSms(val target: String, val body: String) : PhoneCommand
    data class DraftEmail(val to: String, val subject: String, val body: String) : PhoneCommand
    data class CreateCalendarEvent(val title: String, val location: String = "", val inMinutes: Int = 60) : PhoneCommand
    data class ShareText(val text: String) : PhoneCommand
    data class OpenMaps(val query: String) : PhoneCommand
    data class PlayMedia(val query: String) : PhoneCommand
}

data class ParsedAiOutput(
    val cleanText: String,
    val commands: List<PhoneCommand>,
) {
    val command: PhoneCommand? get() = commands.firstOrNull()
}

class PhoneActionExecutor(private val context: Context) {

    @Volatile
    var isFlashlightOn: Boolean = false
        private set

    fun getPermissionsStatus(): DevicePermissionsStatus {
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val call = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val writeSettings = Settings.System.canWrite(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dnd = nm?.isNotificationPolicyAccessGranted == true
        return DevicePermissionsStatus(
            micGranted = mic,
            notificationsGranted = notif,
            callPhoneGranted = call,
            writeSettingsGranted = writeSettings,
            dndPolicyGranted = dnd,
        )
    }

    fun openWriteSettingsPermissionScreen(): PhoneActionResult {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return PhoneActionResult(
            success = false,
            actionTitle = "System Settings permission needed",
            detail = "Toggle \"Allow modify system settings\" for Zarb-AI to control brightness, timeout, and rotation.",
            needsPermissionSetting = "write_settings",
        )
    }

    fun openDndPolicyPermissionScreen(): PhoneActionResult {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return PhoneActionResult(
            success = false,
            actionTitle = "Do Not Disturb access needed",
            detail = "Enable Zarb-AI in Do Not Disturb access so it can switch DND and silent ringer modes.",
            needsPermissionSetting = "dnd_policy",
        )
    }

    fun getInstalledApps(): List<InstalledAppInfo> {
        return try {
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val pm = context.packageManager
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                    if (label.isBlank()) return@mapNotNull null
                    InstalledAppInfo(label = label, packageName = pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }
        } catch (e: Exception) {
            Log.w(TAG, "Could not list installed apps", e)
            emptyList()
        }
    }

    /** Fast local parser so common phone commands execute immediately without waiting on the cloud. */
    fun parseLocalCommand(rawInput: String): PhoneCommand? {
        val stripped = rawInput
            .trim()
            .replace(Regex("(?i)^(?:hey\\s+zarb(?:\\s*ai)?|ok\\s+zarb(?:\\s*ai)?|hi\\s+zarb(?:\\s*ai)?|zarb(?:\\s*ai)?|hey\\s+lunar|ok\\s+lunar|hi\\s+lunar|lunar)[,\\s.:!?-]*"), "")
            .trim()
        val text = stripped.ifBlank { rawInput.trim() }
        val lower = text.lowercase(Locale.getDefault())

        // Flashlight
        if ("flashlight" in lower || "torch" in lower) {
            return when {
                "off" in lower || "disable" in lower || "stop" in lower -> PhoneCommand.Flashlight(false)
                "on" in lower || "enable" in lower || "start" in lower -> PhoneCommand.Flashlight(true)
                else -> PhoneCommand.Flashlight(null)
            }
        }

        // Brightness / Auto-brightness
        if ("brightness" in lower) {
            if ("auto" in lower || "adaptive" in lower) {
                val off = "off" in lower || "disable" in lower
                return PhoneCommand.SetBrightness(percent = null, auto = !off)
            }
            val pctMatch = Regex("(\\d{1,3})\\s*%?").find(lower)
            return when {
                pctMatch != null -> PhoneCommand.SetBrightness(percent = pctMatch.groupValues[1].toIntOrNull()?.coerceIn(1, 100), auto = false)
                "max" in lower || "full" in lower || "brightest" in lower -> PhoneCommand.SetBrightness(100, auto = false)
                "min" in lower || "lowest" in lower || "dim" in lower -> PhoneCommand.SetBrightness(12, auto = false)
                "half" in lower -> PhoneCommand.SetBrightness(50, auto = false)
                "up" in lower || "increase" in lower || "brighter" in lower -> PhoneCommand.SetBrightness(80, auto = false)
                "down" in lower || "lower" in lower || "dimmer" in lower -> PhoneCommand.SetBrightness(30, auto = false)
                else -> PhoneCommand.OpenSettings("display")
            }
        }

        // Auto-rotate
        if ("auto rotate" in lower || "auto-rotate" in lower || "screen rotation" in lower) {
            val disable = "off" in lower || "disable" in lower || "lock" in lower
            return PhoneCommand.SetAutoRotate(!disable)
        }

        // Screen timeout
        if ("screen timeout" in lower || "sleep timeout" in lower) {
            val match = Regex("(\\d+)\\s*(min|minute|minutes|sec|second|seconds)?").find(lower)
            if (match != null) {
                val n = match.groupValues[1].toIntOrNull() ?: 60
                val unit = match.groupValues[2]
                val sec = if (unit.startsWith("m")) n * 60 else n
                return PhoneCommand.SetScreenTimeout(sec.coerceIn(15, 1800))
            }
        }

        // Do Not Disturb
        if ("do not disturb" in lower || Regex("\\bdnd\\b").containsMatchIn(lower)) {
            val off = "off" in lower || "disable" in lower || "turn off" in lower
            return PhoneCommand.SetDoNotDisturb(!off)
        }

        // Ringer mode
        if ("vibrate mode" in lower || "set ringer to vibrate" in lower || "turn on vibrate" in lower) {
            return PhoneCommand.SetRingerMode("vibrate")
        }
        if ("silent mode" in lower || "silence my phone" in lower) {
            return PhoneCommand.SetRingerMode("silent")
        }
        if ("ring mode" in lower || "normal ringer" in lower || "unmute ringer" in lower) {
            return PhoneCommand.SetRingerMode("normal")
        }

        // Media playback hardware controls
        if (Regex("^(pause|resume|play/pause|toggle)\\s+(the\\s+)?(music|song|track|media|audio|playback)$").containsMatchIn(lower)) {
            return PhoneCommand.MediaControl("play_pause")
        }
        if (Regex("^(next|skip)\\s+(the\\s+)?(song|track|music)$").containsMatchIn(lower)) {
            return PhoneCommand.MediaControl("next")
        }
        if (Regex("^(previous|prev|last|back)\\s+(the\\s+)?(song|track|music)$").containsMatchIn(lower)) {
            return PhoneCommand.MediaControl("previous")
        }

        // Video capture vs Camera
        if (Regex("^(record|take|shoot|start)\\s+(a\\s+)?video\\b").containsMatchIn(lower)) {
            return PhoneCommand.RecordVideo
        }
        if (Regex("^(open|launch|start|go to)\\s+(the\\s+)?(camera|cam)\\b").containsMatchIn(lower) ||
            Regex("^take\\s+(a\\s+)?(photo|picture|pic|selfie)\\b").containsMatchIn(lower)
        ) {
            return PhoneCommand.OpenCamera
        }

        // Settings shortcuts
        if ("wifi" in lower || "wi-fi" in lower) {
            if ("open" in lower || "turn" in lower || "show" in lower || "go to" in lower || "settings" in lower) {
                return PhoneCommand.OpenSettings("wifi")
            }
        }
        if ("bluetooth" in lower && ("open" in lower || "turn" in lower || "show" in lower || "settings" in lower)) {
            return PhoneCommand.OpenSettings("bluetooth")
        }
        if ("hotspot" in lower && ("open" in lower || "settings" in lower || "turn" in lower)) {
            return PhoneCommand.OpenSettings("hotspot")
        }
        if ("settings" in lower && ("open" in lower || "launch" in lower || "go to" in lower)) {
            val section = when {
                "display" in lower || "brightness" in lower || "screen" in lower -> "display"
                "sound" in lower || "audio" in lower || "ringtone" in lower -> "sound"
                "battery" in lower || "power" in lower -> "battery"
                "airplane" in lower || "flight" in lower -> "airplane"
                "location" in lower || "gps" in lower -> "location"
                "notification" in lower -> "notifications"
                "storage" in lower -> "storage"
                "security" in lower || "privacy" in lower -> "security"
                "accessibility" in lower -> "accessibility"
                "app" in lower -> "apps"
                else -> "main"
            }
            return PhoneCommand.OpenSettings(section)
        }

        // Volume controls (with optional stream)
        if ("volume" in lower || lower == "mute" || lower == "unmute") {
            val stream = when {
                "alarm" in lower -> "alarm"
                "ring" in lower || "ringer" in lower -> "ring"
                "notification" in lower -> "notification"
                "call" in lower -> "call"
                else -> "music"
            }
            val pctMatch = Regex("(\\d{1,3})\\s*%?").find(lower)
            return when {
                "unmute" in lower -> PhoneCommand.AdjustVolume("set", 55, stream)
                "mute" in lower || "silent" in lower -> PhoneCommand.AdjustVolume("mute", null, stream)
                "max" in lower || "full" in lower -> PhoneCommand.AdjustVolume("set", 100, stream)
                "up" in lower || "louder" in lower || "increase" in lower || "raise" in lower ->
                    PhoneCommand.AdjustVolume("up", null, stream)
                "down" in lower || "lower" in lower || "quieter" in lower || "decrease" in lower ->
                    PhoneCommand.AdjustVolume("down", null, stream)
                pctMatch != null -> {
                    val pct = pctMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: 50
                    PhoneCommand.AdjustVolume("set", pct, stream)
                }
                else -> PhoneCommand.AdjustVolume("up", null, stream)
            }
        }

        // Timer
        if ("timer" in lower) {
            val match = Regex("(\\d+)\\s*(hour|hours|hr|hrs|minute|minutes|min|mins|second|seconds|sec|secs)").find(lower)
            if (match != null) {
                val amount = match.groupValues[1].toIntOrNull() ?: return null
                val unit = match.groupValues[2]
                val seconds = when {
                    unit.startsWith("h") -> amount * 3600
                    unit.startsWith("m") -> amount * 60
                    else -> amount
                }
                if (seconds > 0) return PhoneCommand.SetTimer(seconds, "Zarb-AI Timer")
            }
        }

        // Alarm
        if ("alarm" in lower || "wake me" in lower) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?").find(lower)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: return null
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val meridiem = timeMatch.groupValues[3].replace(".", "")
                if (meridiem == "pm" && hour in 1..11) hour += 12
                if (meridiem == "am" && hour == 12) hour = 0
                if (hour in 0..23 && minute in 0..59) {
                    return PhoneCommand.SetAlarm(hour, minute, "Zarb-AI Alarm")
                }
            }
        }

        // Dial / Direct Call number
        val callMatch = Regex("^(call|dial|phone)\\s+([+0-9][0-9\\s\\-]{2,})$").find(lower)
        if (callMatch != null) {
            return PhoneCommand.DialPhone(callMatch.groupValues[2].replace(" ", ""), directCall = callMatch.groupValues[1] == "call")
        }

        // Maps / Navigation
        val navMatch = Regex("^(navigate to|directions to|take me to|show on map|find on maps)\\s+(.+)$").find(lower)
        if (navMatch != null) {
            return PhoneCommand.OpenMaps(navMatch.groupValues[2].trim())
        }

        // Web search
        val searchMatch = Regex("^(search(?: google| the web)? for|google|look up)\\s+(.+)$").find(lower)
        if (searchMatch != null) {
            return PhoneCommand.WebSearch(searchMatch.groupValues[2].trim())
        }

        // Open URL directly
        val urlMatch = Regex("^(open|go to)\\s+(https?://\\S+|www\\.\\S+)$", RegexOption.IGNORE_CASE).find(text)
        if (urlMatch != null) {
            val url = urlMatch.groupValues[2]
            return PhoneCommand.OpenUrl(if (url.startsWith("http")) url else "https://$url")
        }

        // Open installed app
        val openAppMatch = Regex("^(open|launch|start|run|go to)\\s+(.+)$").find(lower)
        if (openAppMatch != null) {
            val target = openAppMatch.groupValues[2]
                .removePrefix("the ")
                .removePrefix("my ")
                .removeSuffix(" app")
                .removeSuffix(" game")
                .trim()
            if (target.isNotBlank() && target.length <= 40) {
                val installed = findMatchingApp(target)
                if (installed != null) {
                    return PhoneCommand.OpenApp(installed.label)
                }
                if (KNOWN_APP_PACKAGES.containsKey(target.replace(" ", ""))) {
                    return PhoneCommand.OpenApp(target)
                }
            }
        }

        // Play music
        val playMatch = Regex("^play\\s+(.+)$").find(lower)
        if (playMatch != null && "game" !in lower) {
            return PhoneCommand.PlayMedia(playMatch.groupValues[1].trim())
        }

        return null
    }

    /** Extracts one or more [[ACTION:{...}]] directives emitted by AI and strips them from display text. */
    fun extractAiAction(rawReply: String): ParsedAiOutput {
        val matches = ACTION_DIRECTIVE_REGEX.findAll(rawReply).toList()
        if (matches.isEmpty()) return ParsedAiOutput(rawReply, emptyList())
        val cleanText = rawReply.replace(ACTION_DIRECTIVE_REGEX, "").trim()
        val commands = matches.mapNotNull { match ->
            parseActionJson(match.groupValues[1])
        }
        return ParsedAiOutput(cleanText = cleanText, commands = commands)
    }

    private fun parseActionJson(jsonStr: String): PhoneCommand? = try {
        val obj = JSONObject(jsonStr)
        when (obj.optString("type").lowercase(Locale.US)) {
            "open_app" -> PhoneCommand.OpenApp(obj.optString("target"))
            "flashlight" -> PhoneCommand.Flashlight(
                when (obj.optString("state").lowercase(Locale.US)) {
                    "on" -> true
                    "off" -> false
                    else -> null
                }
            )
            "set_alarm" -> PhoneCommand.SetAlarm(
                hour = obj.optInt("hour", 7).coerceIn(0, 23),
                minute = obj.optInt("minute", 0).coerceIn(0, 59),
                label = obj.optString("label", "Zarb-AI Alarm"),
            )
            "set_timer" -> PhoneCommand.SetTimer(
                seconds = obj.optInt("seconds", 60).coerceAtLeast(1),
                label = obj.optString("label", "Zarb-AI Timer"),
            )
            "open_settings" -> PhoneCommand.OpenSettings(obj.optString("section", "main"))
            "volume" -> PhoneCommand.AdjustVolume(
                mode = obj.optString("mode", "up"),
                percent = if (obj.has("percent")) obj.optInt("percent") else null,
                stream = obj.optString("stream", "music"),
            )
            "set_brightness" -> PhoneCommand.SetBrightness(
                percent = if (obj.has("percent")) obj.optInt("percent").coerceIn(1, 100) else null,
                auto = if (obj.has("auto")) obj.optBoolean("auto") else null,
            )
            "auto_rotate" -> PhoneCommand.SetAutoRotate(obj.optBoolean("enabled", true))
            "screen_timeout" -> PhoneCommand.SetScreenTimeout(obj.optInt("seconds", 60).coerceIn(15, 1800))
            "set_dnd" -> PhoneCommand.SetDoNotDisturb(obj.optBoolean("enabled", true))
            "ringer_mode" -> PhoneCommand.SetRingerMode(obj.optString("mode", "normal"))
            "media_control" -> PhoneCommand.MediaControl(obj.optString("action", "play_pause"))
            "web_search" -> PhoneCommand.WebSearch(obj.optString("query"))
            "open_url" -> PhoneCommand.OpenUrl(obj.optString("url"))
            "open_camera" -> PhoneCommand.OpenCamera
            "record_video" -> PhoneCommand.RecordVideo
            "dial_phone" -> PhoneCommand.DialPhone(
                number = obj.optString("number"),
                directCall = obj.optBoolean("direct", true),
            )
            "draft_sms" -> PhoneCommand.DraftSms(obj.optString("target"), obj.optString("body"))
            "draft_email" -> PhoneCommand.DraftEmail(
                obj.optString("to"),
                obj.optString("subject"),
                obj.optString("body"),
            )
            "create_calendar_event" -> PhoneCommand.CreateCalendarEvent(
                title = obj.optString("title", "Event"),
                location = obj.optString("location", ""),
                inMinutes = obj.optInt("in_minutes", 60).coerceAtLeast(1),
            )
            "share_text" -> PhoneCommand.ShareText(obj.optString("text"))
            "open_maps" -> PhoneCommand.OpenMaps(obj.optString("query"))
            "play_media" -> PhoneCommand.PlayMedia(obj.optString("query"))
            else -> null
        }
    } catch (e: Exception) {
        Log.w(TAG, "Failed to parse AI action directive: $jsonStr", e)
        null
    }

    fun execute(command: PhoneCommand): PhoneActionResult {
        return try {
            when (command) {
                is PhoneCommand.Flashlight -> toggleFlashlight(command.turnOn)
                is PhoneCommand.OpenApp -> launchApp(command.appName)
                is PhoneCommand.SetAlarm -> setAlarm(command.hour, command.minute, command.label)
                is PhoneCommand.SetTimer -> setTimer(command.seconds, command.label)
                is PhoneCommand.OpenSettings -> openSettings(command.section)
                is PhoneCommand.AdjustVolume -> adjustVolume(command.mode, command.percent, command.stream)
                is PhoneCommand.SetBrightness -> setBrightness(command.percent, command.auto)
                is PhoneCommand.SetAutoRotate -> setAutoRotate(command.enabled)
                is PhoneCommand.SetScreenTimeout -> setScreenTimeout(command.seconds)
                is PhoneCommand.SetDoNotDisturb -> setDoNotDisturb(command.enabled)
                is PhoneCommand.SetRingerMode -> setRingerMode(command.mode)
                is PhoneCommand.MediaControl -> dispatchMediaControl(command.action)
                is PhoneCommand.WebSearch -> webSearch(command.query)
                is PhoneCommand.OpenUrl -> openUrl(command.url)
                PhoneCommand.OpenCamera -> openCamera()
                PhoneCommand.RecordVideo -> recordVideo()
                is PhoneCommand.DialPhone -> dialNumber(command.number, command.directCall)
                is PhoneCommand.DraftSms -> draftSms(command.target, command.body)
                is PhoneCommand.DraftEmail -> draftEmail(command.to, command.subject, command.body)
                is PhoneCommand.CreateCalendarEvent -> createCalendarEvent(command.title, command.location, command.inMinutes)
                is PhoneCommand.ShareText -> shareText(command.text)
                is PhoneCommand.OpenMaps -> openMaps(command.query)
                is PhoneCommand.PlayMedia -> playMedia(command.query)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing phone command: $command", e)
            PhoneActionResult(
                success = false,
                actionTitle = "Action failed",
                detail = e.localizedMessage ?: "Couldn't run that action on this device.",
            )
        }
    }

    fun launchPackage(packageName: String, label: String): PhoneActionResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return PhoneActionResult(false, "App unavailable", "Could not launch $label.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return PhoneActionResult(true, "Opened $label", "Launched $label on your phone.")
    }

    private fun setBrightness(percent: Int?, auto: Boolean?): PhoneActionResult {
        if (!Settings.System.canWrite(context)) {
            return openWriteSettingsPermissionScreen()
        }
        val cr = context.contentResolver
        if (auto == true) {
            Settings.System.putInt(
                cr,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            )
            return PhoneActionResult(true, "Adaptive brightness ON", "Enabled automatic screen brightness.")
        }
        Settings.System.putInt(
            cr,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        val pct = (percent ?: 60).coerceIn(1, 100)
        val value = ((pct / 100f) * 255f).toInt().coerceIn(2, 255)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, value)
        return PhoneActionResult(true, "Brightness $pct%", "Set screen brightness to $pct%.")
    }

    private fun setAutoRotate(enabled: Boolean): PhoneActionResult {
        if (!Settings.System.canWrite(context)) {
            return openWriteSettingsPermissionScreen()
        }
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            if (enabled) 1 else 0,
        )
        val word = if (enabled) "ON" else "Locked"
        return PhoneActionResult(true, "Auto-rotate $word", if (enabled) "Screen rotation enabled." else "Screen orientation locked.")
    }

    private fun setScreenTimeout(seconds: Int): PhoneActionResult {
        if (!Settings.System.canWrite(context)) {
            return openWriteSettingsPermissionScreen()
        }
        val ms = seconds.coerceIn(15, 1800) * 1000
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, ms)
        val label = if (seconds >= 60) "${seconds / 60} min" else "${seconds}s"
        return PhoneActionResult(true, "Screen timeout $label", "Display will sleep after $label of inactivity.")
    }

    private fun setDoNotDisturb(enabled: Boolean): PhoneActionResult {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return PhoneActionResult(false, "DND unavailable", "Notification service unavailable.")
        if (!nm.isNotificationPolicyAccessGranted) {
            return openDndPolicyPermissionScreen()
        }
        nm.setInterruptionFilter(
            if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
            else NotificationManager.INTERRUPTION_FILTER_ALL,
        )
        val state = if (enabled) "ON" else "OFF"
        return PhoneActionResult(true, "Do Not Disturb $state", "Turned Do Not Disturb $state.")
    }

    private fun setRingerMode(mode: String): PhoneActionResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return PhoneActionResult(false, "Audio unavailable", "Could not access AudioManager.")
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val target = when (mode.lowercase(Locale.US)) {
            "vibrate" -> AudioManager.RINGER_MODE_VIBRATE
            "silent", "mute" -> {
                if (nm != null && !nm.isNotificationPolicyAccessGranted) {
                    return openDndPolicyPermissionScreen()
                }
                AudioManager.RINGER_MODE_SILENT
            }
            else -> {
                if (nm != null && !nm.isNotificationPolicyAccessGranted &&
                    audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT
                ) {
                    return openDndPolicyPermissionScreen()
                }
                AudioManager.RINGER_MODE_NORMAL
            }
        }
        audioManager.ringerMode = target
        val title = when (target) {
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate Mode"
            AudioManager.RINGER_MODE_SILENT -> "Silent Mode"
            else -> "Ring Mode"
        }
        return PhoneActionResult(true, title, "Switched phone ringer to $title.")
    }

    private fun dispatchMediaControl(action: String): PhoneActionResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return PhoneActionResult(false, "Media unavailable", "Could not access AudioManager.")
        val (keyCode, label) = when (action.lowercase(Locale.US)) {
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT to "Next Track"
            "previous", "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS to "Previous Track"
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP to "Stopped Media"
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "Play / Pause"
        }
        val now = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        return PhoneActionResult(true, label, "Sent $label command to active media player.")
    }

    private fun toggleFlashlight(turnOn: Boolean?): PhoneActionResult {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return PhoneActionResult(false, "Flashlight unavailable", "Camera service not found.")
        val torchCameraId = cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return PhoneActionResult(false, "Flashlight unavailable", "No flash hardware found on this device.")

        val nextState = turnOn ?: !isFlashlightOn
        cameraManager.setTorchMode(torchCameraId, nextState)
        isFlashlightOn = nextState
        val stateWord = if (nextState) "ON" else "OFF"
        return PhoneActionResult(
            success = true,
            actionTitle = "Flashlight $stateWord",
            detail = "Turned your phone's flashlight $stateWord.",
        )
    }

    private fun findMatchingApp(query: String): InstalledAppInfo? {
        val normalized = query.lowercase(Locale.getDefault()).trim()
        if (normalized.isBlank()) return null
        val apps = getInstalledApps()
        return apps.firstOrNull { it.label.lowercase(Locale.getDefault()) == normalized }
            ?: apps.firstOrNull { it.label.lowercase(Locale.getDefault()).startsWith(normalized) }
            ?: apps.firstOrNull { it.label.lowercase(Locale.getDefault()).contains(normalized) }
            ?: apps.firstOrNull { normalized.contains(it.label.lowercase(Locale.getDefault())) && it.label.length >= 3 }
    }

    private fun launchApp(appName: String): PhoneActionResult {
        val compact = appName.lowercase(Locale.getDefault()).replace(" ", "").trim()
        val knownCandidates = KNOWN_APP_PACKAGES[compact].orEmpty()
        for (pkg in knownCandidates) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                val pretty = appName.replaceFirstChar { it.uppercase() }
                return PhoneActionResult(true, "Opened $pretty", "Launched $pretty on your phone.")
            }
        }
        val matched = findMatchingApp(appName)
            ?: return PhoneActionResult(
                success = false,
                actionTitle = "App not found",
                detail = "I couldn't find \"$appName\" installed on this phone.",
            )
        return launchPackage(matched.packageName, matched.label)
    }

    private fun setAlarm(hour: Int, minute: Int, label: String): PhoneActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        val formatted = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
        return PhoneActionResult(true, "Alarm set ($formatted)", "Created alarm \"$label\" for $formatted.")
    }

    private fun setTimer(seconds: Int, label: String): PhoneActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        val desc = when {
            seconds >= 3600 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
            seconds >= 60 -> "${seconds / 60}m ${if (seconds % 60 > 0) "${seconds % 60}s" else ""}".trim()
            else -> "${seconds}s"
        }
        return PhoneActionResult(true, "Timer started ($desc)", "Set a timer for $desc.")
    }

    private fun openSettings(section: String): PhoneActionResult {
        val (action, label) = when (section.lowercase(Locale.US)) {
            "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS to "Wi-Fi Settings"
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth Settings"
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS to "Display Settings"
            "sound", "audio" -> Settings.ACTION_SOUND_SETTINGS to "Sound Settings"
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery Settings"
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS to "Airplane Mode"
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location Settings"
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS to "Apps Settings"
            "notifications" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Settings.ACTION_APP_NOTIFICATION_SETTINGS to "Notification Settings"
            } else {
                Settings.ACTION_SETTINGS to "Settings"
            }
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS to "Storage Settings"
            "security" -> Settings.ACTION_SECURITY_SETTINGS to "Security Settings"
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility Settings"
            "hotspot", "tethering" -> Settings.ACTION_WIRELESS_SETTINGS to "Hotspot & Network Settings"
            "dnd" -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS to "Do Not Disturb Access"
            else -> Settings.ACTION_SETTINGS to "Settings"
        }
        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return PhoneActionResult(true, "Opened $label", "Launched Android $label.")
    }

    private fun adjustVolume(mode: String, percent: Int?, streamName: String): PhoneActionResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return PhoneActionResult(false, "Audio unavailable", "Could not access AudioManager.")
        val (stream, label) = when (streamName.lowercase(Locale.US)) {
            "alarm" -> AudioManager.STREAM_ALARM to "Alarm"
            "ring", "ringer" -> AudioManager.STREAM_RING to "Ring"
            "notification" -> AudioManager.STREAM_NOTIFICATION to "Notification"
            "call" -> AudioManager.STREAM_VOICE_CALL to "Call"
            else -> AudioManager.STREAM_MUSIC to "Media"
        }
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        return when (mode.lowercase(Locale.US)) {
            "up" -> {
                audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                val now = (audioManager.getStreamVolume(stream) * 100) / max
                PhoneActionResult(true, "$label Volume up ($now%)", "Increased $label volume to ~$now%.")
            }
            "down" -> {
                audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                val now = (audioManager.getStreamVolume(stream) * 100) / max
                PhoneActionResult(true, "$label Volume down ($now%)", "Lowered $label volume to ~$now%.")
            }
            "mute" -> {
                audioManager.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                PhoneActionResult(true, "$label muted", "Muted $label volume.")
            }
            "set" -> {
                val pct = (percent ?: 50).coerceIn(0, 100)
                val targetIndex = ((pct / 100f) * max).toInt().coerceIn(0, max)
                audioManager.setStreamVolume(stream, targetIndex, AudioManager.FLAG_SHOW_UI)
                PhoneActionResult(true, "$label Volume ($pct%)", "Set $label volume to ~$pct%.")
            }
            else -> PhoneActionResult(false, "Unknown volume command", "Try volume up, down, mute, or a percent.")
        }
    }

    private fun webSearch(query: String): PhoneActionResult {
        val url = "https://www.google.com/search?q=${Uri.encode(query)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return PhoneActionResult(true, "Searching \"$query\"", "Opened web search in your browser.")
    }

    private fun openUrl(url: String): PhoneActionResult {
        val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return PhoneActionResult(true, "Opened link", "Launched $safeUrl.")
    }

    private fun openCamera(): PhoneActionResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return PhoneActionResult(true, "Opened Camera", "Ready to take a photo.")
    }

    private fun recordVideo(): PhoneActionResult {
        val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return PhoneActionResult(true, "Video Camera Ready", "Opened camera in video recording mode.")
    }

    private fun dialNumber(number: String, directCall: Boolean): PhoneActionResult {
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE,
        ) == PackageManager.PERMISSION_GRANTED
        if (directCall && hasCallPermission) {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return PhoneActionResult(true, "Calling $number", "Placing call directly to $number.")
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return PhoneActionResult(
            success = true,
            actionTitle = "Dialer ready",
            detail = if (directCall) "Opened dialer for $number (grant Phone permission for instant direct dialing)." else "Opened dialer for $number.",
            needsPermissionSetting = if (directCall && !hasCallPermission) "call_phone" else null,
        )
    }

    private fun draftSms(target: String, body: String): PhoneActionResult {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$target")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return PhoneActionResult(true, "Message draft ready", "Opened Messages for $target.")
    }

    private fun draftEmail(to: String, subject: String, body: String): PhoneActionResult {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$to")).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return PhoneActionResult(true, "Email draft ready", "Opened email composer.")
    }

    private fun createCalendarEvent(title: String, location: String, inMinutes: Int): PhoneActionResult {
        val start = System.currentTimeMillis() + inMinutes * 60_000L
        val end = start + 60 * 60_000L
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
            putExtra(CalendarContract.Events.TITLE, title)
            if (location.isNotBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return PhoneActionResult(true, "Calendar event ready", "Opened Calendar for \"$title\".")
    }

    private fun shareText(text: String): PhoneActionResult {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(share, "Share with Zarb-AI").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        return PhoneActionResult(true, "Share sheet opened", "Ready to share via your chosen app.")
    }

    private fun openMaps(query: String): PhoneActionResult {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(query)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return PhoneActionResult(true, "Opened Maps", "Searching for $query on Maps.")
    }

    private fun playMedia(query: String): PhoneActionResult {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(android.app.SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            PhoneActionResult(true, "Playing \"$query\"", "Launched media search for \"$query\".")
        } catch (_: Exception) {
            webSearch("$query listen")
        }
    }
}
