package com.example.ui.mii

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.maki.MakiAttachment
import com.example.data.ai.maki.MakiAttachmentKind
import com.example.data.ai.maki.MakiEngineOption
import com.example.data.ai.maki.MakiImageAspect
import com.example.data.ai.maki.MakiWebSource
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiiChatScreen(
    uiState: MiiUiState,
    conversations: List<ConversationEntity>,
    messages: List<MessageEntity>,
    isOwnerAdmin: Boolean,
    userEmail: String?,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onRenameConversation: (Long, String) -> Unit,
    onSearchHistory: (String) -> Unit,
    onSelectEngine: (MakiEngineOption) -> Unit,
    onAttach: (MakiAttachment?) -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleImageGen: () -> Unit,
    onSelectAspect: (MakiImageAspect) -> Unit,
    onSpeakMessage: (Long, String) -> Unit,
    onRegenerateMessage: (MessageEntity) -> Unit,
    onFeedback: (Long, Int) -> Unit,
    onSaveGeneratedImage: (String) -> Unit,
    onNavigate: (MiiScreen) -> Unit,
    onDismissNotice: () -> Unit,
    onOpenSignInGate: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showEngineMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttach(MakiAttachment(uri = uri.toString(), kind = MakiAttachmentKind.IMAGE, mimeType = "image/*", displayName = "Photo"))
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "video/mp4"
            onAttach(MakiAttachment(uri = uri.toString(), kind = MakiAttachmentKind.VIDEO, mimeType = mime, displayName = "Video"))
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val mime = context.contentResolver.getType(uri) ?: "audio/mpeg"
            onAttach(MakiAttachment(uri = uri.toString(), kind = MakiAttachmentKind.AUDIO, mimeType = mime, displayName = "Audio clip"))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onAttach(MakiAttachment(uri = uri.toString(), kind = MakiAttachmentKind.IMAGE, mimeType = "image/jpeg", displayName = "Camera photo"))
        }
    }

    val filteredConversations = remember(conversations, uiState.historySearchQuery) {
        val q = uiState.historySearchQuery.trim()
        if (q.isEmpty()) conversations else conversations.filter { it.title.contains(q, ignoreCase = true) }
    }

    LaunchedEffect(messages.size, uiState.streamingDisplayText.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MiiPalette.Sidebar,
                drawerContentColor = MiiPalette.TextPrimary,
                modifier = Modifier.width(304.dp),
            ) {
                MiiDrawerContent(
                    conversations = filteredConversations,
                    activeId = uiState.activeConversationId,
                    searchQuery = uiState.historySearchQuery,
                    isOwnerAdmin = isOwnerAdmin,
                    userEmail = userEmail,
                    onSearchChange = onSearchHistory,
                    onNewChat = {
                        onNewChat()
                        scope.launch { drawerState.close() }
                    },
                    onSelectConvo = { id ->
                        onSelectConversation(id)
                        scope.launch { drawerState.close() }
                    },
                    onRenameRequest = { convo ->
                        renameTarget = convo
                        renameDraft = convo.title
                    },
                    onDeleteConvo = onDeleteConversation,
                    onNavigate = { target ->
                        onNavigate(target)
                        scope.launch { drawerState.close() }
                    },
                )
            }
        },
    ) {
        Scaffold(
            containerColor = MiiPalette.Background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Top Bar (ChatGPT mobile style + transparent Mii logo)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("drawer_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Open menu",
                            tint = MiiPalette.TextPrimary,
                        )
                    }

                    MiiCharacterLogo(size = 28.dp)
                    Spacer(Modifier.width(8.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = MiiPalette.Surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MiiPalette.Border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showEngineMenu = true }
                                .testTag("engine_selector_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = uiState.settings.engine.shortName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MiiPalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Choose AI model",
                                    tint = MiiPalette.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showEngineMenu,
                            onDismissRequest = { showEngineMenu = false },
                            containerColor = MiiPalette.SurfaceElevated,
                        ) {
                            MakiEngineOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = option.displayName,
                                                fontWeight = if (option == uiState.settings.engine) FontWeight.Bold else FontWeight.Medium,
                                                color = MiiPalette.TextPrimary,
                                            )
                                            Text(
                                                text = option.tagline,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MiiPalette.TextSecondary,
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectEngine(option)
                                        showEngineMenu = false
                                    },
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("top_new_chat_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "New chat",
                            tint = MiiPalette.TextPrimary,
                        )
                    }
                }

                // Required permanent creator message
                MiiCreatorBanner()

                // Optional transient notice banner (e.g., fallback switch or cleared history)
                AnimatedVisibility(visible = !uiState.statusNotice.isNullOrBlank()) {
                    Surface(
                        color = MiiPalette.SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                        ) {
                            Text(
                                text = uiState.statusNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MiiPalette.TextSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = onDismissNotice) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss notice",
                                    tint = MiiPalette.TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Conversation or Welcome Empty State
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (messages.isEmpty()) {
                        MiiWelcomeView(
                            onStarterClick = { starter ->
                                onSend(starter)
                            },
                            onOpenVoice = { onNavigate(MiiScreen.VOICE) },
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp),
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isStreamingThis = uiState.isGenerating && uiState.streamingMessageId == msg.id
                                val displayText = if (isStreamingThis) uiState.streamingDisplayText else msg.content
                                val sources = uiState.activeSourcesByMsgId[msg.id].orEmpty()
                                val feedback = uiState.feedbackByMsgId[msg.id] ?: 0

                                if (msg.role == "user") {
                                    MiiUserBubble(msg = msg)
                                } else {
                                    MiiAssistantRow(
                                        msg = msg,
                                        displayText = displayText,
                                        isStreaming = isStreamingThis,
                                        isSpeaking = uiState.speakingMessageId == msg.id,
                                        sources = sources,
                                        feedback = feedback,
                                        onCopy = {
                                            copyTextToClipboard(context, "Mii AI", displayText)
                                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                        },
                                        onSpeak = { onSpeakMessage(msg.id, displayText) },
                                        onRegenerate = { onRegenerateMessage(msg) },
                                        onFeedback = { v -> onFeedback(msg.id, v) },
                                        onSaveImage = { uri -> onSaveGeneratedImage(uri) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle Guest counter pill or Owner Admin slash-command hint
                if (!uiState.isSignedIn) {
                    val left = (GUEST_FREE_MESSAGE_LIMIT - uiState.guestMessagesSent).coerceAtLeast(0)
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                    ) {
                        Surface(
                            color = MiiPalette.SurfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (left <= 2) MiiPalette.SendRed else MiiPalette.Border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenSignInGate)
                                .testTag("guest_limit_pill"),
                        ) {
                            Text(
                                text = "$left/$GUEST_FREE_MESSAGE_LIMIT guest messages left · Tap to sign in",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (left <= 2) MiiPalette.ErrorRed else MiiPalette.TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                } else if (uiState.isOwnerAdmin) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "Owner recognized · Type /help or /admin for moderation commands",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiiPalette.TextMuted,
                        )
                    }
                }

                // Active attachment / mode chips above composer
                MiiComposerModeRow(
                    attachment = uiState.pendingAttachment,
                    webSearch = uiState.forceWebSearch,
                    imageGen = uiState.imageGenMode,
                    imageAspect = uiState.imageAspect,
                    onClearAttachment = { onAttach(null) },
                    onToggleWebSearch = onToggleWebSearch,
                    onToggleImageGen = onToggleImageGen,
                    onSelectAspect = onSelectAspect,
                )

                // Floating ChatGPT-style Composer
                Surface(
                    color = MiiPalette.Surface,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, MiiPalette.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        IconButton(
                            onClick = { showAttachSheet = true },
                            modifier = Modifier.testTag("attach_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Attach or choose mode",
                                tint = MiiPalette.TextPrimary,
                            )
                        }

                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = when {
                                        uiState.imageGenMode -> "Describe the image to create..."
                                        uiState.forceWebSearch -> "Ask and search the web..."
                                        else -> "Message Mii AI..."
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MiiPalette.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MiiPalette.TextPrimary),
                                cursorBrush = SolidColor(MiiPalette.SendRed),
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_input_field"),
                            )
                        }

                        IconButton(
                            onClick = { onNavigate(MiiScreen.VOICE) },
                            modifier = Modifier.testTag("composer_voice_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = "Open voice mode",
                                tint = MiiPalette.TextSecondary,
                            )
                        }

                        MiiRedSendButton(
                            enabled = inputText.isNotBlank() || uiState.pendingAttachment != null,
                            isGenerating = uiState.isGenerating,
                            onSend = {
                                val toSend = inputText
                                inputText = ""
                                onSend(toSend)
                            },
                            onStop = onStop,
                        )
                    }
                }
            }
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = MiiPalette.SurfaceElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
            ) {
                Text(
                    text = "Add to message",
                    style = MaterialTheme.typography.titleMedium,
                    color = MiiPalette.TextPrimary,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AttachOptionTile(Icons.Filled.Image, "Photo", Modifier.weight(1f)) {
                        showAttachSheet = false
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    AttachOptionTile(Icons.Filled.CameraAlt, "Camera", Modifier.weight(1f)) {
                        showAttachSheet = false
                        runCatching {
                            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                            val file = File(dir, "mii_cam_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        }.onFailure {
                            Toast.makeText(context, "Camera unavailable on this device", Toast.LENGTH_SHORT).show()
                        }
                    }
                    AttachOptionTile(Icons.Filled.VideoFile, "Video", Modifier.weight(1f)) {
                        showAttachSheet = false
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AttachOptionTile(Icons.Filled.AudioFile, "Audio", Modifier.weight(1f)) {
                        showAttachSheet = false
                        audioPicker.launch(arrayOf("audio/*"))
                    }
                    AttachOptionTile(
                        icon = Icons.Filled.Language,
                        label = if (uiState.forceWebSearch) "Search ON" else "Web Search",
                        modifier = Modifier.weight(1f),
                        highlighted = uiState.forceWebSearch,
                    ) {
                        showAttachSheet = false
                        onToggleWebSearch()
                    }
                    AttachOptionTile(
                        icon = Icons.Filled.AutoAwesome,
                        label = if (uiState.imageGenMode) "Create ON" else "Create Image",
                        modifier = Modifier.weight(1f),
                        highlighted = uiState.imageGenMode,
                    ) {
                        showAttachSheet = false
                        onToggleImageGen()
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MiiPalette.SurfaceElevated,
            title = { Text("Rename chat", color = MiiPalette.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("Title") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameConversation(target.id, renameDraft)
                        renameTarget = null
                    },
                ) { Text("Save", color = MiiPalette.SendRed) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun MiiDrawerContent(
    conversations: List<ConversationEntity>,
    activeId: Long?,
    searchQuery: String,
    isOwnerAdmin: Boolean,
    userEmail: String?,
    onSearchChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectConvo: (Long) -> Unit,
    onRenameRequest: (ConversationEntity) -> Unit,
    onDeleteConvo: (Long) -> Unit,
    onNavigate: (MiiScreen) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            MiiCharacterLogo(size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Mii AI", style = MaterialTheme.typography.titleMedium, color = MiiPalette.TextPrimary)
                Text("MAKI V2 Engine", style = MaterialTheme.typography.labelSmall, color = MiiPalette.TextMuted)
            }
        }

        Spacer(Modifier.height(10.dp))

        // New Chat Button
        Surface(
            color = MiiPalette.SurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MiiPalette.Border),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onNewChat)
                .testTag("drawer_new_chat_button"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = MiiPalette.TextPrimary, modifier = Modifier.size(18.dp))
                Text("New chat", style = MaterialTheme.typography.labelLarge, color = MiiPalette.TextPrimary)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search History
        Surface(
            color = MiiPalette.Surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = MiiPalette.TextMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Search chats", style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextMuted)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = MiiPalette.TextPrimary),
                        cursorBrush = SolidColor(MiiPalette.SendRed),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Recent Chats",
            style = MaterialTheme.typography.labelSmall,
            color = MiiPalette.TextMuted,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (conversations.isEmpty()) {
                item {
                    Text(
                        text = "No conversations yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MiiPalette.TextMuted,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                items(conversations, key = { it.id }) { convo ->
                    val selected = convo.id == activeId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) MiiPalette.SurfaceElevated else MiiPalette.Sidebar)
                            .clickable { onSelectConvo(convo.id) }
                            .padding(start = 12.dp, end = 2.dp),
                    ) {
                        Text(
                            text = convo.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) MiiPalette.TextPrimary else MiiPalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 12.dp),
                        )
                        IconButton(onClick = { onRenameRequest(convo) }) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Rename chat",
                                tint = MiiPalette.TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(onClick = { onDeleteConvo(convo.id) }) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Delete chat",
                                tint = MiiPalette.TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MiiPalette.Border, modifier = Modifier.padding(vertical = 8.dp))

        DrawerNavItem(Icons.Filled.Mic, "Voice & Live Screen") { onNavigate(MiiScreen.VOICE) }
        DrawerNavItem(Icons.Filled.MusicNote, "Lyrics & Beat Studio") { onNavigate(MiiScreen.MUSIC_STUDIO) }
        DrawerNavItem(Icons.Filled.Code, "Code & AI Studio") { onNavigate(MiiScreen.CODE_STUDIO) }
        DrawerNavItem(Icons.Filled.Settings, "Settings") { onNavigate(MiiScreen.SETTINGS) }
        DrawerNavItem(Icons.Filled.Person, userEmail?.substringBefore("@") ?: "Profile & Creator") {
            onNavigate(MiiScreen.PROFILE)
        }
        if (isOwnerAdmin) {
            DrawerNavItem(Icons.Filled.AdminPanelSettings, "Owner Admin Console") {
                onNavigate(MiiScreen.ADMIN)
            }
        }
    }
}

@Composable
private fun DrawerNavItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MiiPalette.TextSecondary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MiiPalette.TextPrimary)
    }
}

@Composable
private fun MiiWelcomeView(
    onStarterClick: (String) -> Unit,
    onOpenVoice: () -> Unit,
) {
    val starters = listOf(
        "Write a real human rap verse & 140 BPM trap beat",
        "Find apps to animate a Mii with expressions & export video",
        "Watch & summarize a YouTube video about Wii Sports",
        "Search iketchumall_ music production",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .padding(horizontal = 24.dp),
    ) {
        MiiCharacterLogo(size = 84.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "What are we cooking today?",
            style = MaterialTheme.typography.headlineMedium,
            color = MiiPalette.TextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.mii_welcome_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MiiPalette.TextSecondary,
        )
        Spacer(Modifier.height(22.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            starters.forEach { prompt ->
                Surface(
                    color = MiiPalette.Surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MiiPalette.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onStarterClick(prompt) },
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiiPalette.TextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Surface(
                color = MiiPalette.BannerBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MiiPalette.BannerBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenVoice),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, tint = MiiPalette.SendRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start Voice Mode or Share Screen", style = MaterialTheme.typography.labelLarge, color = MiiPalette.TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun MiiUserBubble(msg: MessageEntity) {
    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (!msg.imageUri.isNullOrBlank()) {
            when (msg.attachmentType) {
                "image" -> AsyncImage(
                    model = Uri.parse(msg.imageUri),
                    contentDescription = "Attached image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .size(width = 200.dp, height = 150.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
                "video" -> AttachmentBadgeChip(Icons.Filled.VideoFile, "Video attached")
                "audio" -> AttachmentBadgeChip(Icons.Filled.AudioFile, "Audio attached")
            }
        }
        Surface(
            color = MiiPalette.UserBubble,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(
                text = msg.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MiiPalette.TextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun AttachmentBadgeChip(icon: ImageVector, label: String) {
    Surface(
        color = MiiPalette.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MiiPalette.Border),
        modifier = Modifier.padding(bottom = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MiiPalette.LinkBlue, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MiiPalette.TextPrimary)
        }
    }
}

@Composable
private fun MiiAssistantRow(
    msg: MessageEntity,
    displayText: String,
    isStreaming: Boolean,
    isSpeaking: Boolean,
    sources: List<MakiWebSource>,
    feedback: Int,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onFeedback: (Int) -> Unit,
    onSaveImage: (String) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Spinning Mii character beside active response; stops smoothly when done
        MiiSpinningTypingIndicator(
            isSpinning = isStreaming,
            size = 26.dp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            if (!msg.imageUri.isNullOrBlank() && msg.attachmentType == "image") {
                MiiGeneratedImageCard(
                    imageUri = msg.imageUri,
                    caption = displayText,
                    onSave = { onSaveImage(msg.imageUri) },
                )
            } else if (displayText.isBlank() && isStreaming) {
                Text(
                    text = "Thinking...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiiPalette.TextMuted,
                )
            } else {
                MiiRichMarkdownText(
                    markdown = displayText,
                    textColor = if (msg.isError) MiiPalette.ErrorRed else MiiPalette.TextPrimary,
                )
            }

            if (sources.isNotEmpty()) {
                MiiSourceChipsRow(sources = sources)
            }

            if (!isStreaming && displayText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy message", tint = MiiPalette.TextMuted, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onSpeak) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Read aloud without emojis",
                            tint = if (isSpeaking) MiiPalette.SendRed else MiiPalette.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onRegenerate) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Regenerate response", tint = MiiPalette.TextMuted, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = { onFeedback(1) }) {
                        Icon(
                            if (feedback == 1) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = "Like response",
                            tint = if (feedback == 1) MiiPalette.LiveGreen else MiiPalette.TextMuted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    IconButton(onClick = { onFeedback(-1) }) {
                        Icon(
                            if (feedback == -1) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                            contentDescription = "Dislike response",
                            tint = if (feedback == -1) MiiPalette.ErrorRed else MiiPalette.TextMuted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = msg.modelLabel.ifBlank { "MAKI V2" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MiiPalette.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiiComposerModeRow(
    attachment: MakiAttachment?,
    webSearch: Boolean,
    imageGen: Boolean,
    imageAspect: MakiImageAspect,
    onClearAttachment: () -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleImageGen: () -> Unit,
    onSelectAspect: (MakiImageAspect) -> Unit,
) {
    if (attachment == null && !webSearch && !imageGen) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        if (attachment != null) {
            RemovableModeChip(attachment.displayName, MiiPalette.LinkBlue, onClearAttachment)
        }
        if (webSearch) {
            RemovableModeChip("Web Search", MiiPalette.LinkBlue, onToggleWebSearch)
        }
        if (imageGen) {
            RemovableModeChip("Image Gen", MiiPalette.SendRed, onToggleImageGen)
            MakiImageAspect.entries.forEach { aspect ->
                val active = aspect == imageAspect
                Surface(
                    color = if (active) MiiPalette.SendRed.copy(alpha = 0.22f) else MiiPalette.SurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (active) MiiPalette.SendRed else MiiPalette.Border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectAspect(aspect) },
                ) {
                    Text(
                        text = aspect.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MiiPalette.TextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RemovableModeChip(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    onRemove: () -> Unit,
) {
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onRemove),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MiiPalette.TextPrimary)
            Icon(Icons.Filled.Close, contentDescription = "Remove $label", tint = MiiPalette.TextPrimary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun AttachOptionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        color = if (highlighted) MiiPalette.SendRed.copy(alpha = 0.18f) else MiiPalette.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (highlighted) MiiPalette.SendRed else MiiPalette.Border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) MiiPalette.SendRed else MiiPalette.TextPrimary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MiiPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
