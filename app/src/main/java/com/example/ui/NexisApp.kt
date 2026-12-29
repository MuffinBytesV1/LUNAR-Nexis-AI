package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.cloud.UserAccountRepository
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.cloud.signOutGoogle
import com.example.data.diagnostics.DevicePerformanceProfile
import com.example.data.diagnostics.LocalDevicePerformance
import com.example.data.diagnostics.PerformanceTier
import com.example.data.preferences.FREE_DAILY_SENTENCE_LIMIT
import com.example.data.preferences.LunarOrbStyle
import com.example.data.preferences.LunarVisualState
import com.example.data.voice.VoicePhase
import com.example.data.voice.WakeWordHolder
import com.example.ui.components.FeatureTutorialDialog
import com.example.ui.components.NexisBrandMark
import com.example.ui.components.ZarbSpaceSantaLogo
import com.example.ui.components.rememberDeviceGravityTilt
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.BannedAccountScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodeStudioScreen
import com.example.ui.screens.MoneyConverterScreen
import com.example.ui.screens.MuffinSplashScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.NexisBlack
import com.example.ui.theme.NexisBorderSubtle
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisCosmosNight
import com.example.ui.theme.NexisError
import com.example.ui.theme.NexisObsidian
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import com.example.ui.theme.NexisTextSecondary
import com.example.ui.theme.NexisTheme
import com.example.ui.viewmodel.NexisDestination
import com.example.ui.viewmodel.NexisViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTabItem(
    val destination: NexisDestination,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
)

private val NavTabs = listOf(
    NavTabItem(NexisDestination.CHAT, Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    NavTabItem(NexisDestination.VOICE, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    NavTabItem(NexisDestination.CODE, Icons.Filled.Code, Icons.Outlined.Code),
    NavTabItem(NexisDestination.CONVERT, Icons.Filled.CurrencyExchange, Icons.Outlined.CurrencyExchange),
    NavTabItem(NexisDestination.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings),
)

@Composable
fun NexisApp(
    wakeEvent: Pair<Long, String?>? = null,
    onWakeEventConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val auth = remember(context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(context) }
        }
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            runCatching { Firebase.auth }.getOrNull()
        } else {
            null
        }
    }

    if (auth == null) {
        NexisTheme {
            FirebaseSetupNoticeScreen()
        }
        return
    }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    val activeUid = user?.uid.orEmpty()
    var splashComplete by rememberSaveable { mutableStateOf(false) }

    Crossfade(
        targetState = splashComplete,
        animationSpec = tween(durationMillis = 420),
        label = "splashToApp",
    ) { ready ->
        if (!ready) {
            NexisTheme {
                MuffinSplashScreen(
                    onFinished = { splashComplete = true },
                )
            }
        } else {
            key(activeUid) {
                val viewModel: NexisViewModel = viewModel(
                    key = "zarb_$activeUid",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) as Application
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val firestore = FirebaseFirestore.getInstance(databaseId)
                            NexisViewModel(
                                application = app,
                                currentUserId = activeUid,
                                accountRepository = UserAccountRepository(firestore),
                            )
                        }
                    },
                )
                AuthenticatedNexisApp(
                    isGuest = activeUid.isBlank(),
                    signedInEmail = user?.email,
                    signedInDisplayName = user?.displayName,
                    googlePhotoUrl = user?.photoUrl?.toString(),
                    wakeEvent = wakeEvent,
                    onWakeEventConsumed = onWakeEventConsumed,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedNexisApp(
    isGuest: Boolean,
    signedInEmail: String?,
    signedInDisplayName: String?,
    googlePhotoUrl: String?,
    wakeEvent: Pair<Long, String?>? = null,
    onWakeEventConsumed: () -> Unit = {},
    viewModel: NexisViewModel,
) {
    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val attachedMedia by viewModel.attachedMedia.collectAsStateWithLifecycle()
    val voiceNoteRecording by viewModel.voiceNoteRecordingState.collectAsStateWithLifecycle()
    val codeOutput by viewModel.codeOutput.collectAsStateWithLifecycle()
    val isCodeRunning by viewModel.isCodeRunning.collectAsStateWithLifecycle()
    val codeError by viewModel.codeError.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val dictationActive by viewModel.dictationActive.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val screenShareState by viewModel.screenShareState.collectAsStateWithLifecycle()
    val wakeWordState by viewModel.wakeWordState.collectAsStateWithLifecycle()
    val gameCoachEnabled by viewModel.gameCoachEnabled.collectAsStateWithLifecycle()
    val gameCoachIntervalSeconds by viewModel.gameCoachIntervalSeconds.collectAsStateWithLifecycle()
    val healthReport by viewModel.healthReport.collectAsStateWithLifecycle()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val permissionsStatus by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val lastActionResult by viewModel.lastActionResult.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val cloudAccountState by viewModel.cloudAccountState.collectAsStateWithLifecycle()
    val globalConfig by viewModel.globalConfig.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminUsersLoading by viewModel.adminUsersLoading.collectAsStateWithLifecycle()
    val adminLogs by viewModel.adminLogs.collectAsStateWithLifecycle()
    val adminBusy by viewModel.adminBusy.collectAsStateWithLifecycle()
    val adminCommandOutput by viewModel.adminCommandOutput.collectAsStateWithLifecycle()
    val feedbackEntries by viewModel.feedbackEntries.collectAsStateWithLifecycle()
    val exportSummary by viewModel.exportSummary.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val showTutorialDialog by viewModel.showTutorialDialog.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var isHalfWindow by remember { mutableStateOf(false) }
    var showDesktopExitDialog by remember { mutableStateOf(false) }

    val hasPlan = viewModel.hasUnlimitedPlan()
    val memberBadgeText = when {
        viewModel.isAdmin -> "Zarb-AI Owner · Admin"
        settings.isTrialActive -> "Zarb-AI · MAKI V2 Free For Now"
        settings.planStatus == "pro" && !settings.planCancelled -> "Zarb-AI · Active"
        else -> "Zarb-AI Free · ${settings.sentencesUsedToday} / $FREE_DAILY_SENTENCE_LIMIT sentences"
    }
    val usageSummaryText = when {
        viewModel.isAdmin -> "Owner access · Unlimited sentences (∞)"
        hasPlan -> "MAKI V2 unlocked (free for now) · Paid tiers in development"
        else -> "${settings.sentencesUsedToday} / $FREE_DAILY_SENTENCE_LIMIT daily sentences · Resets 12:00 AM"
    }
    val usageTileValue = if (hasPlan) "∞" else "${settings.sentencesUsedToday}/$FREE_DAILY_SENTENCE_LIMIT"

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.kickedEvents.collect { reason ->
            snackbarHostState.showSnackbar(reason)
            signOutGoogle(
                credentialManager = credentialManager,
                scope = scope,
                onBeforeSignOut = { viewModel.prepareForSignOut() },
            )
        }
    }

    LaunchedEffect(wakeEvent?.first) {
        if (wakeEvent != null) {
            viewModel.handleWakeLaunch(wakeEvent.second)
            onWakeEventConsumed()
        }
    }

    var lastHandledWakeAt by remember { mutableStateOf(wakeWordState.lastTriggeredAt) }
    LaunchedEffect(wakeWordState.lastTriggeredAt) {
        if (wakeWordState.lastTriggeredAt > lastHandledWakeAt) {
            lastHandledWakeAt = wakeWordState.lastTriggeredAt
            viewModel.handleWakeLaunch(WakeWordHolder.consumePendingPrompt())
        }
    }

    val syncedAccount = (cloudAccountState as? com.example.ui.viewmodel.CloudAccountUiState.Success)?.account
    // Gate banned non-admin users behind a clear full-screen notice
    if (!viewModel.isAdmin && syncedAccount?.isBanned == true) {
        NexisTheme {
            BannedAccountScreen(
                reason = syncedAccount.moderationReason,
                email = signedInEmail ?: syncedAccount.email,
                onSignOut = {
                    signOutGoogle(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeSignOut = { viewModel.prepareForSignOut() },
                    )
                },
            )
        }
        return
    }

    // Handle system Back on secondary screens to return gracefully
    BackHandler(enabled = destination != NexisDestination.CHAT) {
        if (destination == NexisDestination.ADMIN || destination == NexisDestination.SETTINGS) {
            viewModel.navigateTo(NexisDestination.PROFILE)
        } else {
            viewModel.navigateTo(NexisDestination.CHAT)
        }
    }

    val effectivePerf = remember(settings.autoOptimizeLowEnd, viewModel.performanceProfile) {
        if (settings.autoOptimizeLowEnd) {
            viewModel.performanceProfile
        } else {
            DevicePerformanceProfile(
                tier = PerformanceTier.HIGH_END,
                deviceClass = viewModel.performanceProfile.deviceClass,
                totalRamMb = viewModel.performanceProfile.totalRamMb,
                cpuCores = viewModel.performanceProfile.cpuCores,
                isLowRamFlag = viewModel.performanceProfile.isLowRamFlag,
                flameLayerCount = 14,
                sparkCount = 12,
                ambientMoteCount = 12,
                surfaceDetailCount = 18,
            )
        }
    }

    val visualState = remember(
        settings.orbStyleId,
        settings.backdropThemeId,
        settings.vfxPresetId,
        settings.customCupColorArgb,
        settings.customTopColorArgb,
        settings.desktopWindowMode,
    ) {
        LunarVisualState(
            orbStyle = settings.orbStyle,
            backdropTheme = settings.backdropTheme,
            vfxPreset = settings.vfxPreset,
            customCupColorArgb = settings.customCupColorArgb,
            customTopColorArgb = settings.customTopColorArgb,
            desktopWindowMode = settings.desktopWindowMode,
        )
    }

    CompositionLocalProvider(LocalDevicePerformance provides effectivePerf) {
    NexisTheme(
        fontScale = settings.fontScale,
        highContrastBorders = settings.highContrastBorders,
        glowIntensity = settings.glowIntensity,
        reducedMotion = settings.reducedMotion,
        visualState = visualState,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isHalfWindow) NexisObsidian else NexisBlack),
            contentAlignment = Alignment.Center,
        ) {
            val showDesktopChrome = maxWidth >= 700.dp || settings.desktopWindowMode
            val useRail = maxWidth >= 840.dp || (settings.desktopWindowMode && maxWidth >= 560.dp)
            val windowWidthFraction by animateFloatAsState(
                targetValue = if (showDesktopChrome && isHalfWindow) 0.84f else 1f,
                animationSpec = tween(durationMillis = if (settings.reducedMotion) 0 else 220),
                label = "desktopWidth",
            )
            val windowHeightFraction by animateFloatAsState(
                targetValue = if (showDesktopChrome && isHalfWindow) 0.88f else 1f,
                animationSpec = tween(durationMillis = if (settings.reducedMotion) 0 else 220),
                label = "desktopHeight",
            )
            val windowCorner = if (showDesktopChrome && isHalfWindow) 18.dp else 0.dp
            val accentColor = settings.effectiveTopColor

            val windowModifier = if (showDesktopChrome && isHalfWindow) {
                Modifier
                    .fillMaxWidth(windowWidthFraction)
                    .fillMaxHeight(windowHeightFraction)
                    .shadow(24.dp, RoundedCornerShape(windowCorner))
                    .clip(RoundedCornerShape(windowCorner))
                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(windowCorner))
                    .background(NexisBlack)
            } else {
                Modifier
                    .fillMaxSize()
                    .background(NexisBlack)
            }

            Column(modifier = windowModifier) {
                if (showDesktopChrome) {
                    DesktopWindowChromeBar(
                        isHalfWindow = isHalfWindow,
                        accentColor = accentColor,
                        deviceClassLabel = viewModel.performanceProfile.deviceClass.label,
                        onCloseClick = { showDesktopExitDialog = true },
                        onMinimizeClick = {
                            val moved = activity?.moveTaskToBack(true) ?: false
                            if (!moved) {
                                viewModel.notifyMessage("Minimize isn't supported in this preview window")
                            }
                        },
                        onToggleHalfWindow = {
                            isHalfWindow = !isHalfWindow
                            viewModel.notifyMessage(
                                if (isHalfWindow) "Window resized to compact split mode" else "Window expanded to full screen"
                            )
                        },
                        modifier = if (isHalfWindow) Modifier else Modifier.statusBarsPadding(),
                    )
                }

                Scaffold(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    containerColor = NexisBlack,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) { data ->
                            Snackbar(
                                containerColor = NexisCharcoal,
                                contentColor = NexisTextPrimary,
                                actionColor = accentColor,
                                shape = RoundedCornerShape(16.dp),
                                snackbarData = data,
                            )
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .then(if (showDesktopChrome) Modifier else Modifier.statusBarsPadding())
                            .imePadding(),
                    ) {
                        if (useRail) {
                            NavigationRail(
                            containerColor = NexisObsidian,
                            header = {
                                Box(modifier = Modifier.padding(vertical = 12.dp)) {
                                    NexisBrandMark(size = 30.dp)
                                }
                            },
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            NavTabs.forEach { tab ->
                                val selected = tab.destination == destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(tab.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                            contentDescription = tab.destination.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.destination.label,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = NexisOrangeBright,
                                        selectedTextColor = NexisOrangeBright,
                                        unselectedIconColor = NexisTextMuted,
                                        unselectedTextColor = NexisTextMuted,
                                        indicatorColor = NexisOrangeContainer,
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.destination.route}"),
                                )
                            }
                        }
                        VerticalDivider(color = NexisCharcoal, thickness = 1.dp)
                    }

                    Crossfade(
                        targetState = destination,
                        animationSpec = tween(durationMillis = if (settings.reducedMotion) 0 else 120),
                        label = "nexisDestination",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) { current ->
                        when (current) {
                            NexisDestination.CHAT -> ChatScreen(
                                settings = settings,
                                conversations = conversations,
                                activeConversationId = activeConversationId,
                                messages = messages,
                                composerText = composerText,
                                attachedMedia = attachedMedia,
                                voiceNoteRecording = voiceNoteRecording,
                                generationState = generationState,
                                dictationActive = dictationActive,
                                isFlashlightOn = isFlashlightOn,
                                installedApps = installedApps,
                                permissionsStatus = permissionsStatus,
                                lastActionResult = lastActionResult,
                                userPhotoUrl = googlePhotoUrl ?: syncedAccount?.photoUrl,
                                isGuest = isGuest,
                                hasUnlimitedPlan = hasPlan,
                                onStartFreeTrial = viewModel::startFreeTrialAndSelectMakiV2,
                                onOpenTutorial = viewModel::openTutorial,
                                onComposerTextChange = viewModel::updateComposerText,
                                onAttachMedia = viewModel::setAttachedMedia,
                                onStartVoiceNote = viewModel::startVoiceNoteRecording,
                                onStopVoiceNote = viewModel::stopAndAttachVoiceNote,
                                onCancelVoiceNote = viewModel::cancelVoiceNoteRecording,
                                onSendMessage = viewModel::sendChatMessage,
                                onStopGeneration = viewModel::cancelGeneration,
                                onRegenerateLast = viewModel::regenerateLastReply,
                                onToggleDictation = viewModel::toggleChatDictation,
                                onSpeakMessage = viewModel::speakMessage,
                                onSelectModel = viewModel::selectModel,
                                onExecuteCommand = { viewModel.executePhoneCommand(it, logInChat = true) },
                                onRefreshPermissions = viewModel::refreshPermissionsStatus,
                                onOpenPermissionSetting = viewModel::openPermissionSetting,
                                onLaunchApp = viewModel::launchInstalledApp,
                                onDismissActionResult = viewModel::dismissLastActionResult,
                                onNewChat = viewModel::startNewChat,
                                onOpenConversation = viewModel::openConversation,
                                onDeleteConversation = viewModel::deleteConversation,
                                onOpenVoiceMode = { viewModel.navigateTo(NexisDestination.VOICE) },
                                onOpenProfile = { viewModel.navigateTo(NexisDestination.PROFILE) },
                                onOpenCodeStudio = { viewModel.navigateTo(NexisDestination.CODE) },
                                onOpenConverter = { viewModel.navigateTo(NexisDestination.CONVERT) },
                                onOpenSettings = { viewModel.navigateTo(NexisDestination.SETTINGS) },
                                onGenerateImage = viewModel::generateAiImage,
                                onSaveGeneratedImage = viewModel::saveGeneratedImageToGallery,
                                onEditGeneratedImage = viewModel::attachGeneratedImageForEditing,
                                onDismissError = viewModel::dismissError,
                                onNotify = viewModel::notifyMessage,
                            )

                            NexisDestination.VOICE -> VoiceScreen(
                                settings = settings,
                                voiceState = voiceState,
                                screenShareState = screenShareState,
                                wakeWordState = wakeWordState,
                                gameCoachEnabled = gameCoachEnabled,
                                gameCoachIntervalSeconds = gameCoachIntervalSeconds,
                                isFlashlightOn = isFlashlightOn,
                                installedApps = installedApps,
                                permissionsStatus = permissionsStatus,
                                onToggleMic = viewModel::toggleVoiceListening,
                                onSubmitTextPrompt = viewModel::submitVoicePrompt,
                                onReplayLast = viewModel::replayLastVoiceResponse,
                                onStopAll = viewModel::stopSpeaking,
                                onToggleAutoSpeak = viewModel::setAutoSpeak,
                                onStartScreenShare = viewModel::startScreenShare,
                                onStopScreenShare = viewModel::stopScreenShare,
                                onToggleGameCoach = viewModel::toggleGameCoach,
                                onSetGameCoachInterval = viewModel::setGameCoachInterval,
                                onStartWakeWord = viewModel::startWakeWord,
                                onStopWakeWord = viewModel::stopWakeWord,
                                onAnalyzeScreen = viewModel::analyzeCurrentScreen,
                                onExecuteCommand = { viewModel.executePhoneCommand(it, logInChat = true) },
                                onRefreshPermissions = viewModel::refreshPermissionsStatus,
                                onOpenPermissionSetting = viewModel::openPermissionSetting,
                                onLaunchApp = viewModel::launchInstalledApp,
                                onOpenChat = { viewModel.navigateTo(NexisDestination.CHAT) },
                                onOpenProfile = { viewModel.navigateTo(NexisDestination.PROFILE) },
                                onOpenCodeStudio = { viewModel.navigateTo(NexisDestination.CODE) },
                                onOpenConverter = { viewModel.navigateTo(NexisDestination.CONVERT) },
                                onOpenSettings = { viewModel.navigateTo(NexisDestination.SETTINGS) },
                                onNotify = viewModel::notifyMessage,
                            )

                            NexisDestination.CODE -> CodeStudioScreen(
                                outputText = codeOutput,
                                isRunning = isCodeRunning,
                                errorText = codeError,
                                onRunCodePrompt = viewModel::runCodeStudio,
                                onStop = viewModel::stopCodeStudio,
                                onClearOutput = viewModel::clearCodeOutput,
                                onSendToChat = { snippet ->
                                    viewModel.askLunarFromTool("Help me expand or improve this code:\n\n$snippet")
                                },
                                onNotify = viewModel::notifyMessage,
                                onBack = { viewModel.navigateTo(NexisDestination.CHAT) },
                                modifier = Modifier.navigationBarsPadding(),
                            )

                            NexisDestination.CONVERT -> MoneyConverterScreen(
                                onAskLunar = viewModel::askLunarFromTool,
                                onBack = { viewModel.navigateTo(NexisDestination.CHAT) },
                                modifier = Modifier.navigationBarsPadding(),
                            )

                            NexisDestination.PROFILE -> ProfileScreen(
                                settings = settings,
                                stats = stats,
                                cloudAccountState = cloudAccountState,
                                signedInEmail = signedInEmail,
                                googlePhotoUrl = googlePhotoUrl,
                                isAdmin = viewModel.isAdmin,
                                memberBadgeText = memberBadgeText,
                                usageSummaryText = usageSummaryText,
                                usageTileValue = usageTileValue,
                                feedbackEntries = feedbackEntries,
                                exportSummary = exportSummary,
                                isExporting = isExporting,
                                onUpdateProfile = viewModel::updateProfile,
                                onOpenAdminConsole = { viewModel.navigateTo(NexisDestination.ADMIN) },
                                onBack = { viewModel.navigateTo(NexisDestination.CHAT) },
                                onOpenSettings = { viewModel.navigateTo(NexisDestination.SETTINGS) },
                                onConnectGoogle = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = { viewModel.notifyMessage("Google Cloud Sync connected") },
                                        onAuthError = { msg -> viewModel.notifyMessage(msg) },
                                        scope = scope,
                                    )
                                },
                                onSignOut = {
                                    signOutGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = { viewModel.prepareForSignOut() },
                                    )
                                },
                                onToggleSafeGuardrails = viewModel::setSafeGuardrails,
                                onToggleSaveHistory = viewModel::setSaveChatHistory,
                                onToggleVoicePrivacy = viewModel::setOnDeviceVoicePrivacy,
                                onSetFontScale = viewModel::setFontScale,
                                onToggleHighContrast = viewModel::setHighContrastBorders,
                                onToggleReducedMotion = viewModel::setReducedMotion,
                                onStartFreeTrial = viewModel::startFreeTrial,
                                onSubscribeProPlan = viewModel::subscribeProPlan,
                                onCancelPlan = viewModel::cancelSubscription,
                                onSubmitFeedback = viewModel::submitFeedback,
                                onClearAllConversations = viewModel::clearAllConversations,
                                onGenerateExport = viewModel::generateDataExport,
                                onClearExportPreview = viewModel::clearExportPreview,
                                onNotify = viewModel::notifyMessage,
                            )

                            NexisDestination.ADMIN -> {
                                if (viewModel.isAdmin) {
                                    AdminConsoleScreen(
                                        users = adminUsers,
                                        globalConfig = globalConfig,
                                        adminLogs = adminLogs,
                                        isLoadingUsers = adminUsersLoading,
                                        isBusy = adminBusy,
                                        commandOutput = adminCommandOutput,
                                        onBack = { viewModel.navigateTo(NexisDestination.PROFILE) },
                                        onRunCommand = viewModel::executeAdminCommand,
                                        onBanUser = { user, reason -> viewModel.banUser(user, reason) },
                                        onUnbanUser = { user -> viewModel.unbanUser(user) },
                                        onKickUser = { user, reason -> viewModel.kickUser(user, reason) },
                                        onSetUserLimited = { user, limit -> viewModel.setUserLimited(user, limit) },
                                        onSetUserUnlimited = { user -> viewModel.setUserUnlimited(user) },
                                        onResetUserUsage = { user -> viewModel.resetUserUsage(user) },
                                        onGiveAllUnlimited = { viewModel.giveAllUnlimited() },
                                        onGiveAllLimited = { limit -> viewModel.giveAllLimited(limit) },
                                        onResetAllUsage = { viewModel.resetAllUsage() },
                                        onClearCommandOutput = viewModel::clearAdminCommandOutput,
                                        modifier = Modifier.navigationBarsPadding(),
                                    )
                                } else {
                                    LaunchedEffect(Unit) {
                                        viewModel.navigateTo(NexisDestination.CHAT)
                                    }
                                }
                            }

                            NexisDestination.SETTINGS -> SettingsScreen(
                                settings = settings,
                                wakeWordState = wakeWordState,
                                performanceProfile = viewModel.performanceProfile,
                                healthReport = healthReport,
                                signedInEmail = signedInEmail,
                                signedInDisplayName = signedInDisplayName,
                                hasUnlimitedPlan = hasPlan,
                                onSelectModel = viewModel::selectModel,
                                onSelectResponseStyle = viewModel::selectResponseStyle,
                                onToggleStreaming = viewModel::setStreamingEnabled,
                                onToggleSafeGuardrails = viewModel::setSafeGuardrails,
                                onToggleAutoSpeak = viewModel::setAutoSpeak,
                                onSpeechRateChange = viewModel::setSpeechRate,
                                onSpeechPitchChange = viewModel::setSpeechPitch,
                                onToggleLiveTranscript = viewModel::setLiveVoiceTranscript,
                                onGlowIntensityChange = viewModel::setGlowIntensity,
                                onFontScaleChange = viewModel::setFontScale,
                                onToggleReducedMotion = viewModel::setReducedMotion,
                                onToggleAutoOptimize = viewModel::setAutoOptimizeLowEnd,
                                onToggleHighContrast = viewModel::setHighContrastBorders,
                                onSelectOrbStyle = viewModel::setOrbStyle,
                                onSelectCupColor = viewModel::setCustomCupColor,
                                onSelectTopColor = viewModel::setCustomTopColor,
                                onSelectBackdropTheme = viewModel::setBackdropTheme,
                                onSelectVfxPreset = viewModel::setVfxPreset,
                                onSelectVoiceProfile = viewModel::setVoiceProfile,
                                onPreviewVoiceProfile = viewModel::previewVoiceProfile,
                                onToggleDesktopWindowMode = viewModel::setDesktopWindowMode,
                                onStartWakeWord = viewModel::startWakeWord,
                                onStopWakeWord = viewModel::stopWakeWord,
                                onRunHealthCheck = viewModel::runHealthCheck,
                                onResetStuckServices = viewModel::resetStuckServices,
                                onClearHistory = viewModel::clearAllConversations,
                                onResetPreferences = viewModel::resetPreferences,
                                onSignInGoogle = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = { viewModel.notifyMessage("Signed in with Google") },
                                        onAuthError = { msg -> viewModel.notifyMessage(msg) },
                                        scope = scope,
                                    )
                                },
                                onSignOutGoogle = {
                                    signOutGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = { viewModel.prepareForSignOut() },
                                    )
                                },
                                onOpenTutorial = viewModel::openTutorial,
                                onOpenProfile = { viewModel.navigateTo(NexisDestination.PROFILE) },
                                onBack = { viewModel.navigateTo(NexisDestination.CHAT) },
                                modifier = Modifier.navigationBarsPadding(),
                            )
                        }
                    }
                }
                }
            }

            val isListeningAny = wakeWordState.isActive ||
                voiceState.phase == VoicePhase.LISTENING ||
                dictationActive
            val isHearingSpeechNow = wakeWordState.isHearingSpeech ||
                wakeWordState.rmsLevel > 0.24f ||
                (voiceState.phase == VoicePhase.LISTENING && voiceState.amplitude > 0.18f) ||
                dictationActive

            AnimatedVisibility(
                visible = isListeningAny,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 12.dp),
            ) {
                CornerListeningMuffinOverlay(
                    muffinType = settings.orbStyle,
                    cupColor = settings.effectiveCupColor,
                    topColor = settings.effectiveTopColor,
                    isHearingSpeech = isHearingSpeechNow,
                    speechEnergy = maxOf(wakeWordState.rmsLevel, voiceState.amplitude),
                    tiltEnabled = !settings.reducedMotion,
                    onClick = { viewModel.navigateTo(NexisDestination.VOICE) },
                )
            }

            if (showTutorialDialog) {
                FeatureTutorialDialog(
                    onDismiss = { viewModel.dismissTutorial() },
                    onOpenSettingsSignIn = { viewModel.navigateTo(NexisDestination.SETTINGS) },
                )
            }

            if (showDesktopExitDialog) {
                AlertDialog(
                    onDismissRequest = { showDesktopExitDialog = false },
                    containerColor = NexisCharcoal,
                    shape = RoundedCornerShape(24.dp),
                    title = { Text("Close Zarb-AI?", color = NexisTextPrimary) },
                    text = {
                        Text(
                            text = if (settings.desktopWindowMode) {
                                "You can exit Desktop Window Mode to return to mobile layout, or close the app."
                            } else {
                                "Do you want to close Zarb-AI?"
                            },
                            color = NexisTextSecondary,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDesktopExitDialog = false
                                activity?.finish()
                            },
                            modifier = Modifier.testTag("desktop_confirm_exit_button"),
                        ) {
                            Text("Exit App", color = NexisError)
                        }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (settings.desktopWindowMode) {
                                TextButton(
                                    onClick = {
                                        showDesktopExitDialog = false
                                        isHalfWindow = false
                                        viewModel.setDesktopWindowMode(false)
                                    },
                                    modifier = Modifier.testTag("desktop_exit_mode_button"),
                                ) {
                                    Text("Mobile Mode", color = NexisOrangeBright)
                                }
                            }
                            TextButton(onClick = { showDesktopExitDialog = false }) {
                                Text("Cancel", color = NexisTextSecondary)
                            }
                        }
                    },
                )
            }
        }
    }
    }
}

@Composable
private fun CornerListeningMuffinOverlay(
    muffinType: LunarOrbStyle,
    cupColor: Color,
    topColor: Color,
    isHearingSpeech: Boolean,
    speechEnergy: Float,
    tiltEnabled: Boolean,
    onClick: () -> Unit,
) {
    val tilt by rememberDeviceGravityTilt(enabled = tiltEnabled)
    val durationMs = if (isHearingSpeech) 115 else 1080
    val shakeTransition = rememberInfiniteTransition(label = "cornerListeningShake")
    val shakeWave by shakeTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cornerShakeWave",
    )

    val shakeAngle = if (isHearingSpeech) {
        shakeWave * (11f + speechEnergy.coerceIn(0f, 1f) * 6f)
    } else {
        shakeWave * 4.5f
    }
    val offsetX = if (isHearingSpeech) (shakeWave * 3.2f).toInt() else (shakeWave * 1.1f).toInt()
    val offsetY = if (isHearingSpeech) (-kotlin.math.abs(shakeWave) * 3.5f).toInt() else 0

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = NexisCosmosNight.copy(alpha = 0.90f),
        border = BorderStroke(
            width = if (isHearingSpeech) 2.dp else 1.25.dp,
            color = if (isHearingSpeech) topColor else topColor.copy(alpha = 0.55f),
        ),
        shadowElevation = if (isHearingSpeech) 10.dp else 4.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(54.dp)
            .offset { IntOffset(offsetX, offsetY) }
            .semantics {
                contentDescription = if (isHearingSpeech) {
                    "Zarb-AI hearing you speak — tap for Voice Mode"
                } else {
                    "Zarb-AI listening for Hey Zarb — tap for Voice Mode"
                }
            }
            .testTag("corner_listening_muffin"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            ZarbSpaceSantaLogo(
                size = 40.dp,
                glowEnergy = if (isHearingSpeech) 0.9f else 0.3f,
                tiltDegrees = tilt.tiltAngleDeg + shakeAngle,
                modifier = Modifier.graphicsLayer {
                    val s = if (isHearingSpeech) 1.07f else 1f
                    scaleX = s
                    scaleY = s
                },
            )
        }
    }
}

@Composable
private fun DesktopWindowChromeBar(
    isHalfWindow: Boolean,
    accentColor: Color,
    deviceClassLabel: String,
    onCloseClick: () -> Unit,
    onMinimizeClick: () -> Unit,
    onToggleHalfWindow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NexisObsidian),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // macOS-style window controls: Red (Exit), Dark Orange (Minimize), Green (Close / Window Toggle)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                TrafficLightDot(
                    color = Color(0xFFFF5F57),
                    symbol = "×",
                    description = "Exit Zarb-AI",
                    tag = "desktop_close_button",
                    onClick = onCloseClick,
                )
                TrafficLightDot(
                    color = Color(0xFFE65100),
                    symbol = "−",
                    description = "Minimize Zarb-AI window",
                    tag = "desktop_minimize_button",
                    onClick = onMinimizeClick,
                )
                TrafficLightDot(
                    color = Color(0xFF28C840),
                    symbol = if (isHalfWindow) "⤢" else "×",
                    description = if (isHalfWindow) "Maximize Zarb-AI window" else "Close split / compact window",
                    tag = "desktop_half_toggle_button",
                    onClick = onToggleHalfWindow,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NexisBrandMark(size = 18.dp)
                Text(
                    text = "Zarb-AI · Desktop",
                    style = MaterialTheme.typography.labelLarge,
                    color = NexisTextPrimary,
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
            ) {
                Text(
                    text = if (isHalfWindow) "Split" else deviceClassLabel.substringBefore(" /"),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        HorizontalDivider(color = NexisBorderSubtle, thickness = 1.dp)
    }
}

@Composable
private fun TrafficLightDot(
    color: Color,
    symbol: String,
    description: String,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(color)
                .border(0.8.dp, Color.Black.copy(alpha = 0.28f), CircleShape),
        ) {
            Text(
                text = symbol,
                color = Color.Black.copy(alpha = 0.65f),
                fontSize = 10.sp,
                lineHeight = 10.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FirebaseSetupNoticeScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexisBlack)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = NexisCharcoal,
            border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("firebase_setup_notice"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = "Missing Firebase config",
                    tint = NexisOrangeBright,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = "Zarb-AI Setup Needed",
                    style = MaterialTheme.typography.headlineSmall,
                    color = NexisTextPrimary,
                )
                Text(
                    text = "This APK was built without app/google-services.json, so Firebase and Google Sign-In are turned off.\n\nIn GitHub, open Settings → Secrets and variables → Actions, add a secret named GOOGLE_SERVICES_JSON containing your app/google-services.json file, push or re-run the workflow, and install the new ZarbAI-Finished.apk.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexisTextSecondary,
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
