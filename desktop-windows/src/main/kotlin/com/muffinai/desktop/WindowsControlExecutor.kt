package com.muffinai.desktop

import java.awt.Desktop
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.prefs.Preferences

enum class DesktopPermissionGroup(
    val id: String,
    val title: String,
    val description: String,
) {
    DISPLAY_POWER(
        id = "perm_display_power",
        title = "Display & Power Control",
        description = "Allow screen brightness changes, display settings, and locking your PC",
    ),
    AUDIO_MEDIA(
        id = "perm_audio_media",
        title = "Audio & Media Playback",
        description = "Allow volume adjustments, mute toggle, and media playback controls",
    ),
    APP_LAUNCH(
        id = "perm_app_launch",
        title = "Launch Windows Apps & Browser",
        description = "Allow opening approved Windows apps, Explorer, Settings, and web searches",
    ),
}

data class DesktopPermissionsState(
    val displayPowerGranted: Boolean = false,
    val audioMediaGranted: Boolean = false,
    val appLaunchGranted: Boolean = false,
) {
    val grantedCount: Int
        get() = listOf(displayPowerGranted, audioMediaGranted, appLaunchGranted).count { it }

    fun isGranted(group: DesktopPermissionGroup): Boolean = when (group) {
        DesktopPermissionGroup.DISPLAY_POWER -> displayPowerGranted
        DesktopPermissionGroup.AUDIO_MEDIA -> audioMediaGranted
        DesktopPermissionGroup.APP_LAUNCH -> appLaunchGranted
    }

    fun toContextSummary(): String = buildString {
        append("Windows Device Permissions: ")
        append("display_power=").append(if (displayPowerGranted) "granted" else "denied").append(", ")
        append("audio_media=").append(if (audioMediaGranted) "granted" else "denied").append(", ")
        append("app_launch=").append(if (appLaunchGranted) "granted" else "denied")
    }
}

sealed interface DesktopCommand {
    data class SetBrightness(val percent: Int) : DesktopCommand
    data object VolumeUp : DesktopCommand
    data object VolumeDown : DesktopCommand
    data object ToggleMute : DesktopCommand
    data class MediaControl(val action: String) : DesktopCommand
    data class OpenSettings(val section: String) : DesktopCommand
    data class LaunchApp(val target: String) : DesktopCommand
    data class WebSearch(val query: String) : DesktopCommand
    data object LockWorkstation : DesktopCommand
}

data class DesktopActionResult(
    val executed: Boolean,
    val summary: String,
    val missingPermission: DesktopPermissionGroup? = null,
)

data class ParsedDesktopReply(
    val cleanReply: String,
    val commands: List<DesktopCommand>,
)

object WindowsControlExecutor {
    private val prefs: Preferences = Preferences.userRoot().node("com/muffinbytes/zarbai/controls")
    private val actionRegex = Regex("""\[\[ACTION:([A-Za-z0-9_]+)(?:\|([^\]]*))?]]""")

    private val allowedApps = mapOf(
        "notepad" to listOf("notepad.exe"),
        "calculator" to listOf("calc.exe"),
        "calc" to listOf("calc.exe"),
        "paint" to listOf("mspaint.exe"),
        "explorer" to listOf("explorer.exe"),
        "files" to listOf("explorer.exe"),
        "terminal" to listOf("cmd.exe", "/c", "start", "wt.exe"),
        "cmd" to listOf("cmd.exe", "/c", "start", "cmd.exe"),
        "edge" to listOf("cmd.exe", "/c", "start", "msedge"),
        "chrome" to listOf("cmd.exe", "/c", "start", "chrome"),
        "vscode" to listOf("cmd.exe", "/c", "start", "code"),
        "spotify" to listOf("cmd.exe", "/c", "start", "spotify:"),
        "taskmgr" to listOf("taskmgr.exe"),
    )

    private val allowedSettingsUris = mapOf(
        "display" to "ms-settings:display",
        "sound" to "ms-settings:sound",
        "audio" to "ms-settings:sound",
        "wifi" to "ms-settings:network-wifi",
        "network" to "ms-settings:network-status",
        "bluetooth" to "ms-settings:bluetooth",
        "privacy" to "ms-settings:privacy",
        "apps" to "ms-settings:appsfeatures",
        "update" to "ms-settings:windowsupdate",
        "power" to "ms-settings:powersleep",
        "main" to "ms-settings:",
    )

    fun loadPermissions(): DesktopPermissionsState = DesktopPermissionsState(
        displayPowerGranted = prefs.getBoolean(DesktopPermissionGroup.DISPLAY_POWER.id, false),
        audioMediaGranted = prefs.getBoolean(DesktopPermissionGroup.AUDIO_MEDIA.id, false),
        appLaunchGranted = prefs.getBoolean(DesktopPermissionGroup.APP_LAUNCH.id, false),
    )

    fun setPermission(group: DesktopPermissionGroup, granted: Boolean): DesktopPermissionsState {
        prefs.putBoolean(group.id, granted)
        return loadPermissions()
    }

    fun grantAllPermissions(): DesktopPermissionsState {
        DesktopPermissionGroup.entries.forEach { prefs.putBoolean(it.id, true) }
        return loadPermissions()
    }

    fun parseAiDirectives(rawText: String): ParsedDesktopReply {
        val commands = mutableListOf<DesktopCommand>()
        actionRegex.findAll(rawText).forEach { match ->
            val name = match.groupValues[1].trim().uppercase()
            val arg = match.groupValues[2].trim()
            mapDirective(name, arg)?.let { commands += it }
        }
        val clean = rawText.replace(actionRegex, "").trim()
        return ParsedDesktopReply(cleanReply = clean, commands = commands)
    }

    private fun mapDirective(name: String, arg: String): DesktopCommand? = when (name) {
        "SET_BRIGHTNESS", "BRIGHTNESS" ->
            DesktopCommand.SetBrightness(arg.filter { it.isDigit() }.toIntOrNull()?.coerceIn(10, 100) ?: 65)
        "VOLUME_UP" -> DesktopCommand.VolumeUp
        "VOLUME_DOWN" -> DesktopCommand.VolumeDown
        "MUTE", "TOGGLE_MUTE" -> DesktopCommand.ToggleMute
        "MEDIA_PLAY_PAUSE", "PLAY_PAUSE" -> DesktopCommand.MediaControl("play_pause")
        "MEDIA_NEXT", "NEXT_TRACK" -> DesktopCommand.MediaControl("next")
        "MEDIA_PREV", "PREVIOUS_TRACK" -> DesktopCommand.MediaControl("previous")
        "OPEN_SETTINGS" -> DesktopCommand.OpenSettings(arg.lowercase().ifBlank { "main" })
        "LAUNCH_APP", "OPEN_APP" -> if (arg.isNotBlank()) DesktopCommand.LaunchApp(arg.lowercase()) else null
        "WEB_SEARCH", "SEARCH" -> if (arg.isNotBlank()) DesktopCommand.WebSearch(arg) else null
        "LOCK_SCREEN", "LOCK_PC" -> DesktopCommand.LockWorkstation
        else -> null
    }

    fun parseLocalCommand(input: String): DesktopCommand? {
        val text = input.trim().lowercase()
        return when {
            text.startsWith("search ") || text.startsWith("google ") ->
                DesktopCommand.WebSearch(input.trim().substringAfter(' ').trim())
            Regex("""brightness.*?(\d{1,3})""").find(text) != null -> {
                val pct = Regex("""(\d{1,3})""").find(text)!!.groupValues[1].toInt().coerceIn(10, 100)
                DesktopCommand.SetBrightness(pct)
            }
            text in listOf("volume up", "louder", "turn up volume") -> DesktopCommand.VolumeUp
            text in listOf("volume down", "quieter", "turn down volume") -> DesktopCommand.VolumeDown
            text in listOf("mute", "unmute", "toggle mute") -> DesktopCommand.ToggleMute
            text in listOf("play music", "pause music", "play pause", "resume music") -> DesktopCommand.MediaControl("play_pause")
            text in listOf("next song", "next track", "skip track") -> DesktopCommand.MediaControl("next")
            text in listOf("previous song", "previous track", "last track") -> DesktopCommand.MediaControl("previous")
            text == "lock pc" || text == "lock screen" || text == "lock computer" -> DesktopCommand.LockWorkstation
            text.startsWith("open settings") -> {
                val section = text.removePrefix("open settings").trim().ifBlank { "main" }
                DesktopCommand.OpenSettings(section)
            }
            text.startsWith("open ") -> {
                val target = text.removePrefix("open ").trim()
                if (allowedApps.containsKey(target)) DesktopCommand.LaunchApp(target)
                else if (allowedSettingsUris.containsKey(target)) DesktopCommand.OpenSettings(target)
                else null
            }
            else -> null
        }
    }

    fun execute(command: DesktopCommand, permissions: DesktopPermissionsState): DesktopActionResult {
        val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        return when (command) {
            is DesktopCommand.SetBrightness -> {
                if (!permissions.displayPowerGranted) {
                    return DesktopActionResult(false, "Display & Power permission is off — allow it to change screen brightness.", DesktopPermissionGroup.DISPLAY_POWER)
                }
                if (!isWindows) {
                    return DesktopActionResult(true, "Simulated brightness -> ${command.percent}% (Windows WMI runs on Windows hosts)")
                }
                val pct = command.percent.coerceIn(10, 100)
                val ok = runPowerShell(
                    "(Get-WmiObject -Namespace root/WMI -Class WmiMonitorBrightnessMethods).WmiSetBrightness(1, $pct)"
                )
                if (ok) DesktopActionResult(true, "Set display brightness to $pct%")
                else DesktopActionResult(false, "Could not adjust WMI brightness (external desktop monitors often require OSD controls).")
            }

            DesktopCommand.VolumeUp -> runAudioKey(permissions, isWindows, 175, "Turned system volume up")
            DesktopCommand.VolumeDown -> runAudioKey(permissions, isWindows, 174, "Turned system volume down")
            DesktopCommand.ToggleMute -> runAudioKey(permissions, isWindows, 173, "Toggled system mute")

            is DesktopCommand.MediaControl -> {
                val (keyCode, label) = when (command.action) {
                    "next" -> 176 to "Skipped to next track"
                    "previous" -> 177 to "Returned to previous track"
                    else -> 179 to "Toggled media play/pause"
                }
                runAudioKey(permissions, isWindows, keyCode, label)
            }

            is DesktopCommand.OpenSettings -> {
                if (!permissions.appLaunchGranted) {
                    return DesktopActionResult(false, "App & Browser permission is off — allow it to open Windows Settings.", DesktopPermissionGroup.APP_LAUNCH)
                }
                val uri = allowedSettingsUris[command.section] ?: "ms-settings:"
                if (!isWindows) {
                    return DesktopActionResult(true, "Requested Windows Settings ($uri)")
                }
                val ok = runCommand(listOf("cmd.exe", "/c", "start", uri))
                if (ok) DesktopActionResult(true, "Opened Windows Settings (${command.section})")
                else DesktopActionResult(false, "Could not launch Windows Settings.")
            }

            is DesktopCommand.LaunchApp -> {
                if (!permissions.appLaunchGranted) {
                    return DesktopActionResult(false, "App & Browser permission is off — allow it to open Windows apps.", DesktopPermissionGroup.APP_LAUNCH)
                }
                val cmdArgs = allowedApps[command.target]
                    ?: return DesktopActionResult(false, "\"${command.target}\" is not in Zarb-AI's safe Windows app list.")
                if (!isWindows) {
                    return DesktopActionResult(true, "Requested launch of ${command.target}")
                }
                val ok = runCommand(cmdArgs)
                if (ok) DesktopActionResult(true, "Launched ${command.target}")
                else DesktopActionResult(false, "Failed to launch ${command.target}.")
            }

            is DesktopCommand.WebSearch -> {
                if (!permissions.appLaunchGranted) {
                    return DesktopActionResult(false, "App & Browser permission is off — allow it to search the web.", DesktopPermissionGroup.APP_LAUNCH)
                }
                val encoded = URLEncoder.encode(command.query, StandardCharsets.UTF_8)
                val url = "https://www.google.com/search?q=$encoded"
                return runCatching {
                    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                        Desktop.getDesktop().browse(URI(url))
                        DesktopActionResult(true, "Searched browser for \"${command.query}\"")
                    } else if (isWindows && runCommand(listOf("cmd.exe", "/c", "start", url))) {
                        DesktopActionResult(true, "Opened browser search for \"${command.query}\"")
                    } else {
                        DesktopActionResult(false, "Browser opening is unavailable here.")
                    }
                }.getOrElse {
                    DesktopActionResult(false, "Could not open browser: ${it.message}")
                }
            }

            DesktopCommand.LockWorkstation -> {
                if (!permissions.displayPowerGranted) {
                    return DesktopActionResult(false, "Display & Power permission is off — allow it before locking your PC.", DesktopPermissionGroup.DISPLAY_POWER)
                }
                if (!isWindows) {
                    return DesktopActionResult(true, "Requested Windows workstation lock")
                }
                val ok = runCommand(listOf("rundll32.exe", "user32.dll,LockWorkStation"))
                if (ok) DesktopActionResult(true, "Locked Windows workstation")
                else DesktopActionResult(false, "Could not lock workstation.")
            }
        }
    }

    private fun runAudioKey(
        permissions: DesktopPermissionsState,
        isWindows: Boolean,
        virtualKeyCode: Int,
        successLabel: String,
    ): DesktopActionResult {
        if (!permissions.audioMediaGranted) {
            return DesktopActionResult(false, "Audio & Media permission is off — allow it to control system sound.", DesktopPermissionGroup.AUDIO_MEDIA)
        }
        if (!isWindows) {
            return DesktopActionResult(true, "$successLabel (simulated on non-Windows OS)")
        }
        val script = "\$w = New-Object -ComObject WScript.Shell; \$w.SendKeys([char]$virtualKeyCode)"
        return if (runPowerShell(script)) {
            DesktopActionResult(true, successLabel)
        } else {
            DesktopActionResult(false, "Windows audio key dispatch failed.")
        }
    }

    private fun runPowerShell(command: String): Boolean =
        runCommand(listOf("powershell.exe", "-NoProfile", "-WindowStyle", "Hidden", "-Command", command))

    private fun runCommand(args: List<String>): Boolean = runCatching {
        ProcessBuilder(args)
            .redirectErrorStream(true)
            .start()
        true
    }.getOrDefault(false)

    fun commandLabel(command: DesktopCommand): String = when (command) {
        is DesktopCommand.SetBrightness -> "Set Brightness ${command.percent}%"
        DesktopCommand.VolumeUp -> "Volume Up"
        DesktopCommand.VolumeDown -> "Volume Down"
        DesktopCommand.ToggleMute -> "Mute / Unmute"
        is DesktopCommand.MediaControl -> "Media: ${command.action.replace('_', ' ')}"
        is DesktopCommand.OpenSettings -> "Open Settings (${command.section})"
        is DesktopCommand.LaunchApp -> "Launch ${command.target}"
        is DesktopCommand.WebSearch -> "Search \"${command.query}\""
        DesktopCommand.LockWorkstation -> "Lock PC"
    }
}
