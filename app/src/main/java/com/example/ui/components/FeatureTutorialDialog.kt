package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.NexisBorderSubtle
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisFrostWhite
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisOrangeCore
import com.example.ui.theme.NexisSuccess
import com.example.ui.theme.NexisSurfaceElevated
import com.example.ui.theme.NexisSurfaceHigh
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import com.example.ui.theme.NexisTextSecondary

private data class TutorialStepItem(
    val title: String,
    val subtitle: String,
    val bullets: List<String>,
    val icon: ImageVector,
    val accent: Color,
)

private val TutorialSteps = listOf(
    TutorialStepItem(
        title = "Welcome to Zarb-AI",
        subtitle = "The Better Version Of Lunar",
        bullets = listOf(
            "Lightning-fast streaming answers faster than normal chat apps.",
            "MAKI V2 reasoning model is unlocked FREE for now.",
            "Free daily allowance of 1,000 sentences resets automatically at 12:00 AM local time everywhere in the world.",
        ),
        icon = Icons.Filled.AutoAwesome,
        accent = Color(0xFFC62828),
    ),
    TutorialStepItem(
        title = "4-Second 3D Icy Bar & Tilt Snow",
        subtitle = "Interactive winter visuals",
        bullets = listOf(
            "Leave the text bar untouched for 4 seconds to watch frosted ice & 3D little skaters, diggers, and strollers appear — and the bar text itself turns icy!",
            "Tap anywhere inside the composer bar to melt the frost and keep typing.",
            "Tilt your phone in any direction to steer falling snowflakes, ice crystals, and holly VFX in 360°.",
        ),
        icon = Icons.Filled.AcUnit,
        accent = Color(0xFF1D5FD6),
    ),
    TutorialStepItem(
        title = "Create Images, Audio, Video & Web Photos",
        subtitle = "Full multimodal power",
        bullets = listOf(
            "Tap the + menu or ask \"Generate a picture of...\" to create or edit AI images in seconds.",
            "Attach photos, videos, or audio files (or record a voice note) so Zarb-AI can see, listen, and answer.",
            "Zarb-AI searches live internet pages and sends rich inline pictures right inside chat.",
        ),
        icon = Icons.Filled.Image,
        accent = Color(0xFF0284C7),
    ),
    TutorialStepItem(
        title = "Calendar, Weather & Phone Controls",
        subtitle = "Real-time awareness & hardware tools",
        bullets = listOf(
            "Always knows today's exact day, clock time, local holidays, full calendar dates, and live weather forecasts.",
            "Tap Phone Controls or ask in chat to toggle flashlight, adjust brightness/volume, open apps, or set alarms.",
            "Say \"Hey Zarb\" anytime (when enabled in Settings) or use Voice Mode with the Christmas Moon orb.",
        ),
        icon = Icons.Filled.CalendarMonth,
        accent = Color(0xFF15803D),
    ),
    TutorialStepItem(
        title = "Google Sign-In in Settings",
        subtitle = "Privacy-first personalization",
        bullets = listOf(
            "After 20 guest messages, Zarb-AI gently reminds you that you can sign in anytime.",
            "Open Settings → Google Account Sign-In to connect cleanly.",
            "Zarb-AI only reads your Google account name so it knows who you are — it never touches your Gmail, Drive, or private data.",
        ),
        icon = Icons.Filled.Login,
        accent = Color(0xFFC62828),
    ),
)

@Composable
fun FeatureTutorialDialog(
    onDismiss: () -> Unit,
    onOpenSettingsSignIn: () -> Unit = {},
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val step = TutorialSteps[stepIndex]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = NexisCharcoal,
            border = BorderStroke(1.2.dp, NexisBorderSubtle),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("feature_tutorial_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(step.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = step.icon,
                                contentDescription = step.title,
                                tint = step.accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Tutorial · ${stepIndex + 1}/${TutorialSteps.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexisTextMuted,
                            )
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = NexisTextPrimary,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("tutorial_close_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close tutorial", tint = NexisTextMuted)
                    }
                }

                Text(
                    text = step.subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = step.accent,
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NexisSurfaceElevated,
                    border = BorderStroke(1.dp, NexisBorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        step.bullets.forEach { bullet ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(step.accent),
                                )
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NexisTextPrimary,
                                )
                            }
                        }
                    }
                }

                // Step progress dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TutorialSteps.indices.forEach { idx ->
                        val active = idx == stepIndex
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (active) 20.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) step.accent else NexisBorderSubtle),
                        )
                    }
                }

                if (stepIndex == TutorialSteps.lastIndex) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenSettingsSignIn()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NexisOrange),
                        modifier = Modifier.fillMaxWidth().testTag("tutorial_open_settings_button"),
                    ) {
                        Icon(Icons.Filled.Login, contentDescription = null, tint = NexisOrangeBright, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Settings & Google Sign-In", color = NexisOrangeBright, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (stepIndex > 0) {
                        OutlinedButton(
                            onClick = { stepIndex-- },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Button(
                        onClick = {
                            if (stepIndex < TutorialSteps.lastIndex) {
                                stepIndex++
                            } else {
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexisOrange, contentColor = NexisFrostWhite),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("tutorial_next_button"),
                    ) {
                        Text(
                            text = if (stepIndex < TutorialSteps.lastIndex) "Next" else "Get Started",
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (stepIndex < TutorialSteps.lastIndex) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
