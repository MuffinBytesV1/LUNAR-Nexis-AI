package com.example.ui.mii

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.maki.MakiEngineOption
import com.example.data.ai.maki.MiiKnowledgeBase

@Composable
fun MiiSettingsScreen(
    settings: MiiSettingsState,
    onBack: () -> Unit,
    onSelectEngine: (MakiEngineOption) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onSmoothTypingChange: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiiPalette.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SubScreenTopBar("Settings", onBack)
        MiiCreatorBanner()

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            SectionCard("MAKI V2 Engine") {
                MakiEngineOption.entries.forEach { option ->
                    val selected = option == settings.engine
                    Surface(
                        color = if (selected) MiiPalette.BannerBg else MiiPalette.SurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) MiiPalette.SendRed else MiiPalette.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectEngine(option) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.displayName, style = MaterialTheme.typography.titleSmall, color = MiiPalette.TextPrimary)
                                Text(option.tagline, style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextSecondary)
                            }
                            if (selected) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MiiPalette.SendRed)
                            }
                        }
                    }
                }
            }

            SectionCard("Voice & Reading Experience") {
                SettingsToggleRow(
                    title = "Auto-speak voice replies",
                    subtitle = "Written emojis are always stripped from spoken audio.",
                    checked = settings.autoSpeak,
                    onCheckedChange = onAutoSpeakChange,
                )
                Spacer(Modifier.height(8.dp))
                Text("Speech speed: ${"%.2f".format(settings.speechRate)}x", style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextSecondary)
                Slider(
                    value = settings.speechRate,
                    onValueChange = onSpeechRateChange,
                    valueRange = 0.6f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = MiiPalette.SendRed, activeTrackColor = MiiPalette.SendRed),
                )
                Text("Speech pitch: ${"%.2f".format(settings.speechPitch)}x", style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextSecondary)
                Slider(
                    value = settings.speechPitch,
                    onValueChange = onSpeechPitchChange,
                    valueRange = 0.75f..1.35f,
                    colors = SliderDefaults.colors(thumbColor = MiiPalette.SendRed, activeTrackColor = MiiPalette.SendRed),
                )
                SettingsToggleRow(
                    title = "Smooth reading-speed typing",
                    subtitle = "Streams immediately from AI while keeping visual reveal comfortable.",
                    checked = settings.smoothTyping,
                    onCheckedChange = onSmoothTypingChange,
                )
            }

            SectionCard("Data & Responsible Use") {
                Text(
                    text = "Mii AI keeps built-in responsible content protections enabled at all times.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiiPalette.TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth().testTag("clear_history_button"),
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MiiPalette.ErrorRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear All Conversations", color = MiiPalette.ErrorRed)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MiiPalette.SurfaceElevated,
            title = { Text("Clear all chats?", color = MiiPalette.TextPrimary) },
            text = { Text("This deletes your local and synced Mii AI chat history.", color = MiiPalette.TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearHistory()
                }) { Text("Delete", color = MiiPalette.ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun MiiProfileCreatorScreen(
    isSignedIn: Boolean,
    displayName: String?,
    email: String?,
    isOwnerAdmin: Boolean,
    authStatusError: String?,
    onBack: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenAdmin: () -> Unit,
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiiPalette.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SubScreenTopBar("Profile & Creator", onBack)
        MiiCreatorBanner()

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            SectionCard("Account & Cloud Sync") {
                if (isSignedIn) {
                    Text(displayName ?: "Signed in", style = MaterialTheme.typography.titleMedium, color = MiiPalette.TextPrimary)
                    Text(email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onSignOutClick, modifier = Modifier.fillMaxWidth().testTag("sign_out_button")) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign out")
                    }
                } else {
                    Text(
                        text = "Sign in with Google to sync your Mii AI conversations and settings to the cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MiiPalette.TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSignInClick,
                        colors = ButtonDefaults.buttonColors(containerColor = MiiPalette.SendRed),
                        modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button"),
                    ) {
                        Icon(Icons.Filled.Login, contentDescription = null, tint = MiiPalette.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in with Google", color = MiiPalette.White)
                    }
                }
                if (!authStatusError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(authStatusError, style = MaterialTheme.typography.bodySmall, color = MiiPalette.ErrorRed)
                }
            }

            SectionCard("About Mii AI & Creator") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiiCharacterLogo(size = 54.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Mii AI", style = MaterialTheme.typography.titleMedium, color = MiiPalette.TextPrimary)
                        Text("Created by ${MiiKnowledgeBase.CREATOR_NAME}", style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextSecondary)
                        Text("Older brother: LUNAR", style = MaterialTheme.typography.labelSmall, color = MiiPalette.TextMuted)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MiiPalette.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { openExternalUri(context, MiiKnowledgeBase.CREATOR_TIKTOK_URL) }
                        .testTag("creator_tiktok_link"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MiiPalette.LinkBlue)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("TikTok: ${MiiKnowledgeBase.CREATOR_TIKTOK_HANDLE}", style = MaterialTheme.typography.labelLarge, color = MiiPalette.LinkBlue)
                            Text(MiiKnowledgeBase.CREATOR_TIKTOK_URL, style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MiiPalette.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { openExternalUri(context, MiiKnowledgeBase.CREATOR_MAILTO) }
                        .testTag("creator_email_link"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Filled.Email, contentDescription = null, tint = MiiPalette.LinkBlue)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Contact Email", style = MaterialTheme.typography.labelLarge, color = MiiPalette.TextPrimary)
                            Text(MiiKnowledgeBase.CREATOR_EMAIL, style = MaterialTheme.typography.bodySmall, color = MiiPalette.LinkBlue)
                        }
                    }
                }
            }

            if (isOwnerAdmin) {
                Button(
                    onClick = onOpenAdmin,
                    colors = ButtonDefaults.buttonColors(containerColor = MiiPalette.SurfaceElevated),
                    border = BorderStroke(1.dp, MiiPalette.SendRed),
                    modifier = Modifier.fillMaxWidth().testTag("open_admin_console_button"),
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MiiPalette.SendRed)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Owner Admin Console", color = MiiPalette.TextPrimary)
                }
            }
        }
    }
}

@Composable
fun MiiCodeStudioScreen(
    uiState: MiiUiState,
    onBack: () -> Unit,
    onRunTask: (String, String) -> Unit,
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    val modes = listOf("Build AI", "Write Code", "Debug", "Explain")
    var selectedMode by remember { mutableStateOf(modes.first()) }
    var promptText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiiPalette.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SubScreenTopBar("Code & AI Studio", onBack)
        MiiCreatorBanner()

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                modes.forEach { mode ->
                    val active = mode == selectedMode
                    Surface(
                        color = if (active) MiiPalette.SendRed else MiiPalette.SurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedMode = mode },
                    ) {
                        Text(
                            text = mode,
                            style = MaterialTheme.typography.labelLarge,
                            color = MiiPalette.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text("Paste code or describe what to build") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().testTag("code_studio_input"),
            )

            Button(
                onClick = { onRunTask(selectedMode, promptText) },
                enabled = promptText.isNotBlank() && !uiState.isCodeRunning,
                colors = ButtonDefaults.buttonColors(containerColor = MiiPalette.SendRed),
                modifier = Modifier.fillMaxWidth().testTag("code_studio_run_button"),
            ) {
                if (uiState.isCodeRunning) {
                    CircularProgressIndicator(color = MiiPalette.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text("Run $selectedMode with MAKI V2", color = MiiPalette.White)
            }

            if (!uiState.codeError.isNullOrBlank()) {
                Text(uiState.codeError, color = MiiPalette.ErrorRed, style = MaterialTheme.typography.bodySmall)
            }

            if (uiState.codePromptResult.isNotBlank()) {
                SectionCard("Result") {
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = {
                            copyTextToClipboard(context, "Mii AI Code Studio", uiState.codePromptResult)
                            Toast.makeText(context, "Copied output", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                    }
                    MiiRichMarkdownText(markdown = uiState.codePromptResult)
                }
            }
        }
    }
}

@Composable
private fun SubScreenTopBar(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MiiPalette.TextPrimary)
        }
        MiiCharacterLogo(size = 24.dp)
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MiiPalette.TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        color = MiiPalette.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MiiPalette.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MiiPalette.TextPrimary)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MiiPalette.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MiiPalette.TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
