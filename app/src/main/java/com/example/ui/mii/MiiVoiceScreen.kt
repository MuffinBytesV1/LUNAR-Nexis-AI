package com.example.ui.mii

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.screen.ScreenCaptureService
import com.example.data.screen.ScreenShareState
import com.example.data.voice.VoicePhase
import com.example.data.voice.VoiceUiState

@Composable
fun MiiVoiceScreen(
    voiceState: VoiceUiState,
    screenShareState: ScreenShareState,
    autoMicEnabled: Boolean = true,
    onToggleAutoMic: (Boolean) -> Unit = {},
    autoScreenCommentEnabled: Boolean = true,
    screenCommentIntervalSeconds: Int = 8,
    onToggleAutoScreenComment: (Boolean) -> Unit = {},
    onSelectScreenCommentInterval: (Int) -> Unit = {},
    onBack: () -> Unit,
    onStartListening: () -> Unit,
    onPauseMicForSystemDialog: () -> Unit = {},
    onStopAll: () -> Unit,
    onCommentOnScreen: () -> Unit,
    onAskAboutScreen: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var screenQuestion by remember { mutableStateOf("") }
    BackHandler(onBack = onBack)

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartListening()
        } else {
            Toast.makeText(context, "Allow Microphone permission so Mii AI can listen automatically.", Toast.LENGTH_SHORT).show()
        }
    }

    // Automatically activate the mic (or ask for permission once) when opening Voice Mode
    LaunchedEffect(Unit) {
        if (!autoMicEnabled) return@LaunchedEffect
        delay(180L)
        if (voiceState.phase == VoicePhase.IDLE) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onStartListening()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenCaptureService.start(context, result.resultCode, data)
        } else {
            Toast.makeText(context, "Screen sharing cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    fun startScreenShareFlow() {
        onPauseMicForSystemDialog()
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mgr != null) {
            try {
                mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Screen sharing couldn't open: ${e.localizedMessage ?: "unsupported"}",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        } else {
            Toast.makeText(context, "Screen sharing isn't supported on this device", Toast.LENGTH_SHORT).show()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Proceed with MediaProjection consent regardless so user remains in control
        startScreenShareFlow()
    }

    val isActive = voiceState.phase == VoicePhase.LISTENING ||
        voiceState.phase == VoicePhase.THINKING ||
        voiceState.phase == VoicePhase.SPEAKING

    val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(820), RepeatMode.Reverse),
        label = "pulse_scale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiiPalette.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("voice_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chat", tint = MiiPalette.TextPrimary)
            }
            Text("Voice & Live Screen", style = MaterialTheme.typography.titleMedium, color = MiiPalette.TextPrimary, modifier = Modifier.weight(1f))
            if (screenShareState.isSharing) {
                Surface(
                    color = MiiPalette.LiveGreen.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MiiPalette.LiveGreen),
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(MiiPalette.LiveGreen))
                        Text("LIVE", style = MaterialTheme.typography.labelSmall, color = MiiPalette.LiveGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        MiiCreatorBanner()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Spacer(Modifier.height(10.dp))

            // Animated Mii character centerpiece
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(164.dp)
                    .graphicsLayer {
                        val s = if (isActive) pulseScale + voiceState.amplitude * 0.14f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(
                        when (voiceState.phase) {
                            VoicePhase.LISTENING -> MiiPalette.SendRed.copy(alpha = 0.2f)
                            VoicePhase.SPEAKING -> MiiPalette.LinkBlue.copy(alpha = 0.18f)
                            VoicePhase.THINKING -> MiiPalette.SurfaceElevated
                            else -> MiiPalette.Surface
                        }
                    ),
            ) {
                MiiSpinningTypingIndicator(
                    isSpinning = voiceState.phase == VoicePhase.THINKING,
                    size = 108.dp,
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = when (voiceState.phase) {
                    VoicePhase.LISTENING -> "Listening..."
                    VoicePhase.THINKING -> "MAKI V2 is thinking..."
                    VoicePhase.SPEAKING -> "Speaking & showing text reply"
                    VoicePhase.ERROR -> "Voice error"
                    VoicePhase.IDLE -> if (autoMicEnabled) "Auto-Mic ready — text + voice reply ON" else "Tap the mic — text + voice reply ON"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MiiPalette.TextPrimary,
                textAlign = TextAlign.Center,
            )

            if (voiceState.partialTranscript.isNotBlank() || voiceState.lastUserPrompt.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MiiPalette.UserBubble,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = voiceState.partialTranscript.ifBlank { voiceState.lastUserPrompt },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiiPalette.TextPrimary,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (voiceState.spokenResponse.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MiiPalette.Surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MiiPalette.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        MiiRichMarkdownText(markdown = voiceState.spokenResponse)
                    }
                }
            }

            if (!voiceState.errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = voiceState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MiiPalette.ErrorRed,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(22.dp))

            // Explicit Live Screen Sharing panel
            Surface(
                color = MiiPalette.Surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (screenShareState.isSharing) MiiPalette.LiveGreen else MiiPalette.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (screenShareState.isSharing) Icons.Filled.Visibility else Icons.Filled.PresentToAll,
                            contentDescription = null,
                            tint = if (screenShareState.isSharing) MiiPalette.LiveGreen else MiiPalette.TextSecondary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (screenShareState.isSharing) "Screen Sharing Active" else "Live Screen Sharing",
                                style = MaterialTheme.typography.titleSmall,
                                color = MiiPalette.TextPrimary,
                            )
                            Text(
                                text = if (screenShareState.isSharing) {
                                    "Visible indicator active. Stop anytime below."
                                } else {
                                    "Explicitly share your screen so Mii AI can react to what's on it."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MiiPalette.TextSecondary,
                            )
                        }
                    }

                    val frame = screenShareState.latestFrame
                    if (screenShareState.isSharing && frame != null && !frame.isRecycled) {
                        Spacer(Modifier.height(10.dp))
                        Image(
                            bitmap = frame.asImageBitmap(),
                            contentDescription = "Live shared screen preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black),
                        )
                    } else if (screenShareState.isSharing || screenShareState.isStarting) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (screenShareState.statusText.isNotBlank()) screenShareState.statusText else "Capturing first live screen frame...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiiPalette.LiveGreen,
                        )
                    }

                    if (!screenShareState.errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = screenShareState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MiiPalette.ErrorRed,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    if (screenShareState.isSharing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                color = if (autoScreenCommentEnabled) MiiPalette.LiveGreen.copy(alpha = 0.16f) else MiiPalette.SurfaceElevated,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, if (autoScreenCommentEnabled) MiiPalette.LiveGreen else MiiPalette.Border),
                                onClick = { onToggleAutoScreenComment(!autoScreenCommentEnabled) },
                                modifier = Modifier.testTag("auto_screen_comment_toggle"),
                            ) {
                                Text(
                                    text = if (autoScreenCommentEnabled) "Auto-Guide: ON" else "Auto-Guide: OFF",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (autoScreenCommentEnabled) MiiPalette.LiveGreen else MiiPalette.TextSecondary,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                )
                            }
                            listOf(5, 8, 15).forEach { sec ->
                                val selected = screenCommentIntervalSeconds == sec
                                Surface(
                                    color = if (selected && autoScreenCommentEnabled) MiiPalette.LinkBlue.copy(alpha = 0.2f) else MiiPalette.SurfaceElevated,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected && autoScreenCommentEnabled) MiiPalette.LinkBlue else MiiPalette.Border,
                                    ),
                                    onClick = { onSelectScreenCommentInterval(sec) },
                                    modifier = Modifier.testTag("screen_interval_${sec}s"),
                                ) {
                                    Text(
                                        text = "${sec}s",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected && autoScreenCommentEnabled) MiiPalette.LinkBlue else MiiPalette.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (autoScreenCommentEnabled) {
                                "Mii AI automatically comments & guides your screen without you needing to speak (even when you switch apps)."
                            } else {
                                "Auto-Guide paused. Tap 'Comment now' or speak anytime."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MiiPalette.TextSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        androidx.compose.material3.OutlinedTextField(
                            value = screenQuestion,
                            onValueChange = { screenQuestion = it },
                            label = { Text("Ask about your screen (or let it guide)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("screen_question_input"),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val q = screenQuestion.trim()
                                    if (q.isNotEmpty()) {
                                        screenQuestion = ""
                                        onAskAboutScreen(q)
                                    } else {
                                        onCommentOnScreen()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MiiPalette.SurfaceElevated),
                                modifier = Modifier.weight(1f).testTag("comment_screen_button"),
                            ) {
                                Text(if (screenQuestion.isBlank()) "Comment now" else "Ask Mii AI", color = MiiPalette.TextPrimary)
                            }
                            Button(
                                onClick = { ScreenCaptureService.stop(context) },
                                colors = ButtonDefaults.buttonColors(containerColor = MiiPalette.SendRed),
                                modifier = Modifier.testTag("stop_screen_share_button"),
                            ) {
                                Icon(Icons.Filled.StopScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stop")
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    startScreenShareFlow()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("start_screen_share_button"),
                        ) {
                            Icon(Icons.Filled.PresentToAll, contentDescription = null, tint = MiiPalette.TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (screenShareState.isStarting) "Starting Screen Share..." else "Start Screen Sharing",
                                color = MiiPalette.TextPrimary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tip: Pick 'Entire screen' or 'A single app' in Android's popup.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiiPalette.TextSecondary,
                        )
                    }
                }
            }
        }

        // Bottom Voice Controls
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp, top = 8.dp),
        ) {
            Surface(
                color = if (autoMicEnabled) MiiPalette.LiveGreen.copy(alpha = 0.16f) else MiiPalette.Surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, if (autoMicEnabled) MiiPalette.LiveGreen else MiiPalette.Border),
                onClick = { onToggleAutoMic(!autoMicEnabled) },
                modifier = Modifier.testTag("auto_mic_toggle"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = if (autoMicEnabled) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = if (autoMicEnabled) "Auto-Mic is on" else "Auto-Mic is off",
                        tint = if (autoMicEnabled) MiiPalette.LiveGreen else MiiPalette.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (autoMicEnabled) "Auto-Mic: ON (hands-free)" else "Auto-Mic: OFF (tap to talk)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (autoMicEnabled) MiiPalette.LiveGreen else MiiPalette.TextSecondary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isActive) {
                    Surface(
                        color = MiiPalette.SurfaceElevated,
                        shape = CircleShape,
                        onClick = onStopAll,
                        modifier = Modifier.size(64.dp).testTag("voice_stop_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop voice", tint = MiiPalette.White, modifier = Modifier.size(28.dp))
                        }
                    }
                } else {
                    Surface(
                        color = MiiPalette.SendRed,
                        shape = CircleShape,
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onStartListening() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier.size(72.dp).testTag("voice_mic_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (voiceState.speechAvailable) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = "Start speaking",
                                tint = MiiPalette.White,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
