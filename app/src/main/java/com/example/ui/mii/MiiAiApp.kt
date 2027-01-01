package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.cloud.AdminCommandParser
import com.example.data.cloud.ParsedAdminCommand
import com.example.data.cloud.UserAccount
import com.example.data.cloud.UserAccountRepository
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.isLunarAdminUser
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.cloud.signOutGoogle
import com.example.ui.mii.GUEST_FREE_MESSAGE_LIMIT
import com.example.ui.mii.MiiAiTheme
import com.example.ui.mii.MiiChatScreen
import com.example.ui.mii.MiiCodeStudioScreen
import com.example.ui.mii.MiiGuestSignInWall
import com.example.ui.mii.MiiLoadingScreen
import com.example.ui.mii.MiiMusicStudioScreen
import com.example.ui.mii.MiiProfileCreatorScreen
import com.example.ui.mii.MiiScreen
import com.example.ui.mii.MiiSettingsScreen
import com.example.ui.mii.MiiViewModel
import com.example.ui.mii.MiiVoiceScreen
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.BannedAccountScreen
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun MiiAiApp(
    viewModel: MiiViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val accountRepo = remember(context, firebaseReady) {
        if (firebaseReady) runCatching { UserAccountRepository(context) }.getOrNull() else null
    }

    // Real black startup loading screen with spinning transparent Mii logo and live progress
    var isBooting by remember { mutableStateOf(true) }
    var bootProgress by remember { mutableFloatStateOf(0.12f) }
    var bootStatus by remember { mutableStateOf("Starting MAKI V2...") }

    LaunchedEffect(Unit) {
        bootProgress = 0.25f
        bootStatus = "Loading Mii AI & LUNAR core..."
        delay(220)
        bootProgress = 0.52f
        bootStatus = "Opening local conversation history..."
        runCatching { viewModel.conversations.first() }
        delay(220)
        bootProgress = 0.78f
        bootStatus = "Checking Google account session..."
        delay(220)
        bootProgress = 0.94f
        bootStatus = "Preparing voice, web & screen engine..."
        delay(220)
        bootProgress = 1.0f
        bootStatus = "Ready!"
        delay(180)
        isBooting = false
    }

    val currentUser by (if (firebaseReady) Firebase.auth.authStateFlow() else flowOf(null))
        .collectAsStateWithLifecycle(initialValue = if (firebaseReady) Firebase.auth.currentUser else null)
    val isOwnerAdmin = isLunarAdminUser(currentUser)

    val account by remember(currentUser?.uid, accountRepo) {
        val uid = currentUser?.uid
        if (uid != null && accountRepo != null) accountRepo.observeAccount(uid) else flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)

    var authError by remember { mutableStateOf<String?>(null) }
    var isSigningIn by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser?.uid, currentUser?.displayName, currentUser?.email, isOwnerAdmin) {
        val user = currentUser
        viewModel.setAccountIdentity(
            isSignedIn = user != null,
            displayName = user?.displayName.orEmpty(),
            email = user?.email.orEmpty(),
            isOwnerAdmin = isOwnerAdmin,
        )
        if (user != null && accountRepo != null) {
            val baseHandle = user.email?.substringBefore("@")?.replace(Regex("[^a-zA-Z0-9_.]"), "")?.ifBlank { "user" } ?: "user"
            runCatching {
                accountRepo.syncOnGoogleSignIn(
                    user = user,
                    fallbackDisplayName = user.displayName ?: "Mii AI User",
                    fallbackHandle = "@$baseHandle",
                    fallbackBio = "Chatting with Mii AI",
                )
            }
        }
    }

    LaunchedEffect(accountRepo, isOwnerAdmin) {
        if (isOwnerAdmin && accountRepo != null) {
            viewModel.setOwnerCommandHandler { raw ->
                val snapshotUsers = runCatching { accountRepo.observeAllUsers().first() }.getOrDefault(emptyList())
                executeOwnerCommand(raw, snapshotUsers, accountRepo)
            }
        } else {
            viewModel.setOwnerCommandHandler(null)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val screenShareState by viewModel.screenShareState.collectAsStateWithLifecycle()
    val beatState by viewModel.beatState.collectAsStateWithLifecycle()

    val triggerGoogleSignIn: () -> Unit = {
        authError = null
        isSigningIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isSigningIn = false
                authError = null
                viewModel.dismissSignInGate()
            },
            onAuthError = { err ->
                isSigningIn = false
                authError = err
            },
            onAuthCancelled = {
                isSigningIn = false
            },
            scope = scope,
        )
    }

    MiiAiTheme {
        if (isBooting) {
            MiiLoadingScreen(
                progress = bootProgress,
                statusLabel = bootStatus,
            )
            return@MiiAiTheme
        }

        if (account?.isBanned == true && !isOwnerAdmin) {
            BannedAccountScreen(
                email = currentUser?.email,
                reason = account?.moderationReason.orEmpty(),
                onSignOut = { signOutGoogle(credentialManager, scope) },
            )
            return@MiiAiTheme
        }

        when (uiState.currentScreen) {
            MiiScreen.CHAT -> MiiChatScreen(
                uiState = uiState,
                conversations = conversations,
                messages = messages,
                isOwnerAdmin = isOwnerAdmin,
                userEmail = currentUser?.email,
                onSend = viewModel::sendChatMessage,
                onStop = viewModel::stopGeneration,
                onNewChat = viewModel::startNewChat,
                onSelectConversation = viewModel::selectConversation,
                onDeleteConversation = viewModel::deleteConversation,
                onRenameConversation = viewModel::renameConversation,
                onSearchHistory = viewModel::updateHistorySearch,
                onSelectEngine = viewModel::updateEngine,
                onAttach = viewModel::setPendingAttachment,
                onToggleWebSearch = viewModel::toggleWebSearch,
                onToggleImageGen = viewModel::toggleImageGenMode,
                onSelectAspect = viewModel::setImageAspect,
                onSpeakMessage = viewModel::speakMessage,
                onRegenerateMessage = viewModel::regenerateLastResponse,
                onFeedback = viewModel::setMessageFeedback,
                onSaveGeneratedImage = viewModel::saveGeneratedImageToGallery,
                onNavigate = viewModel::navigateTo,
                onDismissNotice = viewModel::dismissNotice,
                onOpenSignInGate = viewModel::openSignInGate,
            )

            MiiScreen.VOICE -> MiiVoiceScreen(
                voiceState = voiceState,
                screenShareState = screenShareState,
                autoMicEnabled = uiState.settings.autoMic,
                onToggleAutoMic = viewModel::updateAutoMic,
                autoScreenCommentEnabled = uiState.settings.autoScreenComment,
                screenCommentIntervalSeconds = uiState.settings.screenCommentIntervalSeconds,
                onToggleAutoScreenComment = viewModel::updateAutoScreenComment,
                onSelectScreenCommentInterval = viewModel::updateScreenCommentInterval,
                onBack = viewModel::navigateBackToChat,
                onStartListening = viewModel::startVoiceListening,
                onPauseMicForSystemDialog = viewModel::pauseVoiceForSystemDialog,
                onStopAll = viewModel::stopVoiceAll,
                onCommentOnScreen = viewModel::commentOnLiveScreen,
                onAskAboutScreen = { q ->
                    viewModel.sendVoicePrompt(q, includeLiveScreen = true)
                },
            )

            MiiScreen.MUSIC_STUDIO -> MiiMusicStudioScreen(
                beatState = beatState,
                resultText = uiState.musicPromptResult,
                isRunning = uiState.isMusicRunning,
                errorText = uiState.musicError,
                onBack = viewModel::navigateBackToChat,
                onSelectPreset = viewModel.beatEngine::loadPreset,
                onBpmChange = viewModel.beatEngine::setBpm,
                onSwingChange = viewModel.beatEngine::setSwing,
                onToggleStep = viewModel.beatEngine::toggleStep,
                onTogglePlay = viewModel.beatEngine::togglePlay,
                onRandomize = viewModel.beatEngine::randomizeGroove,
                onClearGrid = viewModel.beatEngine::clearPattern,
                onRunMusicTask = viewModel::runMusicStudioTask,
                onSpeakOutput = { text -> viewModel.speakMessage(-99L, text) },
            )

            MiiScreen.CODE_STUDIO -> MiiCodeStudioScreen(
                uiState = uiState,
                onBack = viewModel::navigateBackToChat,
                onRunTask = viewModel::runCodeStudioTask,
            )

            MiiScreen.SETTINGS -> MiiSettingsScreen(
                settings = uiState.settings,
                onBack = viewModel::navigateBackToChat,
                onSelectEngine = viewModel::updateEngine,
                onAutoSpeakChange = viewModel::updateAutoSpeak,
                onSpeechRateChange = viewModel::updateSpeechRate,
                onSpeechPitchChange = viewModel::updateSpeechPitch,
                onSmoothTypingChange = viewModel::updateSmoothTyping,
                onClearHistory = viewModel::clearAllHistory,
            )

            MiiScreen.PROFILE -> MiiProfileCreatorScreen(
                isSignedIn = currentUser != null,
                displayName = currentUser?.displayName,
                email = currentUser?.email,
                isOwnerAdmin = isOwnerAdmin,
                authStatusError = authError,
                onBack = viewModel::navigateBackToChat,
                onSignInClick = triggerGoogleSignIn,
                onSignOutClick = { signOutGoogle(credentialManager, scope) },
                onOpenAdmin = { if (isOwnerAdmin) viewModel.navigateTo(MiiScreen.ADMIN) },
            )

            MiiScreen.ADMIN -> {
                BackHandler(onBack = viewModel::navigateBackToChat)
                if (isOwnerAdmin && accountRepo != null) {
                    val users by accountRepo.observeAllUsers().collectAsStateWithLifecycle(initialValue = emptyList())
                    val globalCfg by accountRepo.observeGlobalConfig().collectAsStateWithLifecycle(initialValue = null)
                    val logs by accountRepo.observeAdminLogs().collectAsStateWithLifecycle(initialValue = emptyList())
                    var isBusy by remember { mutableStateOf(false) }
                    var cmdOutput by remember { mutableStateOf<String?>(null) }

                    AdminConsoleScreen(
                        users = users,
                        globalConfig = globalCfg,
                        adminLogs = logs,
                        isLoadingUsers = false,
                        isBusy = isBusy,
                        commandOutput = cmdOutput,
                        onBack = viewModel::navigateBackToChat,
                        onRunCommand = { raw ->
                            scope.launch {
                                isBusy = true
                                cmdOutput = executeOwnerCommand(raw, users, accountRepo)
                                isBusy = false
                            }
                        },
                        onBanUser = { u, r -> scope.launch { accountRepo.setAccountStatus(u, "banned", r) } },
                        onUnbanUser = { u -> scope.launch { accountRepo.setAccountStatus(u, "active", "") } },
                        onKickUser = { u, r -> scope.launch { accountRepo.setAccountStatus(u, "kicked", r) } },
                        onSetUserLimited = { u, l -> scope.launch { accountRepo.setUserUsageTier(u, "limited", l) } },
                        onSetUserUnlimited = { u -> scope.launch { accountRepo.setUserUsageTier(u, "unlimited") } },
                        onResetUserUsage = { u -> scope.launch { accountRepo.resetUserUsage(u) } },
                        onGiveAllUnlimited = { scope.launch { accountRepo.giveAllUsageTier("unlimited") } },
                        onGiveAllLimited = { l -> scope.launch { accountRepo.giveAllUsageTier("limited", l) } },
                        onResetAllUsage = { scope.launch { accountRepo.resetAllUsageToday() } },
                        onClearCommandOutput = { cmdOutput = null },
                    )
                } else {
                    LaunchedEffect(Unit) { viewModel.navigateBackToChat() }
                }
            }
        }

        // Unmissable 10-message Guest -> Google / Gmail Sign-In Gate overlay
        if (uiState.showSignInGate && currentUser == null) {
            MiiGuestSignInWall(
                messagesSent = uiState.guestMessagesSent,
                limit = GUEST_FREE_MESSAGE_LIMIT,
                isSigningIn = isSigningIn,
                errorMessage = authError,
                onGoogleSignIn = triggerGoogleSignIn,
                onDismiss = if (uiState.guestMessagesSent < GUEST_FREE_MESSAGE_LIMIT) viewModel::dismissSignInGate else null,
            )
        }
    }
}

private suspend fun executeOwnerCommand(
    raw: String,
    users: List<UserAccount>,
    repo: UserAccountRepository,
): String {
    return when (val parsed = AdminCommandParser.parse(raw)) {
        is ParsedAdminCommand.Ban -> {
            val u = AdminCommandParser.findUser(users, parsed.target) ?: return "User not found: ${parsed.target}"
            repo.setAccountStatus(u, "banned", parsed.reason).fold(
                onSuccess = { "Banned ${u.email}" },
                onFailure = { "Error: ${it.message}" },
            )
        }
        is ParsedAdminCommand.Unban -> {
            val u = AdminCommandParser.findUser(users, parsed.target) ?: return "User not found: ${parsed.target}"
            repo.setAccountStatus(u, "active", "").fold(
                onSuccess = { "Unbanned ${u.email}" },
                onFailure = { "Error: ${it.message}" },
            )
        }
        is ParsedAdminCommand.Kick -> {
            val u = AdminCommandParser.findUser(users, parsed.target) ?: return "User not found: ${parsed.target}"
            repo.setAccountStatus(u, "kicked", parsed.reason).fold(
                onSuccess = { "Kicked ${u.email}" },
                onFailure = { "Error: ${it.message}" },
            )
        }
        is ParsedAdminCommand.SetLimited -> {
            val u = AdminCommandParser.findUser(users, parsed.target) ?: return "User not found: ${parsed.target}"
            repo.setUserUsageTier(u, "limited", parsed.dailyLimit).fold(
                onSuccess = { "Set daily limit ${parsed.dailyLimit} for ${u.email}" },
                onFailure = { "Error: ${it.message}" },
            )
        }
        is ParsedAdminCommand.SetUnlimited -> {
            val u = AdminCommandParser.findUser(users, parsed.target) ?: return "User not found: ${parsed.target}"
            repo.setUserUsageTier(u, "unlimited").fold(
                onSuccess = { "Set unlimited for ${u.email}" },
                onFailure = { "Error: ${it.message}" },
            )
        }
        is ParsedAdminCommand.GiveAll -> repo.giveAllUsageTier(parsed.tier, parsed.dailyLimit).fold(
            onSuccess = { "Updated $it users to ${parsed.tier}" },
            onFailure = { "Error: ${it.message}" },
        )
        is ParsedAdminCommand.ResetUsage -> {
            if (parsed.target.equals("all", ignoreCase = true)) {
                repo.resetAllUsageToday().fold(
                    onSuccess = { "Reset usage for $it users" },
                    onFailure = { "Error: ${it.message}" },
                )
            } else {
                val u = AdminCommandParser.findUser(users, parsed.target) ?: return "User not found: ${parsed.target}"
                repo.resetUserUsage(u).fold(
                    onSuccess = { "Reset usage for ${u.email}" },
                    onFailure = { "Error: ${it.message}" },
                )
            }
        }
        is ParsedAdminCommand.Help -> AdminCommandParser.helpText
        is ParsedAdminCommand.Invalid -> parsed.message
    }
}
