package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.actions.DevicePermissionsStatus
import com.example.data.actions.InstalledAppInfo
import com.example.data.actions.PhoneActionResult
import com.example.data.actions.PhoneCommand
import com.example.data.ai.ImageAspectOption
import com.example.data.ai.ImageQualityOption
import com.example.data.ai.NexisModel
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.preferences.FREE_DAILY_SENTENCE_LIMIT
import com.example.data.preferences.GUEST_SIGN_IN_PROMPT_THRESHOLD
import com.example.data.preferences.NexisUserSettings
import com.example.data.voice.VoiceNotePlayer
import com.example.data.voice.VoiceNoteRecordingState
import com.example.ui.components.ChristmasMoonArtwork
import com.example.ui.components.EclipseAssistantBackdrop
import com.example.ui.components.EclipseNavigationMenuSheet
import com.example.ui.components.EclipseTopHeader
import com.example.ui.components.EclipseTouchVfxOverlay
import com.example.ui.components.IcyComposerOverlay
import com.example.ui.components.NexisFormattedMessage
import com.example.ui.components.PhoneActionsSheet
import com.example.ui.components.drawGlassSpecularSheen
import com.example.ui.components.rememberDeviceGravityTilt
import com.example.ui.components.rememberVfxClockSeconds
import com.example.ui.theme.EclipseRimCore
import com.example.ui.theme.EclipseRimLight
import com.example.ui.theme.NexisBlack
import com.example.ui.theme.NexisBorderSubtle
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisError
import com.example.ui.theme.NexisErrorContainer
import com.example.ui.theme.NexisFrostWhite
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisOrangeCore
import com.example.ui.theme.NexisSurfaceElevated
import com.example.ui.theme.NexisSurfaceHigh
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import com.example.ui.theme.NexisTextSecondary
import com.example.ui.theme.NexisUserBubble
import com.example.ui.viewmodel.ChatAttachment
import com.example.ui.viewmodel.GenerationUiState
import kotlinx.coroutines.delay

private val QuickStarterChips = listOf(
    "Today & Weather" to "What day, date, time, and weather is it today?",
    "Create photo" to "Generate a photorealistic snowy mountain cabin glowing warmly under a bright Christmas full moon.",
    "Send online pic" to "Send me a real picture of snowy pine trees from online.",
    "Phone control" to "Set my screen brightness to 60% and turn on Do Not Disturb.",
    "Write code" to "Show a clean Kotlin coroutine retry helper with exponential backoff.",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    settings: NexisUserSettings,
    conversations: List<ConversationEntity>,
    activeConversationId: Long?,
    messages: List<MessageEntity>,
    composerText: String,
    attachedMedia: ChatAttachment?,
    voiceNoteRecording: VoiceNoteRecordingState,
    generationState: GenerationUiState,
    dictationActive: Boolean,
    isFlashlightOn: Boolean,
    installedApps: List<InstalledAppInfo>,
    permissionsStatus: DevicePermissionsStatus = DevicePermissionsStatus(),
    lastActionResult: PhoneActionResult?,
    userPhotoUrl: String? = null,
    isGuest: Boolean = false,
    hasUnlimitedPlan: Boolean = settings.hasActivePlan,
    onStartFreeTrial: () -> Unit = {},
    onOpenTutorial: () -> Unit = {},
    onComposerTextChange: (String) -> Unit,
    onAttachMedia: (ChatAttachment?) -> Unit,
    onStartVoiceNote: () -> Unit,
    onStopVoiceNote: () -> Unit,
    onCancelVoiceNote: () -> Unit,
    onSendMessage: (String?) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerateLast: () -> Unit,
    onToggleDictation: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onSelectModel: (NexisModel) -> Unit,
    onExecuteCommand: (PhoneCommand) -> Unit,
    onRefreshPermissions: () -> Unit = {},
    onOpenPermissionSetting: (String) -> Unit = {},
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onDismissActionResult: () -> Unit,
    onNewChat: () -> Unit,
    onOpenConversation: (Long) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onOpenVoiceMode: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenCodeStudio: () -> Unit = {},
    onOpenConverter: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onGenerateImage: (prompt: String, sourceImageUri: String?, aspect: ImageAspectOption, quality: ImageQualityOption, photorealBoost: Boolean) -> Unit,
    onSaveGeneratedImage: (String) -> Unit,
    onEditGeneratedImage: (String) -> Unit,
    onDismissError: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var showModelSheet by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showImageStudioSheet by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            onAttachMedia(ChatAttachment(uri = uri.toString(), type = "image", mimeType = mime, label = "Image attached"))
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "video/mp4"
            onAttachMedia(ChatAttachment(uri = uri.toString(), type = "video", mimeType = mime, label = "Video attached"))
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "audio/mpeg"
            onAttachMedia(ChatAttachment(uri = uri.toString(), type = "audio", mimeType = mime, label = "Audio attached"))
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onToggleDictation()
        else onNotify("Microphone permission is needed for voice dictation.")
    }

    val voiceNotePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onStartVoiceNote()
        else onNotify("Microphone permission is needed to record a voice note.")
    }

    val callPhonePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onRefreshPermissions()
    }

    val isGenerating = generationState is GenerationUiState.Thinking ||
        generationState is GenerationUiState.GeneratingImage ||
        generationState is GenerationUiState.Streaming

    val keystrokePulse = remember { Animatable(0f) }
    LaunchedEffect(composerText) {
        if (composerText.isNotEmpty()) {
            keystrokePulse.snapTo(1f)
            keystrokePulse.animateTo(0f, animationSpec = tween(550))
        }
    }
    val baseEnergy = when {
        isGenerating -> 0.85f
        dictationActive -> 0.90f
        composerText.isNotEmpty() -> 0.45f
        else -> 0f
    }
    val smoothBaseEnergy by animateFloatAsState(
        targetValue = baseEnergy,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 200f),
        label = "assistantEnergy",
    )
    val aiGlowEnergy = (smoothBaseEnergy + keystrokePulse.value * 0.35f).coerceIn(0f, 1f)

    val streamLen = (generationState as? GenerationUiState.Streaming)?.text?.length ?: 0
    LaunchedEffect(messages.size, generationState is GenerationUiState.Thinking, generationState is GenerationUiState.GeneratingImage) {
        val total = messages.size + (if (isGenerating || generationState is GenerationUiState.Error) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }
    LaunchedEffect(streamLen / 24, streamLen > 0) {
        if (streamLen > 0) {
            listState.scrollToItem(index = messages.size, scrollOffset = 100_000)
        }
    }

    val modelPillLabel = settings.selectedModel.resolvedShortName(hasUnlimitedPlan)

    EclipseTouchVfxOverlay(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NexisBlack),
        ) {
            EclipseAssistantBackdrop(
                energy = aiGlowEnergy,
                modifier = Modifier.fillMaxSize(),
            )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            EclipseTopHeader(
                title = "Zarb-AI",
                onLeadingClick = onOpenProfile,
                leadingContentDescription = "Open Profile",
                leadingTestTag = "chat_profile_button",
                onTrailingClick = { showMenuSheet = true },
                trailingContentDescription = "Open menu and history",
                trailingTestTag = "chat_history_button",
            )

            // Subtle phone-command confirmation banner when executed
            AnimatedVisibility(visible = lastActionResult != null) {
                lastActionResult?.let { action ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (action.success) NexisOrangeContainer else NexisErrorContainer,
                        border = BorderStroke(1.dp, if (action.success) NexisOrangeBright.copy(alpha = 0.5f) else NexisError.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = if (action.success) NexisOrangeCore else NexisError, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${action.actionTitle} · ${action.detail}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexisTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val permKey = action.needsPermissionSetting
                            if (permKey != null) {
                                TextButton(
                                    onClick = {
                                        if (permKey == "call_phone") {
                                            callPhonePermLauncher.launch(Manifest.permission.CALL_PHONE)
                                        } else {
                                            onOpenPermissionSetting(permKey)
                                        }
                                    },
                                ) {
                                    Text("Allow", color = NexisOrangeBright)
                                }
                            }
                            IconButton(onClick = onDismissActionResult) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = NexisTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Message feed or minimalist glowing orb hero
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (messages.isEmpty() && !isGenerating && generationState !is GenerationUiState.Error) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val tilt by rememberDeviceGravityTilt(enabled = !settings.reducedMotion)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(172.dp)
                                .clip(CircleShape)
                                .clickable { onOpenVoiceMode() }
                                .testTag("chat_hero_orb"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        if (size.minDimension <= 0f) return@drawBehind
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    settings.effectiveTopColor.copy(alpha = 0.24f + aiGlowEnergy * 0.18f),
                                                    settings.effectiveCupColor.copy(alpha = 0.18f + aiGlowEnergy * 0.14f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                        )
                                    },
                            )
                            ChristmasMoonArtwork(
                                energy = aiGlowEnergy,
                                tiltDegrees = tilt.tiltAngleDeg,
                                size = 148.dp,
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Zarb-AI",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                            ),
                            color = NexisTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "The Better Version Of Lunar · Ask anything or tap the moon for Voice",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexisTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        if (!hasUnlimitedPlan) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                onClick = { showModelSheet = true },
                                shape = RoundedCornerShape(50),
                                color = NexisSurfaceHigh.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, settings.effectiveTopColor.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_free_sentence_badge"),
                            ) {
                                Text(
                                    text = "${settings.sentencesUsedToday} / $FREE_DAILY_SENTENCE_LIMIT free sentences · Resets 12 AM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = settings.effectiveTopColor,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_message_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(messages, key = { it.id }) { message ->
                            val isLastModel = message.role == "model" && message == messages.lastOrNull()
                            if (message.role == "user") {
                                ScreenshotUserBubble(
                                    message = message,
                                    userPhotoUrl = userPhotoUrl,
                                )
                            } else {
                                ScreenshotAssistantBubble(
                                    message = message,
                                    canRegenerate = isLastModel && !isGenerating,
                                    onCopy = {
                                        copyToClipboard(context, message.content)
                                        onNotify("Copied to clipboard")
                                    },
                                    onSpeak = { onSpeakMessage(message.content) },
                                    onRegenerate = onRegenerateLast,
                                    onSaveImage = onSaveGeneratedImage,
                                    onEditImage = onEditGeneratedImage,
                                    onNotify = onNotify,
                                )
                            }
                        }

                        if (generationState is GenerationUiState.Thinking) {
                            item(key = "thinking") {
                                ScreenshotThinkingCard()
                            }
                        } else if (generationState is GenerationUiState.GeneratingImage) {
                            item(key = "image_gen") {
                                ScreenshotImageGeneratingCard(prompt = generationState.prompt)
                            }
                        } else if (generationState is GenerationUiState.Streaming) {
                            item(key = "streaming") {
                                ScreenshotStreamingCard(text = generationState.text)
                            }
                        }

                        if (generationState is GenerationUiState.Error) {
                            item(key = "error") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = NexisErrorContainer,
                                    border = BorderStroke(1.dp, NexisError.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_error_banner"),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = generationState.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = NexisTextPrimary,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = onRegenerateLast) {
                                                Text("Retry", color = NexisOrangeBright)
                                            }
                                            TextButton(onClick = onDismissError) {
                                                Text("Dismiss", color = NexisTextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 20-message guest sign-in prompt banner
            AnimatedVisibility(visible = isGuest && settings.guestMessagesSent >= GUEST_SIGN_IN_PROMPT_THRESHOLD) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NexisSurfaceHigh,
                    border = BorderStroke(1.dp, NexisOrangeCore.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("guest_signin_prompt_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sign in with Google (${settings.guestMessagesSent} guest msgs sent)",
                                style = MaterialTheme.typography.labelLarge,
                                color = NexisTextPrimary,
                            )
                            Text(
                                text = "Go to Settings → Google Sign-In. Zarb-AI only knows your Google account name.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexisTextSecondary,
                            )
                        }
                        Surface(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(50),
                            color = NexisOrangeCore,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("guest_signin_settings_cta"),
                        ) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexisFrostWhite,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // Starter chips when conversation is empty
            AnimatedVisibility(visible = messages.isEmpty() && !isGenerating) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = onOpenTutorial,
                        shape = RoundedCornerShape(50),
                        color = NexisOrangeContainer,
                        border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_tutorial_chip"),
                    ) {
                        Text(
                            text = "Tutorial",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = NexisOrangeBright,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                    QuickStarterChips.forEach { (label, prompt) ->
                        Surface(
                            onClick = { onSendMessage(prompt) },
                            shape = RoundedCornerShape(50),
                            color = NexisSurfaceHigh.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, NexisBorderSubtle),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = NexisTextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            // Subtle centered dots indicator mirroring the screenshot above the composer card
            StatusDotIndicator(
                active = isGenerating || dictationActive,
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(start = 20.dp, bottom = 6.dp, top = 2.dp),
            )

            // Signature glowing warm amber-orange bottom composer card matching screenshot
            GlowingAmberComposerCard(
                composerText = composerText,
                attachedMedia = attachedMedia,
                voiceNoteRecording = voiceNoteRecording,
                isGenerating = isGenerating,
                dictationActive = dictationActive,
                glowEnergy = aiGlowEnergy,
                modelPillLabel = modelPillLabel,
                onComposerTextChange = onComposerTextChange,
                onOpenAttachSheet = { showAttachSheet = true },
                onPickCameraPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onPickGallery = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onOpenModelSheet = { showModelSheet = true },
                onRemoveMedia = { onAttachMedia(null) },
                onStopVoiceNote = onStopVoiceNote,
                onCancelVoiceNote = onCancelVoiceNote,
                onMicClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) onToggleDictation()
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onVoiceModeClick = onOpenVoiceMode,
                onSendClick = { onSendMessage(null) },
                onStopClick = onStopGeneration,
            )
        }
        }
    }

    if (showMenuSheet) {
        EclipseNavigationMenuSheet(
            title = "Zarb-AI",
            conversations = conversations,
            activeConversationId = activeConversationId,
            onDismiss = { showMenuSheet = false },
            onNewChat = onNewChat,
            onOpenAssistant = { /* already here */ },
            onOpenVoice = onOpenVoiceMode,
            onOpenProfile = onOpenProfile,
            onOpenCodeStudio = onOpenCodeStudio,
            onOpenConverter = onOpenConverter,
            onOpenPhoneControls = { showActionsSheet = true },
            onOpenSettings = onOpenSettings,
            onOpenTutorial = onOpenTutorial,
            onOpenConversation = onOpenConversation,
            onDeleteConversation = onDeleteConversation,
        )
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Add to Chat", style = MaterialTheme.typography.headlineSmall, color = NexisTextPrimary)
                Text(
                    "Attach photos, videos, or voice notes, or generate photorealistic images.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexisTextSecondary,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AttachTile(Icons.Filled.Image, "Photo", Modifier.weight(1f).testTag("attach_option_photo")) {
                        showAttachSheet = false
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    AttachTile(Icons.Filled.Videocam, "Video", Modifier.weight(1f).testTag("attach_option_video")) {
                        showAttachSheet = false
                        videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AttachTile(Icons.Filled.Mic, "Voice Note", Modifier.weight(1f).testTag("attach_option_voice_note")) {
                        showAttachSheet = false
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStartVoiceNote() else voiceNotePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    AttachTile(Icons.Filled.GraphicEq, "Audio Clip", Modifier.weight(1f).testTag("attach_option_audio_file")) {
                        showAttachSheet = false
                        audioPickerLauncher.launch("audio/*")
                    }
                }
                Surface(
                    onClick = {
                        showAttachSheet = false
                        showImageStudioSheet = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = NexisOrangeContainer,
                    border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().testTag("attach_option_ai_image_studio"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(NexisOrange.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = NexisOrangeBright, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Create AI Image", style = MaterialTheme.typography.titleSmall, color = NexisTextPrimary)
                            Text(
                                if (attachedMedia?.type == "image") "Transform your attached photo" else "Generate photorealistic scenes",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexisTextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImageStudioSheet) {
        AiImageStudioSheet(
            initialPrompt = composerText,
            hasAttachedPhoto = attachedMedia?.type == "image",
            onDismiss = { showImageStudioSheet = false },
            onGenerate = { prompt, aspect, quality, photoreal ->
                val photoUri = if (attachedMedia?.type == "image") attachedMedia.uri else null
                onComposerTextChange("")
                if (photoUri != null) onAttachMedia(null)
                showImageStudioSheet = false
                onGenerateImage(prompt, photoUri, aspect, quality, photoreal)
            },
        )
    }

    if (showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Select Mode", style = MaterialTheme.typography.headlineSmall, color = NexisTextPrimary)
                Text(
                    text = "MAKI V2 is Free for now! · 1,000 free sentences/day (resets 12 AM local time)",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexisOrangeCore,
                )
                Text(
                    text = "Paid Plans: 1-week free trial · $1/mo intro · $2/mo after trial",
                    style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                    color = NexisTextMuted,
                )
                Text(
                    text = "Features that are paid for are going to be under development for years because I'm a minor — I'm not even 18 yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexisTextSecondary,
                )
                NexisModel.entries.forEach { model ->
                    val selected = model == settings.selectedModel
                    val label = model.resolvedDisplayName(hasUnlimitedPlan)
                    Surface(
                        onClick = {
                            onSelectModel(model)
                            showModelSheet = false
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) NexisOrangeContainer else NexisSurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) NexisOrange else NexisBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("model_option_${model.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(label, style = MaterialTheme.typography.titleSmall, color = NexisTextPrimary)
                                    if (model == NexisModel.FLASH_LITE) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color(0xFFDCFCE7),
                                            border = BorderStroke(1.dp, Color(0xFF16A34A)),
                                        ) {
                                            Text(
                                                text = "Free for now",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF15803D),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = model.resolvedTagline(hasUnlimitedPlan),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexisTextSecondary,
                                )
                            }
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = NexisOrangeBright, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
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
}

@Composable
private fun ScreenshotUserBubble(
    message: MessageEntity,
    userPhotoUrl: String?,
) {
    val context = LocalContext.current
    val playingUri by VoiceNotePlayer.playingUri.collectAsStateWithLifecycle()
    val effectiveType = message.attachmentType ?: if (!message.imageUri.isNullOrBlank()) "image" else null
    val previewAvatar = if (LocalInspectionMode.current) painterResource(R.drawable.img_profile_avatar) else null

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Bottom,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NexisUserBubble,
            border = BorderStroke(1.dp, Color(0xFFA2B8D8)),
            modifier = Modifier.widthIn(max = 285.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!message.imageUri.isNullOrBlank()) {
                    when (effectiveType) {
                        "video" -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Video", tint = NexisOrangeBright, modifier = Modifier.size(20.dp))
                            Text("Video attached", style = MaterialTheme.typography.labelMedium, color = NexisTextPrimary)
                        }
                        "audio" -> {
                            val isPlaying = playingUri == message.imageUri
                            Row(
                                modifier = Modifier.clickable { VoiceNotePlayer.toggle(context, message.imageUri) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = NexisOrangeBright,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = if (isPlaying) "Playing voice note..." else "Voice note",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexisTextPrimary,
                                )
                            }
                        }
                        else -> AsyncImage(
                            model = message.imageUri,
                            contentDescription = "Attached photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexisTextPrimary,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        AsyncImage(
            model = userPhotoUrl ?: R.drawable.img_profile_avatar,
            contentDescription = "You",
            placeholder = previewAvatar,
            error = previewAvatar,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .border(1.dp, EclipseRimLight.copy(alpha = 0.45f), CircleShape),
        )
    }
}

@Composable
private fun ScreenshotAssistantBubble(
    message: MessageEntity,
    canRegenerate: Boolean,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onSaveImage: (String) -> Unit,
    onEditImage: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    var showFullScreenImage by remember { mutableStateOf(false) }
    var reaction by remember { mutableIntStateOf(0) } // 1 = up, -1 = down

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NexisSurfaceHigh,
            border = BorderStroke(1.dp, NexisBorderSubtle),
            modifier = Modifier.widthIn(max = 318.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (message.attachmentType == "generated_image" && !message.imageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = message.imageUri,
                        contentDescription = message.content,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showFullScreenImage = true }
                            .testTag("generated_ai_image_card"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onEditImage(message.imageUri) }) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = NexisOrangeBright, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit", color = NexisOrangeBright, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = { onSaveImage(message.imageUri) }) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = NexisOrangeCore, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save", color = NexisOrangeCore, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                NexisFormattedMessage(
                    text = message.content,
                    textColor = NexisTextPrimary,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Exact compact feedback/copy/listen toolbar matching the screenshot bubble footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            reaction = if (reaction == 1) 0 else 1
                            if (reaction == 1) onNotify("Thanks for the feedback")
                        }) {
                            Icon(
                                imageVector = if (reaction == 1) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = "Helpful",
                                tint = if (reaction == 1) NexisOrangeBright else NexisTextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(onClick = {
                            reaction = if (reaction == -1) 0 else -1
                            if (reaction == -1) onNotify("Noted — we'll improve this")
                        }) {
                            Icon(
                                imageVector = if (reaction == -1) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                                contentDescription = "Not helpful",
                                tint = if (reaction == -1) NexisError else NexisTextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = NexisTextMuted, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onSpeak) {
                            Icon(Icons.Outlined.VolumeUp, contentDescription = "Listen", tint = NexisTextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (canRegenerate) {
                        IconButton(onClick = onRegenerate) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate", tint = NexisOrangeBright, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showFullScreenImage && !message.imageUri.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { showFullScreenImage = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NexisBlack.copy(alpha = 0.96f))
                    .padding(16.dp),
            ) {
                AsyncImage(
                    model = message.imageUri,
                    contentDescription = message.content,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().align(Alignment.Center),
                )
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 18.dp),
                ) {
                    IconButton(onClick = { onSaveImage(message.imageUri) }) {
                        Icon(Icons.Filled.Download, contentDescription = "Save", tint = NexisOrangeBright)
                    }
                    IconButton(onClick = { showFullScreenImage = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = NexisTextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenshotThinkingCard() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NexisSurfaceHigh,
        border = BorderStroke(1.dp, EclipseRimLight.copy(alpha = 0.55f)),
        modifier = Modifier.testTag("typing_indicator"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatusDotIndicator(active = true)
            Text(
                text = "Thinking...",
                style = MaterialTheme.typography.bodySmall,
                color = NexisTextSecondary,
            )
        }
    }
}

@Composable
private fun ScreenshotStreamingCard(text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NexisSurfaceHigh,
        border = BorderStroke(1.dp, EclipseRimLight.copy(alpha = 0.55f)),
        modifier = Modifier
            .widthIn(max = 318.dp)
            .testTag("streaming_message_bubble"),
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            NexisFormattedMessage(text = text, textColor = NexisTextPrimary)
        }
    }
}

@Composable
private fun ScreenshotImageGeneratingCard(prompt: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NexisSurfaceHigh,
        border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.5f)),
        modifier = Modifier.widthIn(max = 300.dp).testTag("image_generating_placeholder"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(color = NexisOrangeBright, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
            Column {
                Text("Creating image...", style = MaterialTheme.typography.titleSmall, color = NexisTextPrimary)
                Text(prompt, style = MaterialTheme.typography.bodySmall, color = NexisTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun StatusDotIndicator(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "statusDots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "dotPhase",
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until 4) {
            val activeDot = if (active) {
                kotlin.math.abs(phase - i) < 0.75f
            } else {
                i == 0
            }
            Box(
                modifier = Modifier
                    .size(if (activeDot) 6.dp else 5.dp)
                    .clip(CircleShape)
                    .background(if (activeDot) NexisTextPrimary else NexisTextMuted.copy(alpha = 0.45f)),
            )
        }
    }
}

/**
 * Exact glowing burnt-amber composer card from the screenshot's middle phone:
 * - Warm obsidian top-left sweeping into radiant copper-orange bottom-right
 * - Top input row: "Search or ask anything" + Mic button (or Send Arrow when typing)
 * - Bottom action row: `+`, Camera, Gallery, Voice Mode on left + `Plus ⌄` model pill on right
 */
@Composable
private fun GlowingAmberComposerCard(
    composerText: String,
    attachedMedia: ChatAttachment?,
    voiceNoteRecording: VoiceNoteRecordingState,
    isGenerating: Boolean,
    dictationActive: Boolean,
    glowEnergy: Float,
    modelPillLabel: String,
    onComposerTextChange: (String) -> Unit,
    onOpenAttachSheet: () -> Unit,
    onPickCameraPhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onOpenModelSheet: () -> Unit,
    onRemoveMedia: () -> Unit,
    onStopVoiceNote: () -> Unit,
    onCancelVoiceNote: () -> Unit,
    onMicClick: () -> Unit,
    onVoiceModeClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
) {
    val canSend = composerText.isNotBlank() || attachedMedia != null
    var isFocused by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isIdleFrozen by remember { mutableStateOf(false) }

    // 4-second idle timer: freeze the bar AND text when left untouched for 4 seconds
    LaunchedEffect(composerText, isFocused, interactionTick, isGenerating, dictationActive) {
        isIdleFrozen = false
        if (!isGenerating && !dictationActive) {
            delay(4_000L)
            isIdleFrozen = true
        }
    }
    val iceProgress by animateFloatAsState(
        targetValue = if (isIdleFrozen) 1f else 0f,
        animationSpec = tween(durationMillis = if (isIdleFrozen) 1400 else 320),
        label = "composerIceFreeze",
    )
    val icyBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFB3EEFF),
                Color(0xFF38BDF8),
                Color(0xFF0284C7),
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(visible = voiceNoteRecording.isRecording) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NexisErrorContainer,
                border = BorderStroke(1.dp, NexisOrangeBright.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFDC2626)))
                    val mins = voiceNoteRecording.elapsedSeconds / 60
                    val secs = voiceNoteRecording.elapsedSeconds % 60
                    Text(
                        text = "Recording $mins:${secs.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.labelLarge,
                        color = NexisTextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCancelVoiceNote) { Text("Cancel", color = NexisTextMuted) }
                    Surface(onClick = onStopVoiceNote, shape = RoundedCornerShape(50), color = NexisOrange) {
                        Text("Attach", style = MaterialTheme.typography.labelMedium, color = NexisFrostWhite, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
        }

        AnimatedVisibility(visible = attachedMedia != null) {
            attachedMedia?.let { media ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NexisSurfaceElevated,
                    border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (media.type == "image") {
                            AsyncImage(
                                model = media.uri,
                                contentDescription = "Attached image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                            )
                        } else {
                            Icon(
                                imageVector = if (media.type == "video") Icons.Filled.Videocam else Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = NexisOrangeBright,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(media.label, style = MaterialTheme.typography.labelMedium, color = NexisTextPrimary)
                        IconButton(onClick = onRemoveMedia) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove", tint = NexisTextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Frosted Christmas winter composer bar with 4-second 3D icy takeover & icy text shader
        val sheenTime = rememberVfxClockSeconds()
        val visualExtras = com.example.ui.theme.LocalNexisVisualExtras.current
        val glowMult = visualExtras.glowAlphaMultiplier
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                            interactionTick++
                        }
                    }
                }
                .drawBehind {
                    if (size.width <= 0f || size.height <= 0f) return@drawBehind
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                (if (iceProgress > 0.2f) Color(0xFF38BDF8) else NexisOrangeCore)
                                    .copy(alpha = 0.20f + glowEnergy * 0.16f + iceProgress * 0.16f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.68f, size.height * 0.80f),
                            radius = (size.width * 0.82f).coerceAtLeast(1f),
                        ),
                        topLeft = Offset(-8.dp.toPx(), -6.dp.toPx()),
                        size = Size(size.width + 16.dp.toPx(), size.height + 12.dp.toPx()),
                        cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                    )
                }
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF17223B),
                            Color(0xFF1E2E4E),
                            Color(0xFF253C66),
                            Color(0xFF2D4C7E),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 360f),
                    )
                )
                .drawBehind {
                    drawGlassSpecularSheen(
                        timeSec = sheenTime,
                        energy = glowEnergy,
                        glowScale = glowMult,
                    )
                }
                .border(
                    width = (1f + iceProgress * 0.6f).dp,
                    brush = Brush.linearGradient(
                        colors = if (iceProgress > 0.25f) {
                            listOf(
                                Color(0xFFE0F7FF),
                                Color(0xFF7DD3FC),
                                Color(0xFF38BDF8),
                            )
                        } else {
                            listOf(
                                Color(0xFF3A4E74),
                                EclipseRimLight.copy(alpha = 0.55f + glowEnergy * 0.28f),
                                EclipseRimCore.copy(alpha = 0.68f),
                            )
                        }
                    ),
                    shape = RoundedCornerShape(24.dp),
                ),
        ) {
            // 3D Winter Ice Bar + animated 3D skaters/forkers/stroller when idle for 4 seconds
            IcyComposerOverlay(
                iceProgress = iceProgress,
                shardsActive = isIdleFrozen,
                reducedMotion = visualExtras.reducedMotion,
                modifier = Modifier.matchParentSize(),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            ) {
                // Row 1: Input + Mic / Send
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        val isTextFrozen = iceProgress > 0.18f
                        val iceTextShadow = if (isTextFrozen) {
                            Shadow(
                                color = Color(0xFF0369A1),
                                offset = Offset(0f, 1.8f),
                                blurRadius = 4.5f,
                            )
                        } else null
                        val frozenPlaceholderStyle = if (isTextFrozen) {
                            MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                brush = icyBrush,
                                shadow = iceTextShadow,
                            )
                        } else {
                            MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                color = Color(0xFFCBD5E1).copy(alpha = 0.85f),
                            )
                        }
                        val frozenInputStyle = if (isTextFrozen) {
                            MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                brush = icyBrush,
                                shadow = iceTextShadow,
                            )
                        } else {
                            MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                color = Color(0xFFF8FAFC),
                            )
                        }
                        if (composerText.isEmpty()) {
                            Text(
                                text = when {
                                    dictationActive -> "Listening..."
                                    isTextFrozen -> "❄️ Search or ask anything..."
                                    else -> "Search or ask anything"
                                },
                                style = frozenPlaceholderStyle,
                            )
                        }
                        BasicTextField(
                            value = composerText,
                            onValueChange = {
                                interactionTick++
                                onComposerTextChange(it)
                            },
                            textStyle = frozenInputStyle,
                            cursorBrush = SolidColor(if (isTextFrozen) Color(0xFF7DD3FC) else Color(0xFFF8FAFC)),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send,
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { if (canSend && !isGenerating) onSendClick() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { state ->
                                    isFocused = state.isFocused
                                    interactionTick++
                                }
                                .testTag("chat_input_field"),
                        )
                    }

                    if (isGenerating) {
                        IconButton(
                            onClick = onStopClick,
                            modifier = Modifier.testTag("stop_generation_button"),
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(NexisOrange),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = NexisFrostWhite, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else if (canSend) {
                        IconButton(
                            onClick = onSendClick,
                            modifier = Modifier.testTag("send_message_button"),
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(NexisOrange),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Send", tint = NexisFrostWhite, modifier = Modifier.size(19.dp))
                            }
                        }
                    } else {
                        IconButton(
                            onClick = onMicClick,
                            modifier = Modifier.testTag("chat_mic_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = if (dictationActive) "Stop dictation" else "Voice input",
                                tint = if (dictationActive) Color(0xFF7DD3FC) else Color(0xFFF8FAFC),
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }

                // Row 2: Toolbar (`+`, Camera, Gallery, Voice Mode) + model pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenAttachSheet,
                            modifier = Modifier.testTag("attach_image_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add attachment or create image", tint = Color(0xFFF8FAFC), modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onPickCameraPhoto) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = "Pick photo", tint = Color(0xFFE2E8F0), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onPickGallery) {
                            Icon(Icons.Outlined.Image, contentDescription = "Gallery", tint = Color(0xFFE2E8F0), modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onVoiceModeClick,
                            modifier = Modifier.testTag("chat_voice_shortcut"),
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = "Open Voice Assistant", tint = Color(0xFF7DD3FC), modifier = Modifier.size(20.dp))
                        }
                    }

                    Surface(
                        onClick = onOpenModelSheet,
                        shape = RoundedCornerShape(50),
                        color = Color(0x4D0F172A),
                        border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.40f)),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("model_selector_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = modelPillLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color(0xFFF8FAFC),
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Choose model",
                                tint = Color(0xFFF8FAFC),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = NexisSurfaceElevated,
        border = BorderStroke(1.dp, NexisBorderSubtle),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = label, tint = NexisOrangeBright, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = NexisTextPrimary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiImageStudioSheet(
    initialPrompt: String,
    hasAttachedPhoto: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (String, ImageAspectOption, ImageQualityOption, Boolean) -> Unit,
) {
    var prompt by remember { mutableStateOf(initialPrompt) }
    var aspect by remember { mutableStateOf(ImageAspectOption.SQUARE) }
    var quality by remember { mutableStateOf(ImageQualityOption.NANO_BANANA) }
    var photorealBoost by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NexisCharcoal,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (hasAttachedPhoto) "Edit Photo" else "Create AI Image", style = MaterialTheme.typography.headlineSmall, color = NexisTextPrimary)
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("Describe the scene or edit...") },
                minLines = 2,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NexisOrange,
                    unfocusedBorderColor = NexisSurfaceHigh,
                    focusedTextColor = NexisTextPrimary,
                    unfocusedTextColor = NexisTextPrimary,
                ),
                modifier = Modifier.fillMaxWidth().testTag("ai_image_prompt_input"),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImageAspectOption.entries.forEach { opt ->
                    val selected = aspect == opt
                    Surface(
                        onClick = { aspect = opt },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) NexisOrangeContainer else NexisSurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) NexisOrange else NexisBorderSubtle),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(opt.label, style = MaterialTheme.typography.labelMedium, color = if (selected) NexisOrangeBright else NexisTextPrimary, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImageQualityOption.entries.forEach { opt ->
                    val selected = quality == opt
                    Surface(
                        onClick = { quality = opt },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) NexisOrangeContainer else NexisSurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) NexisOrange else NexisBorderSubtle),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(opt.label, style = MaterialTheme.typography.labelMedium, color = if (selected) NexisOrangeBright else NexisTextPrimary, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
                    }
                }
            }
            if (!hasAttachedPhoto) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Photorealistic Boost", style = MaterialTheme.typography.labelLarge, color = NexisTextPrimary)
                    Switch(checked = photorealBoost, onCheckedChange = { photorealBoost = it }, colors = SwitchDefaults.colors(checkedThumbColor = NexisFrostWhite, checkedTrackColor = NexisOrange))
                }
            }
            Button(
                onClick = { onGenerate(prompt, aspect, quality, photorealBoost) },
                enabled = prompt.isNotBlank() || hasAttachedPhoto,
                colors = ButtonDefaults.buttonColors(containerColor = NexisOrange, contentColor = NexisFrostWhite),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("ai_image_generate_submit"),
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (hasAttachedPhoto) "Apply Edit" else "Generate Image", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Zarb-AI", text))
}
