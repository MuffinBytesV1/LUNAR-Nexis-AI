package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.actions.DevicePermissionsStatus
import com.example.data.actions.InstalledAppInfo
import com.example.data.actions.PhoneCommand
import com.example.data.preferences.NexisUserSettings
import com.example.data.screen.ScreenShareState
import com.example.data.voice.VoicePhase
import com.example.data.voice.VoiceUiState
import com.example.data.voice.WakeWordState
import com.example.ui.components.AmberMicDomeButton
import com.example.ui.components.EclipseNavigationMenuSheet
import com.example.ui.components.EclipseTopHeader
import com.example.ui.components.EclipseTouchVfxOverlay
import com.example.ui.components.EclipseVoiceHorizonBackdrop
import com.example.ui.components.PhoneActionsSheet
import com.example.ui.components.VoicePetalOrb
import com.example.ui.theme.EclipseRimLight
import com.example.ui.theme.NexisBlack
import com.example.ui.theme.NexisBorderSubtle
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisError
import com.example.ui.theme.NexisFrostWhite
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisSurfaceElevated
import com.example.ui.theme.NexisSurfaceHigh
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import com.example.ui.theme.NexisTextSecondary

@Composable
fun VoiceScreen(
    settings: NexisUserSettings,
    voiceState: VoiceUiState,
    screenShareState: ScreenShareState,
    wakeWordState: WakeWordState,
    gameCoachEnabled: Boolean = false,
    gameCoachIntervalSeconds: Int = 8,
    isFlashlightOn: Boolean,
    installedApps: List<InstalledAppInfo>,
    permissionsStatus: DevicePermissionsStatus = DevicePermissionsStatus(),
    onToggleMic: () -> Unit,
    onSubmitTextPrompt: (String) -> Unit,
    onReplayLast: () -> Unit,
    onStopAll: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onStartScreenShare: (resultCode: Int, data: android.content.Intent) -> Unit,
    onStopScreenShare: () -> Unit,
    onToggleGameCoach: () -> Unit = {},
    onSetGameCoachInterval: (Int) -> Unit = {},
    onStartWakeWord: () -> Unit,
    onStopWakeWord: () -> Unit,
    onAnalyzeScreen: () -> Unit,
    onExecuteCommand: (PhoneCommand) -> Unit,
    onRefreshPermissions: () -> Unit = {},
    onOpenPermissionSetting: (String) -> Unit = {},
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onOpenChat: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenCodeStudio: () -> Unit = {},
    onOpenConverter: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showTypeDialog by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var typedVoicePrompt by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onToggleMic()
        else onNotify("Microphone permission denied. Tap the menu to type a prompt or share your screen.")
    }

    val wakePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val micOk = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micOk) onStartWakeWord()
        else onNotify("Microphone permission is needed to listen for \"Hey Zarb\".")
    }

    fun toggleWakeWordWithPermissions() {
        if (wakeWordState.isActive) {
            onStopWakeWord()
            return
        }
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isEmpty()) onStartWakeWord()
        else wakePermissionLauncher.launch(needed.toTypedArray())
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            onStartScreenShare(result.resultCode, result.data!!)
        } else {
            onNotify("Screen sharing cancelled.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (manager != null) screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
    }

    fun launchScreenShareFlow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
            if (manager != null) screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
            else onNotify("Screen sharing isn't supported on this device.")
        }
    }

    val isListening = voiceState.phase == VoicePhase.LISTENING
    val isActive = voiceState.phase == VoicePhase.LISTENING ||
        voiceState.phase == VoicePhase.THINKING ||
        voiceState.phase == VoicePhase.SPEAKING

    val voiceGlowEnergy = when (voiceState.phase) {
        VoicePhase.LISTENING -> 0.88f
        VoicePhase.SPEAKING -> 0.92f
        VoicePhase.THINKING -> 0.72f
        VoicePhase.ERROR -> 0.16f
        VoicePhase.IDLE -> if (screenShareState.isSharing) 0.45f else 0.15f
    }

    val headlinePrompt = when {
        voiceState.phase == VoicePhase.LISTENING && voiceState.partialTranscript.isNotBlank() && settings.liveVoiceTranscript ->
            "\"${voiceState.partialTranscript}\""
        voiceState.phase == VoicePhase.LISTENING -> "Listening..."
        voiceState.phase == VoicePhase.THINKING ->
            if (screenShareState.isSharing) "Reading your screen..." else "Thinking..."
        voiceState.phase == VoicePhase.SPEAKING && voiceState.spokenResponse.isNotBlank() && settings.liveVoiceTranscript ->
            voiceState.spokenResponse
        voiceState.phase == VoicePhase.ERROR ->
            voiceState.errorMessage ?: "Something went wrong. Tap the mic to retry."
        voiceState.spokenResponse.isNotBlank() -> voiceState.spokenResponse
        screenShareState.isSharing -> "I can see your screen. Ask me anything!"
        else -> "Hey — how can I help?"
    }

    EclipseTouchVfxOverlay(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NexisBlack),
        ) {
            // Exact deep obsidian + warm top glow + rising golden-amber lunar horizon dome
            EclipseVoiceHorizonBackdrop(
                energy = voiceGlowEnergy,
                modifier = Modifier.fillMaxSize(),
            )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.navigationBars),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Exact top header from screenshot: `<` | "Voice Assistant" | `≡`
            EclipseTopHeader(
                title = "Voice Assistant",
                onLeadingClick = onOpenChat,
                leadingContentDescription = "Back to AI Assistant",
                leadingTestTag = "voice_open_chat_button",
                onTrailingClick = { showMenuSheet = true },
                trailingContentDescription = "Open voice menu",
                trailingTestTag = "voice_menu_button",
            )

            // Compact live screen-share strip ONLY when actively sharing
            AnimatedVisibility(visible = screenShareState.isSharing) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NexisCharcoal.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, EclipseRimLight.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("screen_share_preview_card"),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            screenShareState.latestFrame?.let { frame ->
                                Image(
                                    bitmap = frame.asImageBitmap(),
                                    contentDescription = "Live shared screen",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(34.dp).height(48.dp).clip(RoundedCornerShape(8.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Screen Live", style = MaterialTheme.typography.titleSmall, color = NexisTextPrimary)
                                Text("Ask aloud or tap Analyze", style = MaterialTheme.typography.labelSmall, color = NexisTextSecondary)
                            }
                            Surface(
                                onClick = onAnalyzeScreen,
                                shape = RoundedCornerShape(50),
                                color = NexisOrange,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("analyze_screen_button"),
                            ) {
                                Text("Analyze", style = MaterialTheme.typography.labelSmall, color = NexisFrostWhite, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                        if (gameCoachEnabled) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Coach:", style = MaterialTheme.typography.labelSmall, color = NexisOrangeBright)
                                listOf(5, 8, 15).forEach { seconds ->
                                    FilterChip(
                                        selected = gameCoachIntervalSeconds == seconds,
                                        onClick = { onSetGameCoachInterval(seconds) },
                                        label = { Text("${seconds}s") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NexisOrangeContainer,
                                            selectedLabelColor = NexisOrangeBright,
                                        ),
                                        modifier = Modifier.testTag("game_coach_pace_${seconds}s"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Centerpiece 3D swirling amber petal orb floating serenely in warm obsidian void
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.0f),
                contentAlignment = Alignment.Center,
            ) {
                val orbSize = minOf(maxWidth * 0.72f, maxHeight * 0.90f, 270.dp).coerceAtLeast(180.dp)
                VoicePetalOrb(
                    phase = voiceState.phase,
                    amplitude = voiceState.amplitude,
                    energy = voiceGlowEnergy,
                    modifier = Modifier
                        .size(orbSize)
                        .testTag("voice_orb"),
                )
            }

            // Exact clean centered greeting below the orb
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
                    .padding(horizontal = 28.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top,
            ) {
                Text(
                    text = headlinePrompt,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 20.sp,
                        lineHeight = 28.sp,
                        letterSpacing = 0.sp,
                    ),
                    color = if (voiceState.phase == VoicePhase.ERROR) NexisError else NexisTextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("voice_transcript_text"),
                )

                AnimatedVisibility(
                    visible = isListening,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Row(
                        modifier = Modifier.padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val weights = listOf(0.42f, 0.75f, 1.0f, 0.75f, 0.42f)
                        weights.forEachIndexed { idx, w ->
                            val barH = (7f + (voiceState.amplitude.coerceIn(0.08f, 1f) * 24f * w) + (if (idx % 2 == 0) 2f else 0f)).dp
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(barH)
                                    .clip(RoundedCornerShape(50))
                                    .background(NexisOrangeBright),
                            )
                        }
                    }
                }
            }

            // Iconic centered glowing microphone button sitting inside the rising horizon dome
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 30.dp, top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                AmberMicDomeButton(
                    isActive = isActive,
                    isListening = isListening,
                    amplitude = voiceState.amplitude,
                    onClick = {
                        if (isActive) {
                            onToggleMic()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onToggleMic()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    testTag = "voice_mic_button",
                )
            }
        }
        }
    }

    if (showMenuSheet) {
        EclipseNavigationMenuSheet(
            title = "Voice Assistant",
            onDismiss = { showMenuSheet = false },
            onOpenAssistant = onOpenChat,
            onOpenVoice = { /* already here */ },
            onOpenProfile = onOpenProfile,
            onOpenCodeStudio = onOpenCodeStudio,
            onOpenConverter = onOpenConverter,
            onOpenPhoneControls = { showActionsSheet = true },
            onOpenSettings = onOpenSettings,
            extraVoiceSection = {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = NexisSurfaceElevated,
                    border = BorderStroke(1.dp, NexisBorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Voice Controls", style = MaterialTheme.typography.labelMedium, color = NexisOrangeBright)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoiceSheetChip(
                                icon = Icons.Filled.Keyboard,
                                label = "Type",
                                active = false,
                                modifier = Modifier.weight(1f).testTag("voice_type_button"),
                            ) {
                                showMenuSheet = false
                                showTypeDialog = true
                            }
                            VoiceSheetChip(
                                icon = if (settings.autoSpeakVoiceReplies) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                                label = if (settings.autoSpeakVoiceReplies) "Speak ON" else "Muted",
                                active = settings.autoSpeakVoiceReplies,
                                modifier = Modifier.weight(1f).testTag("voice_autospeak_toggle"),
                            ) {
                                onToggleAutoSpeak(!settings.autoSpeakVoiceReplies)
                            }
                            VoiceSheetChip(
                                icon = Icons.Outlined.Replay,
                                label = "Replay",
                                active = false,
                                modifier = Modifier.weight(1f).testTag("voice_replay_button"),
                            ) {
                                showMenuSheet = false
                                if (isActive) onStopAll() else onReplayLast()
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoiceSheetChip(
                                icon = if (screenShareState.isSharing) Icons.Filled.StopScreenShare else Icons.Filled.ScreenShare,
                                label = if (screenShareState.isSharing) "Stop Share" else "Share Screen",
                                active = screenShareState.isSharing,
                                modifier = Modifier.weight(1f).testTag("voice_screen_share_button"),
                            ) {
                                showMenuSheet = false
                                if (screenShareState.isSharing) onStopScreenShare() else launchScreenShareFlow()
                            }
                            VoiceSheetChip(
                                icon = Icons.Filled.SportsEsports,
                                label = if (gameCoachEnabled) "Coach ON" else "Game Coach",
                                active = gameCoachEnabled,
                                modifier = Modifier.weight(1f).testTag("game_coach_toggle_button"),
                            ) {
                                onToggleGameCoach()
                            }
                        }
                        Surface(
                            onClick = { toggleWakeWordWithPermissions() },
                            shape = RoundedCornerShape(12.dp),
                            color = if (wakeWordState.isActive) NexisOrangeContainer else NexisSurfaceHigh,
                            border = BorderStroke(1.dp, if (wakeWordState.isActive) NexisOrange else NexisBorderSubtle),
                            modifier = Modifier.fillMaxWidth().testTag("voice_wake_word_pill"),
                        ) {
                            Text(
                                text = if (wakeWordState.isActive) "\"Hey Zarb\" hands-free wake is ON" else "Enable \"Hey Zarb\" wake word",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (wakeWordState.isActive) NexisOrangeBright else NexisTextPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                    }
                }
            },
        )
    }

    if (showActionsSheet) {
        PhoneActionsSheet(
            isFlashlightOn = isFlashlightOn,
            installedApps = installedApps,
            permissionsStatus = permissionsStatus,
            onRefreshPermissions = onRefreshPermissions,
            onOpenPermissionSetting = onOpenPermissionSetting,
            onExecuteCommand = onExecuteCommand,
            onLaunchApp = onLaunchApp,
            onDismiss = { showActionsSheet = false },
        )
    }

    if (showTypeDialog) {
        AlertDialog(
            onDismissRequest = { showTypeDialog = false },
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Ask Voice Assistant", color = NexisTextPrimary) },
            text = {
                OutlinedTextField(
                    value = typedVoicePrompt,
                    onValueChange = { typedVoicePrompt = it },
                    placeholder = { Text("Ask anything or run a command...", color = NexisTextMuted) },
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NexisOrange,
                        unfocusedBorderColor = NexisBorderSubtle,
                        focusedTextColor = NexisTextPrimary,
                        unfocusedTextColor = NexisTextPrimary,
                        focusedContainerColor = NexisSurfaceElevated,
                        unfocusedContainerColor = NexisSurfaceElevated,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("voice_typed_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (typedVoicePrompt.isNotBlank()) {
                            onSubmitTextPrompt(typedVoicePrompt.trim())
                            typedVoicePrompt = ""
                            showTypeDialog = false
                        }
                    },
                ) { Text("Ask", color = NexisOrangeBright) }
            },
            dismissButton = {
                TextButton(onClick = { showTypeDialog = false }) { Text("Cancel", color = NexisTextSecondary) }
            },
        )
    }
}

@Composable
private fun VoiceSheetChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) NexisOrangeContainer else NexisSurfaceHigh,
        border = BorderStroke(1.dp, if (active) NexisOrange else NexisBorderSubtle),
        modifier = modifier.minimumInteractiveComponentSize(),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = if (active) NexisOrangeBright else NexisTextPrimary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = NexisTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
