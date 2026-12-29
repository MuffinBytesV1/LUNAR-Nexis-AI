package com.example.ui.mii

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Full-screen solid #000000 black startup loading screen featuring the transparent
 * Mii character logo spinning smoothly in place with real startup progress.
 */
@Composable
fun MiiLoadingScreen(
    progress: Float,
    statusLabel: String,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 280),
        label = "mii_loading_progress",
    )
    val percent = (animatedProgress * 100f).toInt().coerceIn(0, 100)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("mii_loading_screen"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .padding(horizontal = 32.dp),
        ) {
            // Same transparent Mii character spinning in place like the AI typing indicator
            MiiSpinningTypingIndicator(
                isSpinning = true,
                size = 112.dp,
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Mii AI",
                style = MaterialTheme.typography.headlineMedium,
                color = MiiPalette.White,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "MAKI V2",
                style = MaterialTheme.typography.labelMedium,
                color = MiiPalette.TextMuted,
            )

            Spacer(Modifier.height(28.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = MiiPalette.SendRed,
                trackColor = Color(0xFF1F1F26),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .testTag("mii_loading_progress_bar"),
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MiiPalette.White,
                modifier = Modifier.testTag("mii_loading_percent"),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MiiPalette.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Full-screen Google / Gmail sign-in gate triggered when a guest reaches the
 * 10-message limit (or taps Sign in from the guest counter chip).
 */
@Composable
fun MiiGuestSignInWall(
    messagesSent: Int,
    limit: Int,
    isSigningIn: Boolean,
    errorMessage: String?,
    onGoogleSignIn: () -> Unit,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val locked = messagesSent >= limit
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("guest_sign_in_wall"),
    ) {
        Surface(
            color = MiiPalette.Surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MiiPalette.BorderLight),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            ) {
                MiiCharacterLogo(size = 76.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (locked) "Free guest limit reached" else "Sign in with Google",
                    style = MaterialTheme.typography.titleLarge,
                    color = MiiPalette.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (locked) {
                        "You've used all $limit free guest messages. Sign in with your Google or Gmail account to keep chatting with Mii AI, save your history, and let Mii recognize you by name."
                    } else {
                        "Sign in with your Google or Gmail account for unlimited chats, cloud sync, and personalized recognition."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiiPalette.TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(22.dp))

                Button(
                    onClick = onGoogleSignIn,
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(containerColor = MiiPalette.SendRed),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("gate_google_sign_in_button"),
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            color = MiiPalette.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Login,
                            contentDescription = null,
                            tint = MiiPalette.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = if (isSigningIn) "Signing in..." else "Sign in with Google / Gmail",
                        style = MaterialTheme.typography.labelLarge,
                        color = MiiPalette.White,
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = MiiPalette.ErrorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MiiPalette.ErrorRed,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                if (!locked && onDismiss != null) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onDismiss) {
                        Text("Maybe later (${limit - messagesSent} left)", color = MiiPalette.TextSecondary)
                    }
                }
            }
        }
    }
}
