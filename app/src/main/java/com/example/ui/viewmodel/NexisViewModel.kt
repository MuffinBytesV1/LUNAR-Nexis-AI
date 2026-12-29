package com.example.ui.viewmodel

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ExportSummary
import com.example.data.NexisRepository
import com.example.data.actions.DevicePermissionsStatus
import com.example.data.actions.InstalledAppInfo
import com.example.data.actions.PhoneActionExecutor
import com.example.data.actions.PhoneActionResult
import com.example.data.actions.PhoneCommand
import com.example.data.ai.ChatTurn
import com.example.data.ai.ImageAspectOption
import com.example.data.ai.ImageQualityOption
import com.example.data.ai.NexisAiRepository
import com.example.data.ai.NexisModel
import com.example.data.ai.ResponseStyle
import com.example.data.cloud.AdminCommandParser
import com.example.data.cloud.AdminLog
import com.example.data.cloud.GlobalConfig
import com.example.data.cloud.ParsedAdminCommand
import com.example.data.cloud.UserAccount
import com.example.data.cloud.UserAccountRepository
import com.example.data.cloud.isLunarAdminUser
import com.example.data.local.ConversationEntity
import com.example.data.local.FeedbackEntity
import com.example.data.local.MessageEntity
import com.example.data.local.NexisDatabase
import com.example.data.preferences.FREE_DAILY_SENTENCE_LIMIT
import com.example.data.preferences.GUEST_SIGN_IN_PROMPT_THRESHOLD
import com.example.data.preferences.LunarBackdropTheme
import com.example.data.preferences.LunarOrbStyle
import com.example.data.preferences.LunarVfxPreset
import com.example.data.preferences.LunarVoiceProfile
import com.example.data.preferences.NexisPreferences
import com.example.data.preferences.NexisUserSettings
import com.example.data.screen.ScreenCaptureService
import com.example.data.screen.ScreenShareHolder
import com.example.data.screen.ScreenShareState
import com.example.data.diagnostics.DevicePerformanceProfile
import com.example.data.diagnostics.HealthCheckReport
import com.example.data.diagnostics.LunarCrashGuard
import com.example.data.voice.VoiceController
import com.example.data.voice.VoiceNoteRecorder
import com.example.data.voice.VoiceNoteRecordingState
import com.example.data.voice.VoicePhase
import com.example.data.voice.VoiceUiState
import com.example.data.voice.WakeWordHolder
import com.example.data.voice.WakeWordService
import com.example.data.voice.WakeWordState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "NexisViewModel"
private val STREAMING_ACTION_SUFFIX_REGEX = Regex("\\[\\[(?:ACTION|WEB_IMAGE|WEB_SEARCH):[^\\]]*$")

enum class NexisDestination(val route: String, val label: String) {
    CHAT("chat", "Chat"),
    VOICE("voice", "Voice"),
    CODE("code", "Code"),
    CONVERT("convert", "Convert"),
    SETTINGS("settings", "Settings"),
    PROFILE("profile", "Profile"),
    ADMIN("admin", "Admin"),
}

data class ChatAttachment(
    val uri: String,
    val type: String, // "image", "video", "audio"
    val mimeType: String? = null,
    val label: String = "Image attached",
)

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data object Thinking : GenerationUiState
    data class GeneratingImage(val prompt: String) : GenerationUiState
    data class Streaming(val text: String, val modelLabel: String) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

data class NexisStats(
    val conversationCount: Int = 0,
    val userMessageCount: Int = 0,
    val totalMessageCount: Int = 0,
)

sealed interface CloudAccountUiState {
    data object Loading : CloudAccountUiState
    data class Success(val account: UserAccount?) : CloudAccountUiState
    data class Error(val message: String) : CloudAccountUiState
}

class NexisViewModel @JvmOverloads constructor(
    application: Application,
    private val currentUserId: String = "",
    private val accountRepository: UserAccountRepository = UserAccountRepository(
        FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
    ),
) : AndroidViewModel(application) {

    private val database = NexisDatabase.getInstance(application)
    private val preferences = NexisPreferences(application)
    private val repository = NexisRepository(database.nexisDao(), preferences)
    private val aiRepository = NexisAiRepository(application)
    private val voiceController = VoiceController(application)
    private val voiceNoteRecorder = VoiceNoteRecorder(application)
    private val actionExecutor = PhoneActionExecutor(application)

    private val _currentDestination = MutableStateFlow(NexisDestination.CHAT)
    val currentDestination: StateFlow<NexisDestination> = _currentDestination.asStateFlow()

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    private val _ephemeralMessages = MutableStateFlow<List<MessageEntity>>(emptyList())

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _attachedMedia = MutableStateFlow<ChatAttachment?>(null)
    val attachedMedia: StateFlow<ChatAttachment?> = _attachedMedia.asStateFlow()

    private val _codeOutput = MutableStateFlow("")
    val codeOutput: StateFlow<String> = _codeOutput.asStateFlow()

    private val _isCodeRunning = MutableStateFlow(false)
    val isCodeRunning: StateFlow<Boolean> = _isCodeRunning.asStateFlow()

    private val _codeError = MutableStateFlow<String?>(null)
    val codeError: StateFlow<String?> = _codeError.asStateFlow()

    val voiceNoteRecordingState: StateFlow<VoiceNoteRecordingState> = voiceNoteRecorder.state

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _dictationActive = MutableStateFlow(false)
    val dictationActive: StateFlow<Boolean> = _dictationActive.asStateFlow()

    private val _exportSummary = MutableStateFlow<ExportSummary?>(null)
    val exportSummary: StateFlow<ExportSummary?> = _exportSummary.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _lastActionResult = MutableStateFlow<PhoneActionResult?>(null)
    val lastActionResult: StateFlow<PhoneActionResult?> = _lastActionResult.asStateFlow()

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _permissionsStatus = MutableStateFlow(actionExecutor.getPermissionsStatus())
    val permissionsStatus: StateFlow<DevicePermissionsStatus> = _permissionsStatus.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _kickedEvents = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val kickedEvents: SharedFlow<String> = _kickedEvents.asSharedFlow()

    val isAdmin: Boolean = isLunarAdminUser(Firebase.auth.currentUser)

    private val _adminBusy = MutableStateFlow(false)
    val adminBusy: StateFlow<Boolean> = _adminBusy.asStateFlow()

    private val _adminCommandOutput = MutableStateFlow<String?>(null)
    val adminCommandOutput: StateFlow<String?> = _adminCommandOutput.asStateFlow()

    private val _adminUsersLoading = MutableStateFlow(isAdmin)
    val adminUsersLoading: StateFlow<Boolean> = _adminUsersLoading.asStateFlow()

    val voiceState: StateFlow<VoiceUiState> = voiceController.state
    val screenShareState: StateFlow<ScreenShareState> = ScreenShareHolder.state
    val wakeWordState: StateFlow<WakeWordState> = WakeWordHolder.state

    private val _gameCoachEnabled = MutableStateFlow(false)
    val gameCoachEnabled: StateFlow<Boolean> = _gameCoachEnabled.asStateFlow()

    private val _gameCoachIntervalSeconds = MutableStateFlow(8)
    val gameCoachIntervalSeconds: StateFlow<Int> = _gameCoachIntervalSeconds.asStateFlow()

    val performanceProfile: DevicePerformanceProfile = DevicePerformanceProfile.detect(application)

    private val _healthReport = MutableStateFlow(LunarCrashGuard.runSelfCheck(application))
    val healthReport: StateFlow<HealthCheckReport> = _healthReport.asStateFlow()

    private val _showTutorialDialog = MutableStateFlow(false)
    val showTutorialDialog: StateFlow<Boolean> = _showTutorialDialog.asStateFlow()

    val settings: StateFlow<NexisUserSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NexisUserSettings(),
    )

    val conversations: StateFlow<List<ConversationEntity>> = repository.conversations.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val feedbackEntries: StateFlow<List<FeedbackEntity>> = repository.feedbackEntries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val stats: StateFlow<NexisStats> = combine(
        repository.conversationCount,
        repository.userMessageCount,
        repository.totalMessageCount,
    ) { convos, userMsgs, totalMsgs ->
        NexisStats(
            conversationCount = convos,
            userMessageCount = userMsgs,
            totalMessageCount = totalMsgs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NexisStats(),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<MessageEntity>> = combine(
        _activeConversationId,
        settings,
        _ephemeralMessages,
    ) { convoId, currentSettings, ephemeral ->
        Triple(convoId, currentSettings.saveChatHistory, ephemeral)
    }.flatMapLatest { (convoId, saveHistory, ephemeral) ->
        if (!saveHistory) {
            flowOf(ephemeral)
        } else if (convoId != null) {
            repository.observeMessages(convoId)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val cloudAccountState: StateFlow<CloudAccountUiState> = if (currentUserId.isBlank()) {
        MutableStateFlow(CloudAccountUiState.Success(null))
    } else {
        accountRepository.observeAccount(currentUserId)
            .map<UserAccount?, CloudAccountUiState> { account ->
                CloudAccountUiState.Success(account)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Failed observing cloud account", rootError)
                emit(CloudAccountUiState.Error(rootError.message ?: "Unable to sync Google account"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CloudAccountUiState.Loading,
            )
    }

    val globalConfig: StateFlow<GlobalConfig?> = if (currentUserId.isBlank()) {
        MutableStateFlow(null)
    } else {
        accountRepository.observeGlobalConfig()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Failed observing global config", rootError)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = null,
            )
    }

    val adminUsers: StateFlow<List<UserAccount>> = if (!isAdmin || currentUserId.isBlank()) {
        MutableStateFlow(emptyList())
    } else {
        accountRepository.observeAllUsers()
            .map { list ->
                _adminUsersLoading.value = false
                list
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                _adminUsersLoading.value = false
                Log.w(TAG, "Failed observing users directory", rootError)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )
    }

    val adminLogs: StateFlow<List<AdminLog>> = if (!isAdmin || currentUserId.isBlank()) {
        MutableStateFlow(emptyList())
    } else {
        accountRepository.observeAdminLogs()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Failed observing admin logs", rootError)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )
    }

    private var activeGenerationJob: Job? = null
    private var activeCodeJob: Job? = null
    private var gameCoachJob: Job? = null
    private var ephemeralNextId = 1L
    private var hasHandledKickEvent = false
    private var hasCompletedInitialSignInSync = false

    init {
        refreshInstalledApps()
        syncSignedInGoogleAccount()
        observeModerationEnforcement()
    }

    private fun observeModerationEnforcement() {
        if (isAdmin || currentUserId.isBlank()) return
        viewModelScope.launch {
            cloudAccountState.collect { state ->
                val account = (state as? CloudAccountUiState.Success)?.account ?: return@collect
                if (hasCompletedInitialSignInSync && account.isKicked && !hasHandledKickEvent) {
                    hasHandledKickEvent = true
                    prepareForSignOut()
                    val reason = account.moderationReason.ifBlank {
                        "You were kicked from Zarb-AI by an admin. You can sign back in whenever you're ready."
                    }
                    _kickedEvents.emit(reason)
                }
            }
        }
    }

    private fun syncSignedInGoogleAccount() {
        val firebaseUser = Firebase.auth.currentUser ?: return
        if (currentUserId.isNotBlank() && firebaseUser.uid != currentUserId) return
        viewModelScope.launch {
            repository.resetGuestMessagesSent()
            val currentSettings = repository.settings.first()
            val syncResult = accountRepository.syncOnGoogleSignIn(
                user = firebaseUser,
                fallbackDisplayName = currentSettings.displayName,
                fallbackHandle = currentSettings.accountHandle,
                fallbackBio = currentSettings.bio,
            )
            syncResult.onSuccess { account ->
                repository.updateProfile(
                    name = account.displayName,
                    handle = account.handle,
                    email = account.email,
                    bio = account.bio,
                )
            }
            hasCompletedInitialSignInSync = true
        }
    }

    fun openTutorial() {
        _showTutorialDialog.value = true
    }

    fun dismissTutorial(markCompleted: Boolean = true) {
        _showTutorialDialog.value = false
        if (markCompleted) {
            viewModelScope.launch { repository.setTutorialCompleted(true) }
        }
    }

    private fun currentCloudAccount(): UserAccount? =
        (cloudAccountState.value as? CloudAccountUiState.Success)?.account

    fun hasUnlimitedPlan(): Boolean = isAdmin || settings.value.hasActivePlan

    private fun countSentences(text: String): Int {
        if (text.isBlank()) return 0
        return Regex("[^.!?\\n]+").findAll(text)
            .count { it.value.trim().any(Char::isLetterOrDigit) }
            .coerceAtLeast(1)
    }

    private fun checkAiUsageAllowed(forCodeStudio: Boolean = false): Boolean {
        if (isAdmin) return true
        val account = currentCloudAccount()
        if (account?.isBanned == true) {
            val msg = "Your account has been banned from Zarb-AI."
            if (forCodeStudio) _codeError.value = msg else _generationState.value = GenerationUiState.Error(msg)
            viewModelScope.launch { _snackbarEvents.emit(msg) }
            return false
        }
        if (account?.isKicked == true) {
            val msg = "Your session was kicked by an admin. Please sign back in."
            if (forCodeStudio) _codeError.value = msg else _generationState.value = GenerationUiState.Error(msg)
            viewModelScope.launch { _snackbarEvents.emit(msg) }
            return false
        }
        val currentSettings = settings.value
        if (!currentSettings.hasActivePlan && currentSettings.sentencesUsedToday >= FREE_DAILY_SENTENCE_LIMIT) {
            val msg = "Daily 1,000-sentence free limit reached (${currentSettings.sentencesUsedToday}/$FREE_DAILY_SENTENCE_LIMIT). Resets automatically at 12:00 AM your local time!"
            if (forCodeStudio) _codeError.value = msg else _generationState.value = GenerationUiState.Error(msg)
            viewModelScope.launch { _snackbarEvents.emit(msg) }
            return false
        }
        val config = globalConfig.value
        val tier = account?.effectiveUsageTier(config) ?: (config?.defaultUsageTier ?: "unlimited")
        if (tier == "limited") {
            val limit = account?.effectiveDailyLimit(config) ?: (config?.defaultDailyLimit ?: 15L)
            val used = account?.usedTodayCount() ?: 0L
            if (used >= limit) {
                val msg = "Daily limit reached ($used / $limit). Ask the Zarb-AI admin for more usage or wait until tomorrow."
                if (forCodeStudio) _codeError.value = msg else _generationState.value = GenerationUiState.Error(msg)
                viewModelScope.launch { _snackbarEvents.emit(msg) }
                return false
            }
        }
        return true
    }

    private suspend fun recordCloudTurnUsage() {
        if (currentUserId.isBlank() || isAdmin) return
        accountRepository.recordDailyTurnUsage(currentCloudAccount())
    }

    // --- Admin Actions & Slash Commands ---

    fun clearAdminCommandOutput() {
        _adminCommandOutput.value = null
    }

    fun executeAdminCommand(rawInput: String) {
        if (!isAdmin) return
        when (val parsed = AdminCommandParser.parse(rawInput)) {
            ParsedAdminCommand.Help -> {
                _adminCommandOutput.value = AdminCommandParser.helpText
            }
            is ParsedAdminCommand.Invalid -> {
                _adminCommandOutput.value = "Error: ${parsed.message}"
            }
            is ParsedAdminCommand.GiveAll -> {
                if (parsed.tier == "unlimited") giveAllUnlimited(updateCommandOutput = true)
                else giveAllLimited(parsed.dailyLimit, updateCommandOutput = true)
            }
            is ParsedAdminCommand.ResetUsage -> {
                if (parsed.target.equals("all", ignoreCase = true)) {
                    resetAllUsage(updateCommandOutput = true)
                } else {
                    val user = AdminCommandParser.findUser(adminUsers.value, parsed.target)
                    if (user == null) {
                        _adminCommandOutput.value = "User '${parsed.target}' not found."
                    } else {
                        resetUserUsage(user, updateCommandOutput = true)
                    }
                }
            }
            is ParsedAdminCommand.Ban -> {
                val user = AdminCommandParser.findUser(adminUsers.value, parsed.target)
                if (user == null) {
                    _adminCommandOutput.value = "User '${parsed.target}' not found."
                } else {
                    banUser(user, parsed.reason, updateCommandOutput = true)
                }
            }
            is ParsedAdminCommand.Unban -> {
                val user = AdminCommandParser.findUser(adminUsers.value, parsed.target)
                if (user == null) {
                    _adminCommandOutput.value = "User '${parsed.target}' not found."
                } else {
                    unbanUser(user, updateCommandOutput = true)
                }
            }
            is ParsedAdminCommand.Kick -> {
                val user = AdminCommandParser.findUser(adminUsers.value, parsed.target)
                if (user == null) {
                    _adminCommandOutput.value = "User '${parsed.target}' not found."
                } else {
                    kickUser(user, parsed.reason, updateCommandOutput = true)
                }
            }
            is ParsedAdminCommand.SetLimited -> {
                val user = AdminCommandParser.findUser(adminUsers.value, parsed.target)
                if (user == null) {
                    _adminCommandOutput.value = "User '${parsed.target}' not found."
                } else {
                    setUserLimited(user, parsed.dailyLimit, updateCommandOutput = true)
                }
            }
            is ParsedAdminCommand.SetUnlimited -> {
                val user = AdminCommandParser.findUser(adminUsers.value, parsed.target)
                if (user == null) {
                    _adminCommandOutput.value = "User '${parsed.target}' not found."
                } else {
                    setUserUnlimited(user, updateCommandOutput = true)
                }
            }
        }
    }

    fun banUser(user: UserAccount, reason: String, updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.setAccountStatus(user, "banned", reason)
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { "Banned ${user.email.ifBlank { user.displayName }}." },
                onFailure = { "Could not ban user: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun unbanUser(user: UserAccount, updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.setAccountStatus(user, "active", "")
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { "Unbanned ${user.email.ifBlank { user.displayName }}." },
                onFailure = { "Could not unban user: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun kickUser(user: UserAccount, reason: String, updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.setAccountStatus(user, "kicked", reason)
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { "Kicked ${user.email.ifBlank { user.displayName }} from Zarb-AI." },
                onFailure = { "Could not kick user: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun setUserLimited(user: UserAccount, dailyLimit: Long, updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.setUserUsageTier(user, "limited", dailyLimit)
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { "Set ${user.email.ifBlank { user.displayName }} to Limited ($dailyLimit/day)." },
                onFailure = { "Could not update limit: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun setUserUnlimited(user: UserAccount, updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.setUserUsageTier(user, "unlimited")
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { "Granted Unlimited usage to ${user.email.ifBlank { user.displayName }}." },
                onFailure = { "Could not grant unlimited: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun resetUserUsage(user: UserAccount, updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.resetUserUsage(user)
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { "Reset today's usage for ${user.email.ifBlank { user.displayName }}." },
                onFailure = { "Could not reset usage: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun giveAllUnlimited(updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.giveAllUsageTier("unlimited")
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { count -> "Granted Unlimited usage to all $count user(s) + new sign-ups." },
                onFailure = { "Could not update all users: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun giveAllLimited(dailyLimit: Long, updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.giveAllUsageTier("limited", dailyLimit)
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { count -> "Set Limited ($dailyLimit/day) for all $count user(s) + new sign-ups." },
                onFailure = { "Could not update all users: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun resetAllUsage(updateCommandOutput: Boolean = false) {
        if (!isAdmin) return
        viewModelScope.launch {
            _adminBusy.value = true
            val result = accountRepository.resetAllUsageToday()
            _adminBusy.value = false
            val msg = result.fold(
                onSuccess = { count -> "Reset today's usage counter for all $count user(s)." },
                onFailure = { "Could not reset usage: ${it.message ?: "error"}" },
            )
            if (updateCommandOutput) _adminCommandOutput.value = msg
            _snackbarEvents.emit(msg)
        }
    }

    fun prepareForSignOut() {
        stopGameCoach(silent = true)
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        activeCodeJob?.cancel()
        activeCodeJob = null
        voiceController.stopAll()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) { actionExecutor.getInstalledApps() }
            _installedApps.value = apps
        }
    }

    fun refreshPermissionsStatus() {
        _permissionsStatus.value = actionExecutor.getPermissionsStatus()
    }

    fun openPermissionSetting(settingKey: String) {
        val result = when (settingKey) {
            "write_settings" -> actionExecutor.openWriteSettingsPermissionScreen()
            "dnd_policy" -> actionExecutor.openDndPolicyPermissionScreen()
            else -> return
        }
        _lastActionResult.value = result
        viewModelScope.launch {
            _snackbarEvents.emit(result.detail)
        }
    }

    fun executePhoneCommand(command: PhoneCommand, logInChat: Boolean = false) {
        val result = actionExecutor.execute(command)
        _isFlashlightOn.value = actionExecutor.isFlashlightOn
        _lastActionResult.value = result
        refreshPermissionsStatus()
        viewModelScope.launch {
            _snackbarEvents.emit("${result.actionTitle} · ${result.detail}")
            if (logInChat) {
                recordActionMessage(
                    userPrompt = commandSummary(command),
                    result = result,
                    isVoice = _currentDestination.value == NexisDestination.VOICE,
                )
            }
        }
    }

    fun launchInstalledApp(app: InstalledAppInfo) {
        val result = actionExecutor.launchPackage(app.packageName, app.label)
        _lastActionResult.value = result
        viewModelScope.launch {
            _snackbarEvents.emit(result.detail)
        }
    }

    fun dismissLastActionResult() {
        _lastActionResult.value = null
    }

    fun startScreenShare(resultCode: Int, data: Intent) {
        ScreenCaptureService.start(getApplication(), resultCode, data)
        viewModelScope.launch { _snackbarEvents.emit("Screen sharing started — Zarb-AI can see your screen") }
    }

    fun stopScreenShare() {
        stopGameCoach(silent = true)
        ScreenCaptureService.stop(getApplication())
        viewModelScope.launch { _snackbarEvents.emit("Screen sharing stopped") }
    }

    fun toggleGameCoach() {
        if (_gameCoachEnabled.value) {
            stopGameCoach(silent = false)
            return
        }
        if (!ScreenShareHolder.state.value.isSharing) {
            viewModelScope.launch {
                _snackbarEvents.emit("Start Screen Sharing first so Zarb-AI can coach your game.")
            }
            return
        }
        if (!checkAiUsageAllowed()) return
        _gameCoachEnabled.value = true
        viewModelScope.launch {
            _snackbarEvents.emit("Live Game Coach ON — speaking tips every ${_gameCoachIntervalSeconds.value}s")
        }
        gameCoachJob?.cancel()
        gameCoachJob = viewModelScope.launch {
            while (_gameCoachEnabled.value && ScreenShareHolder.state.value.isSharing) {
                val busy = activeGenerationJob?.isActive == true ||
                    voiceController.state.value.phase == VoicePhase.SPEAKING ||
                    voiceController.state.value.phase == VoicePhase.LISTENING
                val frame = ScreenShareHolder.state.value.latestFrame
                if (!busy && frame != null) {
                    if (!checkAiUsageAllowed()) {
                        stopGameCoach(silent = true)
                        break
                    }
                    executeAiTurn(
                        promptText = "You are Zarb-AI's live game coach watching the player's shared screen. Give ONE short, actionable callout (max 2 sentences) with the best next move, obstacle warning, puzzle clue, or strategy tip based strictly on what is visible on screen. Keep it energetic and concise so it sounds great spoken out loud.",
                        imageUri = null,
                        directBitmap = frame,
                        isVoice = true,
                        speakWhenDone = true,
                    )
                    // Wait for turn to finish before counting the next coaching interval
                    kotlinx.coroutines.delay(500L)
                    while (activeGenerationJob?.isActive == true ||
                        voiceController.state.value.phase == VoicePhase.SPEAKING
                    ) {
                        if (!_gameCoachEnabled.value || !ScreenShareHolder.state.value.isSharing) break
                        kotlinx.coroutines.delay(400L)
                    }
                }
                kotlinx.coroutines.delay(_gameCoachIntervalSeconds.value * 1000L)
            }
            if (_gameCoachEnabled.value) {
                _gameCoachEnabled.value = false
            }
        }
    }

    fun setGameCoachInterval(seconds: Int) {
        _gameCoachIntervalSeconds.value = seconds.coerceIn(5, 30)
    }

    private fun stopGameCoach(silent: Boolean) {
        val wasEnabled = _gameCoachEnabled.value
        _gameCoachEnabled.value = false
        gameCoachJob?.cancel()
        gameCoachJob = null
        if (!silent && wasEnabled) {
            viewModelScope.launch { _snackbarEvents.emit("Live Game Coach paused") }
        }
    }

    fun startWakeWord() {
        WakeWordService.start(getApplication())
        viewModelScope.launch { _snackbarEvents.emit("Hey Zarb listening enabled (notification active)") }
    }

    fun stopWakeWord() {
        WakeWordService.stop(getApplication())
        viewModelScope.launch { _snackbarEvents.emit("Hey Zarb listening paused") }
    }

    fun handleWakeLaunch(prompt: String?) {
        _currentDestination.value = NexisDestination.VOICE
        if (!prompt.isNullOrBlank()) {
            submitVoicePrompt(prompt)
        } else {
            val spokenGreeting = "Hey, what's up?"
            if (settings.value.autoSpeakVoiceReplies) {
                voiceController.speak(
                    text = spokenGreeting,
                    rate = settings.value.speechRate,
                    pitch = settings.value.speechPitch,
                    onDone = {
                        if (_currentDestination.value == NexisDestination.VOICE) {
                            if (WakeWordHolder.state.value.isActive) {
                                WakeWordService.stop(getApplication())
                            }
                            voiceController.startListening(
                                preferOffline = settings.value.onDeviceVoicePrivacy,
                                onFinalResult = { transcript -> submitVoicePrompt(transcript) },
                                onError = { msg -> viewModelScope.launch { _snackbarEvents.emit(msg) } },
                            )
                        }
                    },
                )
            } else {
                voiceController.setIdleWithResponse(spokenGreeting)
            }
        }
    }

    fun runHealthCheck() {
        _healthReport.value = LunarCrashGuard.runSelfCheck(getApplication())
        viewModelScope.launch {
            val report = _healthReport.value
            val summary = if (report.overallHealthy) "All Zarb-AI systems healthy" else "Check connection or memory"
            _snackbarEvents.emit("Self-check complete · $summary")
        }
    }

    fun resetStuckServices() {
        cancelGeneration()
        voiceController.stopAll()
        _dictationActive.value = false
        LunarCrashGuard.clearDiagnostics(getApplication())
        _healthReport.value = LunarCrashGuard.runSelfCheck(getApplication())
        viewModelScope.launch { _snackbarEvents.emit("Recovered stuck services & cleared error log") }
    }

    fun analyzeCurrentScreen() {
        if (!checkAiUsageAllowed()) return
        val frame = ScreenShareHolder.state.value.latestFrame
        if (frame == null) {
            viewModelScope.launch { _snackbarEvents.emit("Waiting for a screen frame — try again in a second.") }
            return
        }
        val prompt = if (_gameCoachEnabled.value) {
            "You are Zarb-AI's live game coach. Look at what's on screen right now and give ONE short, actionable tip or next move (max 2 sentences)."
        } else {
            "Describe what is currently on my screen and help me with what I'm looking at."
        }
        executeAiTurn(
            promptText = prompt,
            imageUri = null,
            directBitmap = frame,
            isVoice = true,
            speakWhenDone = settings.value.autoSpeakVoiceReplies || _gameCoachEnabled.value,
        )
    }

    fun navigateTo(destination: NexisDestination) {
        if (_currentDestination.value == NexisDestination.VOICE && destination != NexisDestination.VOICE) {
            voiceController.stopAll()
        }
        _currentDestination.value = destination
    }

    fun updateComposerText(text: String) {
        _composerText.value = text
    }

    fun setAttachedMedia(attachment: ChatAttachment?) {
        _attachedMedia.value = attachment
    }

    fun startVoiceNoteRecording() {
        voiceController.stopAll()
        _dictationActive.value = false
        val started = voiceNoteRecorder.start()
        if (!started) {
            viewModelScope.launch { _snackbarEvents.emit("Couldn't start voice recording.") }
        }
    }

    fun stopAndAttachVoiceNote() {
        val uri = voiceNoteRecorder.stop()
        if (uri != null) {
            _attachedMedia.value = ChatAttachment(
                uri = uri,
                type = "audio",
                mimeType = "audio/mp4",
                label = "Voice note recorded",
            )
        } else {
            viewModelScope.launch { _snackbarEvents.emit("Recording too short — try again.") }
        }
    }

    fun cancelVoiceNoteRecording() {
        voiceNoteRecorder.cancel()
    }

    fun runCodeStudio(language: String, mode: String, code: String, prompt: String) {
        if (activeCodeJob?.isActive == true) return
        if (!checkAiUsageAllowed(forCodeStudio = true)) return
        _isCodeRunning.value = true
        _codeError.value = null
        _codeOutput.value = ""
        activeCodeJob = viewModelScope.launch {
            try {
                val outputText = aiRepository.streamCodeStudio(
                    selectedModel = settings.value.selectedModel,
                    language = language,
                    mode = mode,
                    codeContext = code,
                    userPrompt = prompt,
                    safeGuardrails = settings.value.safeContentGuardrails,
                    onPartialText = { partial -> _codeOutput.value = partial },
                )
                val sentences = countSentences(prompt) + countSentences(outputText)
                repository.recordAiUsage(settings.value.selectedModel, isVoice = false, sentenceCount = sentences)
                recordCloudTurnUsage()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Code studio failed", e)
                _codeError.value = aiRepository.formatUserErrorMessage(e)
            } finally {
                _isCodeRunning.value = false
                activeCodeJob = null
            }
        }
    }

    fun stopCodeStudio() {
        activeCodeJob?.cancel()
        activeCodeJob = null
        _isCodeRunning.value = false
    }

    fun clearCodeOutput() {
        _codeOutput.value = ""
        _codeError.value = null
    }

    fun askLunarFromTool(prompt: String) {
        _currentDestination.value = NexisDestination.CHAT
        sendChatMessage(overridePrompt = prompt)
    }

    fun startNewChat() {
        cancelGeneration()
        _activeConversationId.value = null
        _ephemeralMessages.value = emptyList()
        _composerText.value = ""
        _attachedMedia.value = null
        _generationState.value = GenerationUiState.Idle
        _currentDestination.value = NexisDestination.CHAT
    }

    fun openConversation(conversationId: Long) {
        cancelGeneration()
        _activeConversationId.value = conversationId
        _generationState.value = GenerationUiState.Idle
        _currentDestination.value = NexisDestination.CHAT
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
                _generationState.value = GenerationUiState.Idle
            }
            _snackbarEvents.emit("Conversation deleted")
        }
    }

    fun clearAllConversations() {
        cancelGeneration()
        viewModelScope.launch {
            repository.clearAllConversations()
            _activeConversationId.value = null
            _ephemeralMessages.value = emptyList()
            _generationState.value = GenerationUiState.Idle
            _snackbarEvents.emit("All conversations cleared")
        }
    }

    fun selectModel(model: NexisModel) {
        val hasPlan = hasUnlimitedPlan()
        if (model.requiresPlan && !hasPlan) {
            viewModelScope.launch {
                _snackbarEvents.emit("${model.displayName} is under development (paid features are paused while developer is under 18). MAKI V2 is free for now!")
            }
            return
        }
        viewModelScope.launch {
            repository.setSelectedModel(model)
            _snackbarEvents.emit("Switched to ${model.resolvedDisplayName(hasPlan)}")
        }
    }

    fun startFreeTrial() {
        viewModelScope.launch {
            repository.startFreeTrial()
            _snackbarEvents.emit("Preview trial unlocked · Paid features remain under development (MAKI V2 is free for now).")
        }
    }

    fun startFreeTrialAndSelectMakiV2() {
        viewModelScope.launch {
            repository.startFreeTrial()
            repository.setSelectedModel(NexisModel.FLASH_LITE)
            _snackbarEvents.emit("Switched to MAKI V2 (Free for now)!")
        }
    }

    fun subscribeProPlan() {
        viewModelScope.launch {
            repository.subscribeProPlan()
            _snackbarEvents.emit("Plan preview activated · Paid billing is crossed out while under development.")
        }
    }

    fun cancelSubscription() {
        viewModelScope.launch {
            repository.cancelPlanOrTrial()
            _snackbarEvents.emit("Plan cancelled — switched to Free (1,000 sentences/day, resets at 12:00 AM local time).")
        }
    }

    fun selectResponseStyle(style: ResponseStyle) {
        viewModelScope.launch { repository.setResponseStyle(style) }
    }

    fun setStreamingEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setStreamingEnabled(enabled) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSpeak(enabled) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { repository.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { repository.setSpeechPitch(pitch) }
    }

    fun setLiveVoiceTranscript(enabled: Boolean) {
        viewModelScope.launch { repository.setLiveVoiceTranscript(enabled) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { repository.setFontScale(scale) }
    }

    fun setHighContrastBorders(enabled: Boolean) {
        viewModelScope.launch { repository.setHighContrastBorders(enabled) }
    }

    fun setGlowIntensity(intensity: Float) {
        viewModelScope.launch { repository.setGlowIntensity(intensity) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { repository.setReducedMotion(enabled) }
    }

    fun setAutoOptimizeLowEnd(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoOptimizeLowEnd(enabled) }
    }

    fun setOrbStyle(style: LunarOrbStyle) {
        viewModelScope.launch { repository.setOrbStyle(style) }
    }

    fun setCustomCupColor(argb: Int) {
        viewModelScope.launch { repository.setCustomCupColor(argb) }
    }

    fun setCustomTopColor(argb: Int) {
        viewModelScope.launch { repository.setCustomTopColor(argb) }
    }

    fun setBackdropTheme(theme: LunarBackdropTheme) {
        viewModelScope.launch { repository.setBackdropTheme(theme) }
    }

    fun setVfxPreset(preset: LunarVfxPreset) {
        viewModelScope.launch { repository.setVfxPreset(preset) }
    }

    fun setVoiceProfile(profile: LunarVoiceProfile) {
        viewModelScope.launch {
            repository.setVoiceProfile(profile)
            _snackbarEvents.emit("Voice profile set to ${profile.label}")
        }
    }

    fun setDesktopWindowMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDesktopWindowMode(enabled) }
    }

    fun previewVoiceProfile(profile: LunarVoiceProfile) {
        voiceController.speak(
            text = "Hey, what's up? I'm Zarb-AI, the better version of Lunar, tuned to the ${profile.label} voice profile.",
            rate = profile.rate,
            pitch = profile.pitch,
        )
    }

    fun setSafeGuardrails(enabled: Boolean) {
        viewModelScope.launch { repository.setSafeGuardrails(enabled) }
    }

    fun setSaveChatHistory(enabled: Boolean) {
        viewModelScope.launch { repository.setSaveChatHistory(enabled) }
    }

    fun setOnDeviceVoicePrivacy(enabled: Boolean) {
        viewModelScope.launch { repository.setOnDeviceVoicePrivacy(enabled) }
    }

    fun updateProfile(name: String, handle: String, email: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfile(name, handle, email, bio)
            if (currentUserId.isNotBlank()) {
                val cloudResult = accountRepository.updateAccountProfile(name, handle, email, bio)
                if (cloudResult.isFailure) {
                    _snackbarEvents.emit("Saved locally (cloud sync pending)")
                    return@launch
                }
            }
            _snackbarEvents.emit("Profile updated & synced")
        }
    }

    fun submitFeedback(category: String, message: String) {
        if (message.isBlank()) return
        viewModelScope.launch {
            repository.submitFeedback(category, message)
            _snackbarEvents.emit("Thank you — feedback saved")
        }
    }

    fun resetPreferences() {
        viewModelScope.launch {
            repository.resetPreferencesToDefault()
            _snackbarEvents.emit("Preferences reset to default")
        }
    }

    fun generateDataExport() {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                _exportSummary.value = repository.buildDataExport()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate export", e)
                _snackbarEvents.emit("Could not generate data export")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun clearExportPreview() {
        _exportSummary.value = null
    }

    fun dismissError() {
        if (_generationState.value is GenerationUiState.Error) {
            _generationState.value = GenerationUiState.Idle
        }
        voiceController.clearError()
    }

    fun cancelGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        if (_generationState.value is GenerationUiState.Thinking ||
            _generationState.value is GenerationUiState.GeneratingImage ||
            _generationState.value is GenerationUiState.Streaming
        ) {
            _generationState.value = GenerationUiState.Idle
        }
        if (voiceController.state.value.phase == VoicePhase.THINKING) {
            voiceController.stopAll()
        }
    }

    fun sendChatMessage(overridePrompt: String? = null) {
        val rawPrompt = (overridePrompt ?: _composerText.value).trim()
        val media = if (overridePrompt == null) _attachedMedia.value else null
        if (rawPrompt.isEmpty() && media == null) return
        if (activeGenerationJob?.isActive == true) return
        if (!checkAiUsageAllowed()) return

        val defaultMsg = when (media?.type) {
            "video" -> "Analyze this video for me"
            "audio" -> "Listen to this voice recording and reply"
            else -> "Describe this image in detail."
        }
        val promptText = rawPrompt.ifBlank { defaultMsg }
        if (overridePrompt == null) {
            _composerText.value = ""
            _attachedMedia.value = null
        }

        // Instant local device command path (executes in milliseconds!)
        if (media == null) {
            val localCommand = actionExecutor.parseLocalCommand(promptText)
            if (localCommand != null) {
                val result = actionExecutor.execute(localCommand)
                _isFlashlightOn.value = actionExecutor.isFlashlightOn
                _lastActionResult.value = result
                viewModelScope.launch {
                    recordActionMessage(promptText, result, isVoice = false)
                }
                return
            }
        }

        // Automatic routing for realistic AI image creation or image editing!
        if (aiRepository.shouldRouteToImageGeneration(promptText, media?.type)) {
            generateAiImage(
                prompt = promptText,
                sourceImageUri = if (media?.type == "image") media.uri else null,
            )
            return
        }

        executeAiTurn(
            promptText = promptText,
            imageUri = media?.uri,
            attachmentType = media?.type,
            attachmentMimeType = media?.mimeType,
            directBitmap = null,
            isVoice = false,
            speakWhenDone = false,
        )
    }

    fun generateAiImage(
        prompt: String,
        sourceImageUri: String? = null,
        aspect: ImageAspectOption = ImageAspectOption.SQUARE,
        quality: ImageQualityOption = ImageQualityOption.NANO_BANANA,
        photorealBoost: Boolean = true,
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() && sourceImageUri.isNullOrBlank()) return
        if (activeGenerationJob?.isActive == true) return
        if (!checkAiUsageAllowed()) return

        val currentSettings = settings.value
        val saveHistory = currentSettings.saveChatHistory
        val displayPrompt = cleanPrompt.ifBlank { "Edit attached image" }

        activeGenerationJob = viewModelScope.launch {
            _generationState.value = GenerationUiState.GeneratingImage(displayPrompt)
            val existingConvoId = _activeConversationId.value
            if (!saveHistory) {
                _ephemeralMessages.update { list ->
                    list + MessageEntity(
                        id = ephemeralNextId++,
                        conversationId = 0L,
                        role = "user",
                        content = displayPrompt,
                        imageUri = sourceImageUri,
                        attachmentType = if (sourceImageUri != null) "image" else null,
                        attachmentMimeType = if (sourceImageUri != null) "image/jpeg" else null,
                    )
                }
            }

            val conversationIdDeferred = if (saveHistory) {
                async(Dispatchers.IO) {
                    val convoId = if (existingConvoId == null) {
                        repository.createConversation(displayPrompt.take(42), currentSettings.selectedModel)
                            .also { _activeConversationId.value = it }
                    } else {
                        repository.touchConversation(existingConvoId, currentSettings.selectedModel)
                        existingConvoId
                    }
                    repository.insertMessage(
                        conversationId = convoId,
                        role = "user",
                        content = displayPrompt,
                        imageUri = sourceImageUri,
                        attachmentType = if (sourceImageUri != null) "image" else null,
                        attachmentMimeType = if (sourceImageUri != null) "image/jpeg" else null,
                    )
                    convoId
                }
            } else null

            try {
                val imgResult = aiRepository.generateOrEditImage(
                    prompt = cleanPrompt,
                    sourceImageUri = sourceImageUri,
                    aspect = aspect,
                    quality = quality,
                    photorealBoost = photorealBoost,
                    safeGuardrails = currentSettings.safeContentGuardrails,
                )
                val replyText = if (sourceImageUri != null) {
                    "Here is your edited image: **${imgResult.caption}**"
                } else {
                    "Here is your generated image: **${imgResult.caption}**"
                }
                val modelBadge = "${imgResult.modelDisplayName} · ${aspect.id}"
                val conversationId = conversationIdDeferred?.await()
                if (saveHistory && conversationId != null) {
                    repository.insertMessage(
                        conversationId = conversationId,
                        role = "model",
                        content = replyText,
                        modelLabel = modelBadge,
                        imageUri = imgResult.fileUri,
                        attachmentType = "generated_image",
                        attachmentMimeType = "image/png",
                    )
                    repository.touchConversation(conversationId, currentSettings.selectedModel)
                } else {
                    _ephemeralMessages.update { list ->
                        list + MessageEntity(
                            id = ephemeralNextId++,
                            conversationId = 0L,
                            role = "model",
                            content = replyText,
                            modelLabel = modelBadge,
                            imageUri = imgResult.fileUri,
                            attachmentType = "generated_image",
                            attachmentMimeType = "image/png",
                        )
                    }
                }
                repository.recordAiUsage(
                    model = currentSettings.selectedModel,
                    isVoice = false,
                    sentenceCount = countSentences(displayPrompt) + 1,
                )
                recordCloudTurnUsage()
                _generationState.value = GenerationUiState.Idle
            } catch (e: CancellationException) {
                _generationState.value = GenerationUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image generation failed", e)
                LunarCrashGuard.recordError(getApplication(), "ImageGen", e.message ?: e.javaClass.simpleName)
                _healthReport.value = LunarCrashGuard.runSelfCheck(getApplication())
                _generationState.value = GenerationUiState.Error(aiRepository.formatUserErrorMessage(e))
            } finally {
                activeGenerationJob = null
            }
        }
    }

    fun attachGeneratedImageForEditing(uriString: String) {
        _attachedMedia.value = ChatAttachment(
            uri = uriString,
            type = "image",
            mimeType = "image/png",
            label = "AI image ready to edit",
        )
        viewModelScope.launch {
            _snackbarEvents.emit("Attached image — tell Zarb-AI how you want to edit it!")
        }
    }

    fun saveGeneratedImageToGallery(uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val app = getApplication<Application>()
                val sourceUri = Uri.parse(uriString)
                val bytes = app.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                if (bytes == null || bytes.isEmpty()) {
                    _snackbarEvents.emit("Could not read image file.")
                    return@launch
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "ZarbAI_${System.currentTimeMillis()}.png")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Zarb AI")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = app.contentResolver
                    val destUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    if (destUri != null) {
                        resolver.openOutputStream(destUri)?.use { it.write(bytes) }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(destUri, values, null, null)
                        _snackbarEvents.emit("Saved to Photos / Zarb AI")
                    } else {
                        _snackbarEvents.emit("Could not save to Photos.")
                    }
                } else {
                    _snackbarEvents.emit("Image saved inside Zarb-AI chat history.")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed saving image to gallery", e)
                _snackbarEvents.emit("Couldn't save image: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    fun regenerateLastReply() {
        if (activeGenerationJob?.isActive == true) return
        val currentMessages = activeMessages.value
        val lastUser = currentMessages.lastOrNull { it.role == "user" } ?: return
        val lastModel = currentMessages.lastOrNull { it.role == "model" }

        viewModelScope.launch {
            if (lastModel != null && currentMessages.last() == lastModel) {
                if (settings.value.saveChatHistory && lastModel.id > 0L) {
                    repository.deleteMessage(lastModel.id)
                } else {
                    _ephemeralMessages.update { list -> list.filterNot { it.id == lastModel.id } }
                }
            }
            executeAiTurn(
                promptText = lastUser.content,
                imageUri = lastUser.imageUri,
                attachmentType = lastUser.attachmentType,
                attachmentMimeType = lastUser.attachmentMimeType,
                directBitmap = null,
                isVoice = lastUser.isVoice,
                speakWhenDone = false,
                skipInsertingUserMessage = true,
            )
        }
    }

    fun toggleChatDictation() {
        if (_dictationActive.value) {
            voiceController.stopListening()
            _dictationActive.value = false
            return
        }
        if (WakeWordHolder.state.value.isActive) {
            WakeWordService.stop(getApplication())
        }
        _dictationActive.value = true
        voiceController.startListening(
            preferOffline = settings.value.onDeviceVoicePrivacy,
            onFinalResult = { transcript ->
                _dictationActive.value = false
                val existing = _composerText.value.trim()
                _composerText.value = if (existing.isEmpty()) transcript else "$existing $transcript"
            },
            onError = { message ->
                _dictationActive.value = false
                viewModelScope.launch { _snackbarEvents.emit(message) }
            },
        )
    }

    fun toggleVoiceListening() {
        val currentPhase = voiceController.state.value.phase
        when (currentPhase) {
            VoicePhase.LISTENING -> voiceController.stopListening()
            VoicePhase.SPEAKING -> voiceController.stopAll()
            VoicePhase.THINKING -> cancelGeneration()
            VoicePhase.IDLE, VoicePhase.ERROR -> {
                if (WakeWordHolder.state.value.isActive) {
                    WakeWordService.stop(getApplication())
                }
                voiceController.startListening(
                    preferOffline = settings.value.onDeviceVoicePrivacy,
                    onFinalResult = { transcript ->
                        submitVoicePrompt(transcript)
                    },
                    onError = { message ->
                        viewModelScope.launch { _snackbarEvents.emit(message) }
                    },
                )
            }
        }
    }

    fun submitVoicePrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        if (activeGenerationJob?.isActive == true) return
        if (!checkAiUsageAllowed()) return

        // Instant local device command path in Voice Mode too!
        val localCommand = actionExecutor.parseLocalCommand(trimmed)
        if (localCommand != null) {
            val result = actionExecutor.execute(localCommand)
            _isFlashlightOn.value = actionExecutor.isFlashlightOn
            _lastActionResult.value = result
            val spokenConfirmation = "${result.actionTitle}. ${result.detail}"
            viewModelScope.launch {
                recordActionMessage(trimmed, result, isVoice = true)
            }
            if (settings.value.autoSpeakVoiceReplies) {
                voiceController.speak(
                    text = spokenConfirmation,
                    rate = settings.value.speechRate,
                    pitch = settings.value.speechPitch,
                )
            } else {
                voiceController.setIdleWithResponse(spokenConfirmation)
            }
            return
        }

        // Automatically attach live shared screen frame when Screen Sharing is active!
        val screenFrame = if (ScreenShareHolder.state.value.isSharing) {
            ScreenShareHolder.state.value.latestFrame
        } else {
            null
        }

        executeAiTurn(
            promptText = trimmed,
            imageUri = null,
            directBitmap = screenFrame,
            isVoice = true,
            speakWhenDone = settings.value.autoSpeakVoiceReplies,
        )
    }

    fun speakMessage(text: String) {
        val current = settings.value
        voiceController.speak(
            text = text,
            rate = current.speechRate,
            pitch = current.speechPitch,
        )
    }

    fun stopSpeaking() {
        voiceController.stopAll()
    }

    fun replayLastVoiceResponse() {
        val last = voiceController.state.value.spokenResponse
        if (last.isNotBlank()) {
            speakMessage(last)
        }
    }

    fun notifyMessage(text: String) {
        viewModelScope.launch { _snackbarEvents.emit(text) }
    }

    private suspend fun recordActionMessage(
        userPrompt: String,
        result: PhoneActionResult,
        isVoice: Boolean,
    ) {
        val statusIcon = if (result.success) "Done" else "Action unavailable"
        val replyText = "**${result.actionTitle}** — ${result.detail}"
        if (settings.value.saveChatHistory) {
            var conversationId = _activeConversationId.value
            if (conversationId == null) {
                conversationId = repository.createConversation(
                    title = userPrompt.take(42).ifBlank { result.actionTitle },
                    model = settings.value.selectedModel,
                )
                _activeConversationId.value = conversationId
            }
            repository.insertMessage(
                conversationId = conversationId,
                role = "user",
                content = userPrompt,
                isVoice = isVoice,
            )
            repository.insertMessage(
                conversationId = conversationId,
                role = "model",
                content = replyText,
                modelLabel = "Device Control · $statusIcon",
                isVoice = isVoice,
            )
            repository.touchConversation(conversationId, settings.value.selectedModel)
        } else {
            _ephemeralMessages.update { list ->
                list + MessageEntity(
                    id = ephemeralNextId++,
                    conversationId = 0L,
                    role = "user",
                    content = userPrompt,
                    isVoice = isVoice,
                ) + MessageEntity(
                    id = ephemeralNextId++,
                    conversationId = 0L,
                    role = "model",
                    content = replyText,
                    modelLabel = "Device Control · $statusIcon",
                    isVoice = isVoice,
                )
            }
        }
    }

    private fun commandSummary(command: PhoneCommand): String = when (command) {
        is PhoneCommand.Flashlight -> "Toggle flashlight"
        is PhoneCommand.OpenApp -> "Open ${command.appName}"
        is PhoneCommand.SetAlarm -> "Set alarm for ${command.hour}:${command.minute.toString().padStart(2, '0')}"
        is PhoneCommand.SetTimer -> "Set timer for ${command.seconds}s"
        is PhoneCommand.OpenSettings -> "Open ${command.section} settings"
        is PhoneCommand.AdjustVolume -> "Adjust ${command.stream} volume (${command.mode})"
        is PhoneCommand.SetBrightness -> if (command.auto == true) "Adaptive brightness ON" else "Set brightness ${command.percent ?: 60}%"
        is PhoneCommand.SetAutoRotate -> if (command.enabled) "Enable auto-rotate" else "Lock screen rotation"
        is PhoneCommand.SetScreenTimeout -> "Screen timeout ${command.seconds}s"
        is PhoneCommand.SetDoNotDisturb -> if (command.enabled) "Turn Do Not Disturb ON" else "Turn Do Not Disturb OFF"
        is PhoneCommand.SetRingerMode -> "Set ringer to ${command.mode}"
        is PhoneCommand.MediaControl -> "Media ${command.action}"
        is PhoneCommand.WebSearch -> "Search ${command.query}"
        is PhoneCommand.OpenUrl -> "Open ${command.url}"
        PhoneCommand.OpenCamera -> "Open camera"
        PhoneCommand.RecordVideo -> "Record video"
        is PhoneCommand.DialPhone -> "Call ${command.number}"
        is PhoneCommand.DraftSms -> "Draft message to ${command.target}"
        is PhoneCommand.DraftEmail -> "Draft email to ${command.to}"
        is PhoneCommand.CreateCalendarEvent -> "Create event ${command.title}"
        is PhoneCommand.ShareText -> "Share text"
        is PhoneCommand.OpenMaps -> "Navigate to ${command.query}"
        is PhoneCommand.PlayMedia -> "Play ${command.query}"
    }

    private fun buildDeviceContextSummary(): String {
        val perms = actionExecutor.getPermissionsStatus().also { _permissionsStatus.value = it }
        val appSample = _installedApps.value.take(18).joinToString(", ") { it.label }
        val firebaseUser = Firebase.auth.currentUser
        val signedInDisplayName = firebaseUser?.displayName?.trim().orEmpty()
        val isOwner = firebaseUser?.email?.trim().equals("uwainporter341@gmail.com", ignoreCase = true)
        return buildString {
            // Privacy boundary: pass ONLY the Google account display name & owner match — NEVER user emails/UIDs
            append("SignedInGoogleAccountName: ")
                .append(if (signedInDisplayName.isNotBlank()) signedInDisplayName else "Not signed in (Guest)")
            append(" | IsSignedInOwner: ").append(isOwner)
            append(" | Permissions: ").append(perms.summaryForAi())
            append(" | Flashlight=").append(if (_isFlashlightOn.value) "on" else "off")
            if (appSample.isNotBlank()) {
                append(" | Sample installed apps: ").append(appSample)
            }
        }
    }

    private fun executeAiTurn(
        promptText: String,
        imageUri: String?,
        attachmentType: String? = null,
        attachmentMimeType: String? = null,
        directBitmap: Bitmap?,
        isVoice: Boolean,
        speakWhenDone: Boolean,
        skipInsertingUserMessage: Boolean = false,
    ) {
        val currentSettings = settings.value
        val selectedModel = currentSettings.selectedModel
        val saveHistory = currentSettings.saveChatHistory

        activeGenerationJob = viewModelScope.launch {
            if (isVoice) {
                voiceController.setThinking(promptText)
            }
            _generationState.value = GenerationUiState.Thinking

            val existingConvoId = _activeConversationId.value
            val priorHistory: List<ChatTurn> = try {
                if (saveHistory && existingConvoId != null) {
                    withContext(Dispatchers.IO) {
                        repository.getMessagesOnce(existingConvoId)
                            .filterNot { it.isError }
                            .map { ChatTurn(role = it.role, text = it.content) }
                    }
                } else {
                    _ephemeralMessages.value
                        .filterNot { it.isError }
                        .map { ChatTurn(role = it.role, text = it.content) }
                }
            } catch (_: Exception) {
                emptyList()
            }

            if (!saveHistory && !skipInsertingUserMessage) {
                val userMsg = MessageEntity(
                    id = ephemeralNextId++,
                    conversationId = 0L,
                    role = "user",
                    content = promptText,
                    imageUri = imageUri,
                    attachmentType = attachmentType,
                    attachmentMimeType = attachmentMimeType,
                    isVoice = isVoice,
                )
                _ephemeralMessages.update { it + userMsg }
            }

            // Persist conversation & user message concurrently so AI streaming begins immediately!
            val conversationIdDeferred = if (saveHistory) {
                async(Dispatchers.IO) {
                    val convoId = if (existingConvoId == null) {
                        val title = promptText.replace('\n', ' ').take(42).ifBlank { "New conversation" }
                        repository.createConversation(title, selectedModel).also { createdId ->
                            _activeConversationId.value = createdId
                        }
                    } else {
                        repository.touchConversation(existingConvoId, selectedModel)
                        existingConvoId
                    }
                    if (!skipInsertingUserMessage) {
                        repository.insertMessage(
                            conversationId = convoId,
                            role = "user",
                            content = promptText,
                            imageUri = imageUri,
                            attachmentType = attachmentType,
                            attachmentMimeType = attachmentMimeType,
                            isVoice = isVoice,
                        )
                    }
                    convoId
                }
            } else {
                null
            }

            try {
                val result = aiRepository.streamReply(
                    selectedModel = selectedModel,
                    responseStyle = currentSettings.responseStyle,
                    safeGuardrails = currentSettings.safeContentGuardrails,
                    isVoiceMode = isVoice,
                    history = priorHistory,
                    userPrompt = promptText,
                    imageUri = imageUri,
                    attachmentType = attachmentType,
                    attachmentMimeType = attachmentMimeType,
                    directBitmap = directBitmap,
                    deviceContextSummary = buildDeviceContextSummary(),
                    streamingEnabled = currentSettings.streamingEnabled,
                    onPartialText = { partial, modelUsed ->
                        val cleaned = if (partial.contains("[[")) {
                            partial
                                .replace(Regex("\\[\\[ACTION:.*?\\]\\]"), "")
                                .replace(Regex("\\[\\[ACTION:.*$"), "")
                                .replace(Regex("\\[\\[WEB_SEARCH:[^\\]]*\\]\\]?"), "")
                                .replace(Regex("\\[\\[WEB_IMAGE:([^\\]]+)\\]\\]"), "\n*(Searching online for $1...)*\n")
                                .replace(STREAMING_ACTION_SUFFIX_REGEX, "")
                                .trimEnd()
                        } else {
                            partial
                        }
                        val modelShort = modelUsed.resolvedShortName(hasUnlimitedPlan())
                        _generationState.value = GenerationUiState.Streaming(
                            text = cleaned,
                            modelLabel = if (directBitmap != null) "$modelShort · Screen" else modelShort,
                        )
                        if (isVoice && cleaned.isNotBlank()) {
                            voiceController.updateStreamingResponse(cleaned)
                        }
                    },
                )

                val parsed = actionExecutor.extractAiAction(result.text.trim())
                val executedNotes = mutableListOf<String>()
                for (cmd in parsed.commands) {
                    val actionResult = actionExecutor.execute(cmd)
                    _isFlashlightOn.value = actionExecutor.isFlashlightOn
                    _lastActionResult.value = actionResult
                    executedNotes += "**${actionResult.actionTitle}** — ${actionResult.detail}"
                    _snackbarEvents.emit("${actionResult.actionTitle} · ${actionResult.detail}")
                }
                if (parsed.commands.isNotEmpty()) refreshPermissionsStatus()
                val executedSuffix = if (executedNotes.isNotEmpty()) {
                    "\n\n" + executedNotes.joinToString("\n")
                } else {
                    ""
                }

                val guestCountNow = if (currentUserId.isBlank() && !skipInsertingUserMessage) {
                    repository.incrementGuestMessagesSent()
                } else {
                    0
                }
                val guestSignInNotice = if (currentUserId.isBlank() &&
                    !isVoice &&
                    guestCountNow >= GUEST_SIGN_IN_PROMPT_THRESHOLD &&
                    (guestCountNow == GUEST_SIGN_IN_PROMPT_THRESHOLD || guestCountNow % 10 == 0)
                ) {
                    "\n\n---\n❄️ **Quick Sign-In Reminder:** You've sent **$guestCountNow messages** without signing in! " +
                        "Open **Settings → Google Account Sign-In** if you'd like to sign in (Zarb-AI only reads your Google account name to know who you are — nothing else)."
                } else {
                    ""
                }

                val replyText = (parsed.cleanText + executedSuffix + guestSignInNotice).trim()
                if (replyText.isBlank()) {
                    val emptyMsg = "Zarb-AI returned an empty response. Please try again."
                    _generationState.value = GenerationUiState.Error(emptyMsg)
                    if (isVoice) voiceController.setError(emptyMsg)
                    return@launch
                }

                val modelBadge = buildString {
                    append(result.usedModel.resolvedShortName(hasUnlimitedPlan()))
                    if (directBitmap != null) append(" · Screen")
                    if (result.usedFallback) append(" (fallback)")
                    if (parsed.commands.isNotEmpty()) append(" · Device")
                }

                val conversationId = conversationIdDeferred?.await()
                if (saveHistory && conversationId != null) {
                    repository.insertMessage(
                        conversationId = conversationId,
                        role = "model",
                        content = replyText,
                        modelLabel = modelBadge,
                        isVoice = isVoice,
                    )
                    repository.touchConversation(conversationId, result.usedModel)
                } else {
                    val aiMsg = MessageEntity(
                        id = ephemeralNextId++,
                        conversationId = 0L,
                        role = "model",
                        content = replyText,
                        modelLabel = modelBadge,
                        isVoice = isVoice,
                    )
                    _ephemeralMessages.update { it + aiMsg }
                }

                val totalSentences = countSentences(promptText) + countSentences(replyText)
                repository.recordAiUsage(result.usedModel, isVoice = isVoice, sentenceCount = totalSentences)
                recordCloudTurnUsage()
                _generationState.value = GenerationUiState.Idle

                if (isVoice) {
                    if (speakWhenDone) {
                        voiceController.speak(
                            text = replyText,
                            rate = currentSettings.speechRate,
                            pitch = currentSettings.speechPitch,
                        )
                    } else {
                        voiceController.setIdleWithResponse(replyText)
                    }
                }
            } catch (e: CancellationException) {
                _generationState.value = GenerationUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                LunarCrashGuard.recordError(getApplication(), "AI", e.message ?: e.javaClass.simpleName)
                _healthReport.value = LunarCrashGuard.runSelfCheck(getApplication())
                val friendlyError = aiRepository.formatUserErrorMessage(e)
                _generationState.value = GenerationUiState.Error(friendlyError)
                if (isVoice) {
                    voiceController.setError(friendlyError)
                }
            } finally {
                activeGenerationJob = null
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopGameCoach(silent = true)
        activeGenerationJob?.cancel()
        activeCodeJob?.cancel()
        voiceNoteRecorder.release()
        voiceController.release()
    }
}
