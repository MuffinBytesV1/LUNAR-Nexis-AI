package com.example.ui.mii

import android.Manifest
import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.maki.GeminiMakiV2Provider
import com.example.data.ai.maki.MakiAiProvider
import com.example.data.ai.maki.MakiAttachment
import com.example.data.ai.maki.MakiAttachmentKind
import com.example.data.ai.maki.MakiConversationTurn
import com.example.data.ai.maki.MakiEngineOption
import com.example.data.ai.maki.MakiImageAspect
import com.example.data.cloud.MiiCloudSyncRepository
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.NexisDatabase
import com.example.data.music.BeatStudioState
import com.example.data.music.MiiBeatEngine
import com.example.data.screen.ScreenShareHolder
import com.example.data.screen.ScreenShareState
import com.example.data.voice.VoiceController
import com.example.data.voice.VoicePhase
import com.example.data.voice.VoiceUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicReference

enum class MiiScreen {
    CHAT,
    VOICE,
    MUSIC_STUDIO,
    CODE_STUDIO,
    SETTINGS,
    PROFILE,
    ADMIN,
}

const val GUEST_FREE_MESSAGE_LIMIT = 10

data class MiiSettingsState(
    val engine: MakiEngineOption = MakiEngineOption.MAKI_V2,
    val autoSpeak: Boolean = true,
    val autoMic: Boolean = true,
    val autoScreenComment: Boolean = true,
    val screenCommentIntervalSeconds: Int = 8,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 0.96f,
    val smoothTyping: Boolean = true,
)

data class MiiUiState(
    val currentScreen: MiiScreen = MiiScreen.CHAT,
    val activeConversationId: Long? = null,
    val historySearchQuery: String = "",
    val pendingAttachment: MakiAttachment? = null,
    val forceWebSearch: Boolean = false,
    val imageGenMode: Boolean = false,
    val imageAspect: MakiImageAspect = MakiImageAspect.SQUARE,
    val isGenerating: Boolean = false,
    val streamingMessageId: Long? = null,
    val streamingDisplayText: String = "",
    val activeSourcesByMsgId: Map<Long, List<com.example.data.ai.maki.MakiWebSource>> = emptyMap(),
    val feedbackByMsgId: Map<Long, Int> = emptyMap(), // 1 = up, -1 = down
    val settings: MiiSettingsState = MiiSettingsState(),
    val statusNotice: String? = null,
    val speakingMessageId: Long? = null,
    val codePromptResult: String = "",
    val isCodeRunning: Boolean = false,
    val codeError: String? = null,
    val musicPromptResult: String = "",
    val isMusicRunning: Boolean = false,
    val musicError: String? = null,
    val isSignedIn: Boolean = false,
    val guestMessagesSent: Int = 0,
    val showSignInGate: Boolean = false,
    val isOwnerAdmin: Boolean = false,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MiiViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = appContext.getSharedPreferences("mii_ai_prefs", Context.MODE_PRIVATE)
    private val dao = NexisDatabase.getInstance(appContext).nexisDao()
    private val cloudSync = MiiCloudSyncRepository(appContext)
    val aiProvider: MakiAiProvider = GeminiMakiV2Provider(appContext)
    val voiceController = VoiceController(appContext)
    val beatEngine = MiiBeatEngine()

    private val _uiState = MutableStateFlow(MiiUiState(settings = loadSettings()))
    val uiState: StateFlow<MiiUiState> = _uiState.asStateFlow()

    val beatState: StateFlow<BeatStudioState> = beatEngine.state

    val conversations: StateFlow<List<ConversationEntity>> = dao.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val activeConvoIdFlow = MutableStateFlow<Long?>(null)
    val messages: StateFlow<List<MessageEntity>> = activeConvoIdFlow
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val voiceState: StateFlow<VoiceUiState> = voiceController.state
    val screenShareState: StateFlow<ScreenShareState> = ScreenShareHolder.state

    private var activeGenerationJob: Job? = null
    private var activeCodeJob: Job? = null
    private var activeMusicJob: Job? = null
    private var autoListenJob: Job? = null
    private var autoScreenCommentJob: Job? = null
    private var userStoppedVoice: Boolean = false
    private var userPausedAutoComment: Boolean = false
    private var lastScreenSignature: IntArray? = null
    private var lastAutoCommentFinishMs: Long = 0L
    private var lastAutoCommentText: String = ""
    private var hasSentFirstAutoComment: Boolean = false
    private var userDisplayName: String = ""
    private var userEmail: String = ""
    private var ownerCommandHandler: (suspend (String) -> String)? = null

    init {
        val savedGuest = prefs.getInt("guest_messages_sent", 0).coerceAtLeast(0)
        _uiState.update { it.copy(guestMessagesSent = savedGuest) }
        observeLiveScreenForAutoCommentary()
    }

    fun setOwnerCommandHandler(handler: (suspend (String) -> String)?) {
        ownerCommandHandler = handler
    }

    fun setAccountIdentity(
        isSignedIn: Boolean,
        displayName: String,
        email: String,
        isOwnerAdmin: Boolean,
    ) {
        userDisplayName = displayName.trim()
        userEmail = email.trim()
        _uiState.update { state ->
            val guestLocked = !isSignedIn && state.guestMessagesSent >= GUEST_FREE_MESSAGE_LIMIT
            state.copy(
                isSignedIn = isSignedIn,
                isOwnerAdmin = isOwnerAdmin,
                showSignInGate = if (isSignedIn) false else guestLocked || state.showSignInGate,
            )
        }
    }

    fun setUserDisplayName(name: String) {
        userDisplayName = name.trim()
    }

    fun openSignInGate() {
        _uiState.update { it.copy(showSignInGate = true) }
    }

    fun dismissSignInGate() {
        _uiState.update { state ->
            if (!state.isSignedIn && state.guestMessagesSent >= GUEST_FREE_MESSAGE_LIMIT) {
                state
            } else {
                state.copy(showSignInGate = false)
            }
        }
    }

    private fun checkGuestGateOrConsume(): Boolean {
        val s = _uiState.value
        if (s.isSignedIn) return true
        if (s.guestMessagesSent >= GUEST_FREE_MESSAGE_LIMIT) {
            _uiState.update { it.copy(showSignInGate = true) }
            return false
        }
        val next = s.guestMessagesSent + 1
        prefs.edit().putInt("guest_messages_sent", next).apply()
        _uiState.update { it.copy(guestMessagesSent = next) }
        return true
    }

    fun navigateTo(screen: MiiScreen) {
        if (screen != MiiScreen.VOICE && _uiState.value.currentScreen == MiiScreen.VOICE) {
            autoListenJob?.cancel()
            autoListenJob = null
            voiceController.stopAll()
        }
        if (screen == MiiScreen.VOICE) {
            userStoppedVoice = false
        }
        _uiState.update { it.copy(currentScreen = screen) }
    }

    fun navigateBackToChat() {
        if (_uiState.value.currentScreen == MiiScreen.VOICE) {
            autoListenJob?.cancel()
            autoListenJob = null
            voiceController.stopAll()
        }
        _uiState.update { it.copy(currentScreen = MiiScreen.CHAT) }
    }

    fun updateHistorySearch(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
    }

    fun startNewChat() {
        stopGeneration()
        activeConvoIdFlow.value = null
        _uiState.update {
            it.copy(
                activeConversationId = null,
                pendingAttachment = null,
                imageGenMode = false,
                currentScreen = MiiScreen.CHAT,
                statusNotice = null,
            )
        }
    }

    fun selectConversation(id: Long) {
        stopGeneration()
        activeConvoIdFlow.value = id
        _uiState.update {
            it.copy(
                activeConversationId = id,
                currentScreen = MiiScreen.CHAT,
                statusNotice = null,
            )
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            dao.deleteConversation(id)
            if (activeConvoIdFlow.value == id) {
                activeConvoIdFlow.value = null
                _uiState.update { it.copy(activeConversationId = null) }
            }
            cloudSync.deleteConversation(id)
        }
    }

    fun renameConversation(id: Long, newTitle: String) {
        val clean = newTitle.trim().take(80)
        if (clean.isBlank()) return
        viewModelScope.launch {
            val modelId = _uiState.value.settings.engine.id
            dao.updateConversationMeta(id, clean, modelId, System.currentTimeMillis())
            cloudSync.syncConversation(id, clean, modelId)
        }
    }

    fun clearAllHistory() {
        stopGeneration()
        viewModelScope.launch {
            val existing = dao.getAllConversationsOnce()
            dao.clearAllConversations()
            activeConvoIdFlow.value = null
            _uiState.update {
                it.copy(
                    activeConversationId = null,
                    activeSourcesByMsgId = emptyMap(),
                    statusNotice = "Conversation history cleared.",
                )
            }
            existing.forEach { cloudSync.deleteConversation(it.id) }
        }
    }

    fun setPendingAttachment(attachment: MakiAttachment?) {
        _uiState.update {
            it.copy(
                pendingAttachment = attachment,
                imageGenMode = if (attachment != null && attachment.kind != MakiAttachmentKind.IMAGE) false else it.imageGenMode,
            )
        }
    }

    fun toggleWebSearch() {
        _uiState.update { it.copy(forceWebSearch = !it.forceWebSearch) }
    }

    fun setWebSearch(enabled: Boolean) {
        _uiState.update { it.copy(forceWebSearch = enabled) }
    }

    fun toggleImageGenMode() {
        _uiState.update { it.copy(imageGenMode = !it.imageGenMode) }
    }

    fun setImageGenMode(enabled: Boolean) {
        _uiState.update { it.copy(imageGenMode = enabled) }
    }

    fun setImageAspect(aspect: MakiImageAspect) {
        _uiState.update { it.copy(imageAspect = aspect) }
    }

    fun setMessageFeedback(messageId: Long, value: Int) {
        _uiState.update { state ->
            val current = state.feedbackByMsgId[messageId] ?: 0
            val next = if (current == value) 0 else value
            state.copy(feedbackByMsgId = state.feedbackByMsgId + (messageId to next))
        }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun updateEngine(engine: MakiEngineOption) {
        _uiState.update { it.copy(settings = it.settings.copy(engine = engine)) }
        persistSettings(_uiState.value.settings)
    }

    fun updateAutoSpeak(enabled: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(autoSpeak = enabled)) }
        persistSettings(_uiState.value.settings)
    }

    fun updateAutoMic(enabled: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(autoMic = enabled)) }
        persistSettings(_uiState.value.settings)
        if (!enabled) {
            autoListenJob?.cancel()
            autoListenJob = null
        } else if (_uiState.value.currentScreen == MiiScreen.VOICE) {
            userStoppedVoice = false
            maybeAutoRestartListening(delayMs = 150L)
        }
    }

    fun startVoiceListening() {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        if (_uiState.value.showSignInGate && !_uiState.value.isSignedIn) return

        userStoppedVoice = false
        autoListenJob?.cancel()
        autoListenJob = null
        voiceController.startListening(
            onFinalResult = { spoken ->
                sendVoicePrompt(
                    spokenText = spoken,
                    includeLiveScreen = ScreenShareHolder.state.value.isSharing,
                )
            },
        )
    }

    fun pauseVoiceForSystemDialog() {
        autoListenJob?.cancel()
        autoListenJob = null
        if (voiceController.state.value.phase == VoicePhase.LISTENING) {
            voiceController.stopListening()
        }
    }

    fun updateAutoScreenComment(enabled: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(autoScreenComment = enabled)) }
        persistSettings(_uiState.value.settings)
        if (enabled) {
            userPausedAutoComment = false
            if (ScreenShareHolder.state.value.isSharing) {
                startAutoScreenCommentaryLoop()
            }
        } else {
            stopAutoScreenCommentaryLoop()
        }
    }

    fun updateScreenCommentInterval(seconds: Int) {
        val clamped = seconds.coerceIn(5, 20)
        _uiState.update { it.copy(settings = it.settings.copy(screenCommentIntervalSeconds = clamped)) }
        persistSettings(_uiState.value.settings)
    }

    private fun observeLiveScreenForAutoCommentary() {
        viewModelScope.launch {
            ScreenShareHolder.state
                .map { it.isSharing }
                .distinctUntilChanged()
                .collect { sharing ->
                    if (sharing) {
                        userPausedAutoComment = false
                        lastScreenSignature = null
                        hasSentFirstAutoComment = false
                        lastAutoCommentFinishMs = 0L
                        lastAutoCommentText = ""
                        if (_uiState.value.settings.autoScreenComment) {
                            startAutoScreenCommentaryLoop()
                        }
                    } else {
                        stopAutoScreenCommentaryLoop()
                        lastScreenSignature = null
                        hasSentFirstAutoComment = false
                    }
                }
        }
    }

    private fun startAutoScreenCommentaryLoop() {
        autoScreenCommentJob?.cancel()
        autoScreenCommentJob = viewModelScope.launch {
            // Brief settle delay so the first live frame is ready.
            delay(1_100L)
            while (ScreenShareHolder.state.value.isSharing && _uiState.value.settings.autoScreenComment) {
                if (userPausedAutoComment) {
                    delay(800L)
                    continue
                }
                val ui = _uiState.value
                val voice = voiceController.state.value
                val userActivelySpeaking = voice.phase == VoicePhase.LISTENING &&
                    voice.partialTranscript.isNotBlank()
                val busy = ui.isGenerating ||
                    voice.phase == VoicePhase.THINKING ||
                    voice.phase == VoicePhase.SPEAKING ||
                    userActivelySpeaking
                if (busy) {
                    delay(650L)
                    continue
                }

                // Respect guest limit without looping behind the sign-in wall.
                if (!ui.isSignedIn && ui.guestMessagesSent >= GUEST_FREE_MESSAGE_LIMIT) {
                    _uiState.update { it.copy(showSignInGate = true) }
                    break
                }

                val frame = ScreenShareHolder.state.value.latestFrame
                if (frame == null || frame.isRecycled) {
                    delay(650L)
                    continue
                }

                val currentSig = runCatching { computeFrameSignature(frame) }.getOrNull()
                val screenChanged = currentSig == null ||
                    com.example.data.screen.ScreenCommentTracker.hasMeaningfulChange(
                        previous = lastScreenSignature,
                        current = currentSig,
                    )
                val now = System.currentTimeMillis()
                val minIntervalMs = ui.settings.screenCommentIntervalSeconds.coerceIn(5, 20) * 1000L
                val minChangeIntervalMs = minOf(3_800L, minIntervalMs)
                val elapsed = if (lastAutoCommentFinishMs == 0L) Long.MAX_VALUE else now - lastAutoCommentFinishMs

                val shouldSpeakNow = com.example.data.screen.ScreenCommentTracker.shouldAutoComment(
                    isFirstComment = !hasSentFirstAutoComment,
                    elapsedSinceLastFinishMs = elapsed,
                    minIntervalMs = minIntervalMs,
                    minChangeIntervalMs = minChangeIntervalMs,
                    screenChanged = screenChanged,
                )
                if (!shouldSpeakNow) {
                    delay(800L)
                    continue
                }

                lastScreenSignature = currentSig
                hasSentFirstAutoComment = true

                // Pause idle mic before speaking so Mii AI won't record its own voice.
                if (voice.phase == VoicePhase.LISTENING && voice.partialTranscript.isBlank()) {
                    autoListenJob?.cancel()
                    autoListenJob = null
                    voiceController.stopAll()
                }

                runAutoScreenComment(frame)

                // Wait for generation + TTS playback to complete before starting the next cooldown.
                delay(500L)
                while (_uiState.value.isGenerating ||
                    voiceController.state.value.phase == VoicePhase.SPEAKING ||
                    voiceController.state.value.phase == VoicePhase.THINKING
                ) {
                    if (!ScreenShareHolder.state.value.isSharing || !_uiState.value.settings.autoScreenComment) break
                    delay(450L)
                }
                lastAutoCommentFinishMs = System.currentTimeMillis()
                delay(1_200L)
            }
        }
    }

    private fun stopAutoScreenCommentaryLoop() {
        autoScreenCommentJob?.cancel()
        autoScreenCommentJob = null
    }

    private fun computeFrameSignature(frame: Bitmap): IntArray? {
        if (frame.isRecycled) return null
        val tiny = Bitmap.createScaledBitmap(frame, 8, 8, false)
        return try {
            val pixels = IntArray(64)
            tiny.getPixels(pixels, 0, 8, 0, 0, 8, 8)
            com.example.data.screen.ScreenCommentTracker.computeLuminanceGrid(pixels)
        } finally {
            if (tiny !== frame) {
                tiny.recycle()
            }
        }
    }

    private fun runAutoScreenComment(frame: Bitmap) {
        if (!checkGuestGateOrConsume()) return
        val guidePrompt = buildString {
            append("You are freely watching and guiding the user's live shared Android screen — they didn't have to ask anything. ")
            append("Comment naturally in 1–2 short, clear spoken sentences about what's visibly on their screen right now. ")
            append("If they're in a music app (like BandLab or FL Studio Mobile), game, settings, or browser, point out the exact helpful next step or react to what changed. ")
            append("Be friendly, direct, and easy to follow out loud.")
            if (lastAutoCommentText.isNotBlank()) {
                val snippet = lastAutoCommentText.replace("\n", " ").take(120)
                append(" Don't repeat your previous remark: \"$snippet\".")
            }
        }
        voiceController.setThinking("Watching your screen...")
        runStreamingChat(
            prompt = guidePrompt,
            attachment = null,
            engine = _uiState.value.settings.engine,
            forceWebSearch = false,
            isVoiceMode = true,
            screenFrame = frame,
            insertUserBubble = false,
            isAutoScreenComment = true,
        )
    }

    fun stopVoiceAll() {
        userStoppedVoice = true
        userPausedAutoComment = true
        autoListenJob?.cancel()
        autoListenJob = null
        stopGeneration()
        voiceController.stopAll()
    }

    private fun maybeAutoRestartListening(delayMs: Long = 450L) {
        if (!_uiState.value.settings.autoMic) return
        if (_uiState.value.currentScreen != MiiScreen.VOICE) return
        if (userStoppedVoice) return
        autoListenJob?.cancel()
        autoListenJob = viewModelScope.launch {
            delay(delayMs)
            val s = _uiState.value
            val hasMic = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            val canListen = s.currentScreen == MiiScreen.VOICE &&
                s.settings.autoMic &&
                !userStoppedVoice &&
                !s.isGenerating &&
                (!s.showSignInGate || s.isSignedIn) &&
                hasMic &&
                voiceController.state.value.speechAvailable &&
                voiceController.state.value.phase == VoicePhase.IDLE
            if (canListen) {
                startVoiceListening()
            }
        }
    }

    fun updateSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 1.5f)
        _uiState.update { it.copy(settings = it.settings.copy(speechRate = clamped)) }
        persistSettings(_uiState.value.settings)
    }

    fun updateSpeechPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.35f)
        _uiState.update { it.copy(settings = it.settings.copy(speechPitch = clamped)) }
        persistSettings(_uiState.value.settings)
    }

    fun updateSmoothTyping(enabled: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(smoothTyping = enabled)) }
        persistSettings(_uiState.value.settings)
    }

    fun speakMessage(messageId: Long, rawText: String) {
        if (_uiState.value.speakingMessageId == messageId && voiceController.state.value.phase == VoicePhase.SPEAKING) {
            voiceController.stopAll()
            _uiState.update { it.copy(speakingMessageId = null) }
            return
        }
        val s = _uiState.value.settings
        _uiState.update { it.copy(speakingMessageId = messageId) }
        voiceController.speak(
            text = rawText,
            rate = s.speechRate,
            pitch = s.speechPitch,
            onDone = { _uiState.update { it.copy(speakingMessageId = null) } },
        )
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _uiState.update {
            it.copy(
                isGenerating = false,
                streamingMessageId = null,
                streamingDisplayText = "",
            )
        }
    }

    fun sendChatMessage(rawPrompt: String) {
        val attachment = _uiState.value.pendingAttachment
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() && attachment == null) return
        if (_uiState.value.isGenerating) return

        // Handle owner slash admin commands directly in chat for verified uwainporter341@gmail.com
        if (prompt.startsWith("/") && isOwnerAdminSlashCommand(prompt)) {
            runOwnerSlashCommandInChat(prompt)
            return
        }

        // Enforce 10-message guest gate before sending
        if (!checkGuestGateOrConsume()) return

        val isImageGen = _uiState.value.imageGenMode
        val forceSearch = _uiState.value.forceWebSearch
        val aspect = _uiState.value.imageAspect
        val engine = _uiState.value.settings.engine

        _uiState.update { it.copy(pendingAttachment = null, statusNotice = null) }

        if (isImageGen) {
            runImageGeneration(prompt.ifBlank { "A cool 3D Mii-inspired character illustration" }, attachment, aspect)
        } else {
            runStreamingChat(
                prompt = prompt,
                attachment = attachment,
                engine = engine,
                forceWebSearch = forceSearch,
                isVoiceMode = false,
                screenFrame = null,
            )
        }
    }

    private fun isOwnerAdminSlashCommand(prompt: String): Boolean {
        val cmd = prompt.removePrefix("/").substringBefore(" ").lowercase()
        return cmd in setOf("ban", "unban", "pardon", "kick", "limit", "limited", "unlimited", "unlimit", "giveall", "resetusage", "reset", "help", "admin")
    }

    private fun runOwnerSlashCommandInChat(rawCommand: String) {
        viewModelScope.launch {
            val convoId = ensureConversation("Admin Commands", _uiState.value.settings.engine.id)
            dao.insertMessage(
                MessageEntity(conversationId = convoId, role = "user", content = rawCommand)
            )
            val reply = if (!_uiState.value.isOwnerAdmin) {
                "Admin commands are locked to the verified owner account (uwainporter341@gmail.com). Sign in with that Google account to run moderation commands."
            } else {
                val clean = if (rawCommand.trim().equals("/admin", ignoreCase = true)) {
                    navigateTo(MiiScreen.ADMIN)
                    "Opening the Owner Admin Console..."
                } else {
                    ownerCommandHandler?.invoke(rawCommand)
                        ?: "Admin console isn't connected right now. Open Owner Admin Console from the sidebar."
                }
                clean
            }
            dao.insertMessage(
                MessageEntity(
                    conversationId = convoId,
                    role = "model",
                    content = reply,
                    modelLabel = "Owner Admin",
                )
            )
        }
    }

    fun regenerateLastResponse(targetModelMsg: MessageEntity) {
        if (_uiState.value.isGenerating) return
        val convoId = targetModelMsg.conversationId
        viewModelScope.launch {
            val all = dao.getMessagesForConversation(convoId)
            val idx = all.indexOfFirst { it.id == targetModelMsg.id }
            val userMsg = if (idx > 0) all.subList(0, idx).lastOrNull { it.role == "user" } else null
            if (userMsg == null) return@launch
            dao.deleteMessage(targetModelMsg.id)
            runStreamingChat(
                prompt = userMsg.content,
                attachment = userMsg.imageUri?.let { uri ->
                    MakiAttachment(
                        uri = uri,
                        kind = when (userMsg.attachmentType) {
                            "video" -> MakiAttachmentKind.VIDEO
                            "audio" -> MakiAttachmentKind.AUDIO
                            else -> MakiAttachmentKind.IMAGE
                        },
                        mimeType = userMsg.attachmentMimeType,
                    )
                },
                engine = _uiState.value.settings.engine,
                forceWebSearch = _uiState.value.forceWebSearch,
                isVoiceMode = userMsg.isVoice,
                screenFrame = null,
                insertUserBubble = false,
            )
        }
    }

    fun sendVoicePrompt(spokenText: String, includeLiveScreen: Boolean) {
        val prompt = spokenText.trim()
        if (prompt.isEmpty()) return
        if (!checkGuestGateOrConsume()) {
            autoListenJob?.cancel()
            autoListenJob = null
            voiceController.stopAll()
            return
        }
        autoListenJob?.cancel()
        autoListenJob = null
        stopGeneration()
        voiceController.setThinking(prompt)
        val liveFrame: Bitmap? = if (includeLiveScreen && ScreenShareHolder.state.value.isSharing) {
            ScreenShareHolder.state.value.latestFrame
        } else {
            null
        }
        runStreamingChat(
            prompt = prompt,
            attachment = null,
            engine = _uiState.value.settings.engine,
            forceWebSearch = false,
            isVoiceMode = true,
            screenFrame = liveFrame,
        )
    }

    fun commentOnLiveScreen() {
        val frame = ScreenShareHolder.state.value.latestFrame
        if (!ScreenShareHolder.state.value.isSharing || frame == null || frame.isRecycled) {
            _uiState.update { it.copy(statusNotice = "Start live screen sharing first so I can see your screen.") }
            return
        }
        userPausedAutoComment = false
        userStoppedVoice = false
        sendVoicePrompt(
            spokenText = "Look at what's currently on my screen and react naturally — point out anything interesting, funny, or useful to guide me.",
            includeLiveScreen = true,
        )
    }

    private fun runImageGeneration(
        prompt: String,
        referenceImage: MakiAttachment?,
        aspect: MakiImageAspect,
    ) {
        activeGenerationJob = viewModelScope.launch {
            val engine = _uiState.value.settings.engine
            val convoId = ensureConversation(prompt, engine.id)
            val userMsgId = dao.insertMessage(
                MessageEntity(
                    conversationId = convoId,
                    role = "user",
                    content = "Generate image: $prompt",
                    imageUri = referenceImage?.takeIf { it.kind == MakiAttachmentKind.IMAGE }?.uri,
                    attachmentType = referenceImage?.takeIf { it.kind == MakiAttachmentKind.IMAGE }?.kind?.id,
                )
            )
            cloudSync.syncMessage(convoId, userMsgId, "user", "Generate image: $prompt", engine.displayName, false)

            val placeholderId = dao.insertMessage(
                MessageEntity(
                    conversationId = convoId,
                    role = "model",
                    content = "Generating image...",
                    modelLabel = "MAKI V2 · Image Gen",
                )
            )
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingMessageId = placeholderId,
                    streamingDisplayText = "Creating your image...",
                )
            }
            try {
                val result = aiProvider.generateImage(
                    prompt = prompt,
                    sourceImageUri = referenceImage?.takeIf { it.kind == MakiAttachmentKind.IMAGE }?.uri,
                    aspect = aspect,
                )
                // Save image message cleanly with local file URI
                dao.deleteMessage(placeholderId)
                val savedId = dao.insertMessage(
                    MessageEntity(
                        conversationId = convoId,
                        role = "model",
                        content = "Here's your image for: $prompt",
                        modelLabel = result.modelLabel,
                        imageUri = result.localFileUri,
                        attachmentType = "image",
                        attachmentMimeType = "image/png",
                    )
                )
                dao.touchConversation(convoId, engine.id, System.currentTimeMillis())
                cloudSync.syncMessage(convoId, savedId, "assistant", "Generated image: $prompt", result.modelLabel, false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = aiProvider.formatUserError(e)
                dao.updateMessageContent(placeholderId, errText, "MAKI V2 · Image Gen", isError = true)
            } finally {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingMessageId = null,
                        streamingDisplayText = "",
                    )
                }
            }
        }
    }

    private fun runStreamingChat(
        prompt: String,
        attachment: MakiAttachment?,
        engine: MakiEngineOption,
        forceWebSearch: Boolean,
        isVoiceMode: Boolean,
        screenFrame: Bitmap?,
        insertUserBubble: Boolean = true,
        isAutoScreenComment: Boolean = false,
    ) {
        activeGenerationJob = viewModelScope.launch {
            val titleHint = prompt.ifBlank { attachment?.kind?.label ?: "New chat" }
            val convoId = ensureConversation(titleHint, engine.id)

            val history = dao.getMessagesForConversation(convoId).map {
                MakiConversationTurn(role = it.role, text = it.content)
            }

            if (insertUserBubble) {
                val userMsgId = dao.insertMessage(
                    MessageEntity(
                        conversationId = convoId,
                        role = "user",
                        content = prompt.ifBlank { "[Attached ${attachment?.kind?.label ?: "file"}]" },
                        imageUri = attachment?.uri,
                        attachmentType = attachment?.kind?.id,
                        attachmentMimeType = attachment?.mimeType,
                        isVoice = isVoiceMode,
                    )
                )
                cloudSync.syncMessage(convoId, userMsgId, "user", prompt, engine.displayName, isVoiceMode)
            }

            val modelMsgId = dao.insertMessage(
                MessageEntity(
                    conversationId = convoId,
                    role = "model",
                    content = "",
                    modelLabel = engine.displayName,
                    isVoice = isVoiceMode,
                )
            )

            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingMessageId = modelMsgId,
                    streamingDisplayText = "",
                )
            }

            val rawBuffer = AtomicReference("")
            val streamFinished = java.util.concurrent.atomic.AtomicBoolean(false)
            val smoothTyping = _uiState.value.settings.smoothTyping && !isVoiceMode

            // Separate non-blocking display ticker for comfortable reading-speed reveal
            val revealJob = launch {
                var shownLen = 0
                while (true) {
                    val target = rawBuffer.get()
                    if (shownLen < target.length) {
                        val backlog = target.length - shownLen
                        val step = when {
                            !smoothTyping -> backlog
                            backlog > 180 -> 14
                            backlog > 80 -> 7
                            backlog > 28 -> 4
                            else -> 2
                        }
                        shownLen = (shownLen + step).coerceAtMost(target.length)
                        val slice = com.example.data.music.MiiBeatEngine.stripStreamingBeatTag(
                            target.substring(0, shownLen)
                        )
                        _uiState.update { it.copy(streamingDisplayText = slice) }
                        if (isVoiceMode) voiceController.updateStreamingResponse(slice)
                        delay(if (smoothTyping) 24L else 10L)
                    } else if (streamFinished.get()) {
                        break
                    } else {
                        delay(30L)
                    }
                }
            }

            try {
                val result = aiProvider.streamResponse(
                    engine = engine,
                    history = history,
                    prompt = prompt,
                    attachment = attachment,
                    screenFrame = screenFrame,
                    forceWebSearch = forceWebSearch,
                    isVoiceMode = isVoiceMode,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    onPartial = { accumulated, engineUsed, sources ->
                        rawBuffer.set(accumulated)
                        if (sources.isNotEmpty()) {
                            _uiState.update { s ->
                                s.copy(activeSourcesByMsgId = s.activeSourcesByMsgId + (modelMsgId to sources))
                            }
                        }
                        if (engineUsed != engine) {
                            _uiState.update { s -> s.copy(statusNotice = "Switched to ${engineUsed.displayName} for speed") }
                        }
                    },
                )
                rawBuffer.set(result.text)
                streamFinished.set(true)
                revealJob.join()

                val parsedBeat = beatEngine.parseAndApplyAiBeat(result.text)
                val cleanFinalText = parsedBeat.cleanText
                val finalLabel = if (result.usedFallback) "${result.usedEngine.displayName} (fallback)" else result.usedEngine.displayName
                dao.updateMessageContent(modelMsgId, cleanFinalText, finalLabel, isError = false)
                dao.touchConversation(convoId, result.usedEngine.id, System.currentTimeMillis())
                if (parsedBeat.preset != null) {
                    _uiState.update { s ->
                        s.copy(statusNotice = "Loaded AI beat \"${parsedBeat.preset.name}\" (${parsedBeat.preset.bpm} BPM) in Beat Maker")
                    }
                }
                if (result.sources.isNotEmpty()) {
                    _uiState.update { s ->
                        s.copy(activeSourcesByMsgId = s.activeSourcesByMsgId + (modelMsgId to result.sources))
                    }
                }
                cloudSync.syncMessage(convoId, modelMsgId, "assistant", cleanFinalText, finalLabel, isVoiceMode)

                if (isAutoScreenComment) {
                    lastAutoCommentText = cleanFinalText
                    lastAutoCommentFinishMs = System.currentTimeMillis()
                }
                if (isVoiceMode) {
                    val s = _uiState.value.settings
                    voiceController.speak(
                        text = cleanFinalText,
                        rate = s.speechRate,
                        pitch = s.speechPitch,
                        onDone = {
                            if (isAutoScreenComment) {
                                lastAutoCommentFinishMs = System.currentTimeMillis()
                            }
                            maybeAutoRestartListening(delayMs = 450L)
                        },
                    )
                }
            } catch (e: CancellationException) {
                streamFinished.set(true)
                revealJob.cancel()
                val partial = rawBuffer.get()
                if (partial.isNotBlank()) {
                    dao.updateMessageContent(modelMsgId, partial, engine.displayName, isError = false)
                } else {
                    dao.deleteMessage(modelMsgId)
                }
                throw e
            } catch (e: Exception) {
                streamFinished.set(true)
                revealJob.cancel()
                val errText = aiProvider.formatUserError(e)
                dao.updateMessageContent(modelMsgId, errText, engine.displayName, isError = true)
                if (isVoiceMode) voiceController.setError(errText)
            } finally {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingMessageId = null,
                        streamingDisplayText = "",
                    )
                }
            }
        }
    }

    fun runMusicStudioTask(mode: String, genre: String, topic: String) {
        val clean = topic.trim()
        if (clean.isEmpty() || _uiState.value.isMusicRunning) return
        if (!checkGuestGateOrConsume()) return
        activeMusicJob?.cancel()
        activeMusicJob = viewModelScope.launch {
            _uiState.update { it.copy(isMusicRunning = true, musicError = null, musicPromptResult = "") }
            try {
                val beatContext = beatEngine.state.value.formatPatternForPrompt()
                val isCryy = genre.equals("Cryy", ignoreCase = true) ||
                    clean.contains("cryy", ignoreCase = true) ||
                    clean.contains("iketchumall", ignoreCase = true) ||
                    clean.contains("wittyyy", ignoreCase = true) ||
                    clean.contains("kaisani", ignoreCase = true)
                val prompt = buildString {
                    when (mode) {
                        "Vocal Coach" -> {
                            appendLine("[PRO VOCAL COACH — Target Style: $genre]")
                            appendLine("User vocal question / goal:")
                            appendLine(clean)
                            appendLine("Teach step-by-step how to sing cleanly, on pitch, and WITHOUT unwanted voice cracks: diagnose likely tension/register causes, explain diaphragmatic breath support & smooth mixed-voice passaggio transitions, give 3 practical daily drills (with reps and how it should feel), and include tips tailored to $genre.")
                        }
                        "DAW Tutor" -> {
                            appendLine("[MOBILE & PC MUSIC APP TUTOR — Genre Focus: $genre]")
                            appendLine("User question / app:")
                            appendLine(clean)
                            appendLine("Give crystal-clear, numbered, tap-by-tap instructions for BandLab Mobile, FL Studio Mobile, and/or FL Studio PC / other PC DAWs as requested — exact menus, track setup, AutoPitch/EQ/Comp/Reverb chains, 808 glides, sidechaining, and export settings.")
                        }
                        "Fix My Lyrics" -> {
                            appendLine("[HUMAN LYRIC EDITOR — Genre: $genre | Active BPM: ${beatEngine.state.value.bpm}]")
                            appendLine("User draft lyrics:")
                            appendLine(clean)
                            appendLine("Critique syllable flow, rhythm, and clichés honestly, then provide a tighter human-sounding rewrite matched to ${beatEngine.state.value.bpm} BPM.")
                        }
                        else -> {
                            appendLine("[FULL TRACK: AI BEAT + LYRICS — Mode: $mode | Genre: $genre]")
                            appendLine("Current Beat Maker state (replace with your new custom beat!):")
                            appendLine(beatContext)
                            if (isCryy) {
                                appendLine("STYLE TARGET — CRYY GENRE (credited to iketchumall_ on TikTok, wittyyy, and kaisani):")
                                appendLine("- Blend fast bouncy electronic/Jersey-club-style percussion (145–165 BPM, sweet spot 152 BPM) with melancholic, atmospheric emo-pluggnb minor chords and shimmering synths.")
                                appendLine("- Write emotional, raw, late-night relatable hooks and tight melodic phrasing locked to the bouncy kick/808 pocket, with subtle cues like (pitched up), (soft falsetto), or (reverb tail).")
                                appendLine("- Never copy copyrighted lyrics or invent fake songs for those artists.")
                            }
                            appendLine("User request / vibe:")
                            appendLine(clean)
                            appendLine("1. Write original, human-sounding lyrics with zero AI clichés and exact syllable flow locked to the beat's BPM.")
                            appendLine("2. Include key, scale, chord progression, arrangement, and quick BandLab Mobile / FL Studio Mobile recreation tips.")
                            appendLine("3. MANDATORY: End on the final line with a real playable 16-step beat directive so Mii AI's Beat Maker loads your beat automatically:")
                            appendLine("[[BEAT_SPEC:name=Short Beat Name;bpm=152;swing=0.06;root=69.3;kick=x...x...x..x..x.;snare=....x.......x...;hat=x.xxx.xxx.xxxxx.;open=......x.......x.;bass=x...x...x..x..x.]]")
                            appendLine("(Every row must be exactly 16 characters of `x` and `.`, tailored freshly to this $genre track!)")
                        }
                    }
                }
                val res = aiProvider.streamResponse(
                    engine = _uiState.value.settings.engine,
                    history = emptyList(),
                    prompt = prompt,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    onPartial = { partial, _, _ ->
                        val cleaned = com.example.data.music.MiiBeatEngine.stripStreamingBeatTag(partial)
                        _uiState.update { it.copy(musicPromptResult = cleaned) }
                    },
                )
                val parsedBeat = beatEngine.parseAndApplyAiBeat(res.text)
                _uiState.update {
                    it.copy(
                        musicPromptResult = parsedBeat.cleanText,
                        isMusicRunning = false,
                        statusNotice = parsedBeat.preset?.let { b ->
                            "AI beat loaded: ${b.name} (${b.bpm} BPM)"
                        } ?: it.statusNotice,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(musicError = aiProvider.formatUserError(e), isMusicRunning = false) }
            }
        }
    }

    fun runCodeStudioTask(mode: String, input: String) {
        val clean = input.trim()
        if (clean.isEmpty() || _uiState.value.isCodeRunning) return
        activeCodeJob?.cancel()
        activeCodeJob = viewModelScope.launch {
            _uiState.update { it.copy(isCodeRunning = true, codeError = null, codePromptResult = "") }
            try {
                val prompt = "[$mode mode — MAKI V2 Developer Studio]\n$clean\nProvide clean, runnable, well-structured code and concise explanations."
                val res = aiProvider.streamResponse(
                    engine = _uiState.value.settings.engine,
                    history = emptyList(),
                    prompt = prompt,
                    onPartial = { partial, _, _ ->
                        _uiState.update { it.copy(codePromptResult = partial) }
                    },
                )
                _uiState.update { it.copy(codePromptResult = res.text, isCodeRunning = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(codeError = aiProvider.formatUserError(e), isCodeRunning = false) }
            }
        }
    }

    fun saveGeneratedImageToGallery(localFileUri: String) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(localFileUri)
                    val inputStream = if (uri.scheme == "file") {
                        File(uri.path ?: return@runCatching false).inputStream()
                    } else {
                        appContext.contentResolver.openInputStream(uri) ?: return@runCatching false
                    }
                    val filename = "MiiAI_${System.currentTimeMillis()}.png"
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MiiAI")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val resolver = appContext.contentResolver
                    val outUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    resolver.openOutputStream(outUri)?.use { out ->
                        inputStream.use { it.copyTo(out) }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(outUri, values, null, null)
                    }
                    true
                }.getOrDefault(false)
            }
            Toast.makeText(
                appContext,
                if (saved) "Saved to Pictures/MiiAI" else "Could not save image",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private suspend fun ensureConversation(firstPrompt: String, modelId: String): Long {
        activeConvoIdFlow.value?.let { return it }
        val cleanTitle = firstPrompt.replace("\n", " ").trim().take(48).ifBlank { "New chat" }
        val newId = dao.insertConversation(
            ConversationEntity(
                title = cleanTitle,
                modelId = modelId,
            )
        )
        activeConvoIdFlow.value = newId
        _uiState.update { it.copy(activeConversationId = newId) }
        cloudSync.syncConversation(newId, cleanTitle, modelId)
        return newId
    }

    private fun loadSettings(): MiiSettingsState = MiiSettingsState(
        engine = MakiEngineOption.fromId(prefs.getString("engine_id", MakiEngineOption.MAKI_V2.id) ?: MakiEngineOption.MAKI_V2.id),
        autoSpeak = prefs.getBoolean("auto_speak", true),
        autoMic = prefs.getBoolean("auto_mic", true),
        autoScreenComment = prefs.getBoolean("auto_screen_comment", true),
        screenCommentIntervalSeconds = prefs.getInt("screen_comment_interval_sec", 8).coerceIn(5, 20),
        speechRate = prefs.getFloat("speech_rate", 1.0f),
        speechPitch = prefs.getFloat("speech_pitch", 0.96f),
        smoothTyping = prefs.getBoolean("smooth_typing", true),
    )

    private fun persistSettings(s: MiiSettingsState) {
        prefs.edit()
            .putString("engine_id", s.engine.id)
            .putBoolean("auto_speak", s.autoSpeak)
            .putBoolean("auto_mic", s.autoMic)
            .putBoolean("auto_screen_comment", s.autoScreenComment)
            .putInt("screen_comment_interval_sec", s.screenCommentIntervalSeconds)
            .putFloat("speech_rate", s.speechRate)
            .putFloat("speech_pitch", s.speechPitch)
            .putBoolean("smooth_typing", s.smoothTyping)
            .apply()
        viewModelScope.launch {
            cloudSync.syncPreferences(s.engine.id, s.autoSpeak, s.speechRate, s.speechPitch, s.smoothTyping)
        }
    }

    override fun onCleared() {
        autoListenJob?.cancel()
        stopAutoScreenCommentaryLoop()
        stopGeneration()
        activeCodeJob?.cancel()
        activeMusicJob?.cancel()
        beatEngine.release()
        voiceController.release()
        super.onCleared()
    }
}
