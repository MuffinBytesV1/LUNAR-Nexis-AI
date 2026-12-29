package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ExportSummary
import com.example.data.local.FeedbackEntity
import com.example.data.preferences.FREE_DAILY_SENTENCE_LIMIT
import com.example.data.preferences.NexisUserSettings
import com.example.ui.components.EclipseProfileBackdrop
import com.example.ui.components.EclipseTopHeader
import com.example.ui.components.EclipseTouchVfxOverlay
import com.example.ui.components.drawGlassSpecularSheen
import com.example.ui.components.rememberVfxClockSeconds
import com.example.ui.theme.EclipseRimCore
import com.example.ui.theme.EclipseRimLight
import com.example.ui.theme.LocalNexisVisualExtras
import com.example.ui.theme.NexisBlack
import com.example.ui.theme.NexisBorderSubtle
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisError
import com.example.ui.theme.NexisFrostWhite
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisSurfaceElevated
import com.example.ui.theme.NexisSurfaceHigh
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import com.example.ui.theme.NexisTextSecondary
import com.example.ui.viewmodel.CloudAccountUiState
import com.example.ui.viewmodel.NexisStats

private data class FaqItem(val question: String, val answer: String)

private val HelpFaqs = listOf(
    FaqItem(
        "What can Zarb-AI do?",
        "Zarb-AI (The Better Version Of Lunar) streams ultra-fast answers, knows live day/calendar/time/weather, listens to audio, watches videos, inspects photos, creates AI images, and sends online pictures.",
    ),
    FaqItem(
        "What are MAKI V2, Flash, and Swift?",
        "MAKI V2 is our strongest model and is Free for now! Zarb Flash balances speed and depth, and Zarb Swift streams faster than ChatGPT.",
    ),
    FaqItem(
        "How private is Google Sign-In?",
        "Zarb-AI only checks your Google account name to know who you are — it cannot read your Gmail, Drive, Contacts, or Calendar.",
    ),
    FaqItem(
        "How do I export my data?",
        "Tap Request My Data under Spread the Love to generate a clean JSON export of your conversations and profile.",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    settings: NexisUserSettings,
    stats: NexisStats,
    cloudAccountState: CloudAccountUiState = CloudAccountUiState.Success(null),
    signedInEmail: String? = null,
    googlePhotoUrl: String? = null,
    isAdmin: Boolean = false,
    memberBadgeText: String = "Member · Unlimited",
    usageSummaryText: String = "No app-side daily cap · ∞ turns",
    usageTileValue: String = "∞",
    feedbackEntries: List<FeedbackEntity>,
    exportSummary: ExportSummary?,
    isExporting: Boolean,
    onUpdateProfile: (name: String, handle: String, email: String, bio: String) -> Unit,
    onOpenAdminConsole: () -> Unit = {},
    onBack: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onConnectGoogle: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onToggleSafeGuardrails: (Boolean) -> Unit,
    onToggleSaveHistory: (Boolean) -> Unit,
    onToggleVoicePrivacy: (Boolean) -> Unit,
    onSetFontScale: (Float) -> Unit,
    onToggleHighContrast: (Boolean) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onStartFreeTrial: () -> Unit = {},
    onSubscribeProPlan: () -> Unit = {},
    onCancelPlan: () -> Unit = {},
    onSubmitFeedback: (category: String, message: String) -> Unit,
    onClearAllConversations: () -> Unit,
    onGenerateExport: () -> Unit,
    onClearExportPreview: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extras = LocalNexisVisualExtras.current

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Safety, 1 = Plans
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showAccessibilitySheet by remember { mutableStateOf(false) }
    var showHelpSheet by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val syncedAccount = (cloudAccountState as? CloudAccountUiState.Success)?.account
    val effectiveEmail = signedInEmail?.takeIf { it.isNotBlank() }
        ?: syncedAccount?.email?.takeIf { it.isNotBlank() }
        ?: settings.accountEmail
    val effectivePhoto = googlePhotoUrl ?: syncedAccount?.photoUrl

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_profile_avatar)
    } else {
        null
    }

    val sheenTime = rememberVfxClockSeconds()

    EclipseTouchVfxOverlay(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NexisBlack),
        ) {
            EclipseProfileBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            // Exact top header from screenshot: `<` | "Profile" | `⚙`
            EclipseTopHeader(
                title = "Profile",
                onLeadingClick = onBack,
                leadingContentDescription = "Back to AI Assistant",
                leadingTestTag = "profile_back_button",
                trailingIcon = Icons.Filled.Settings,
                onTrailingClick = onOpenSettings,
                trailingContentDescription = "Open Settings",
                trailingTestTag = "profile_settings_button",
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("profile_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Hero Profile Card with frosted twilight-cosmos winter gradient
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF152036),
                                        Color(0xFF1D2F52),
                                        Color(0xFF28467A),
                                        Color(0xFF335998),
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(900f, 440f),
                                )
                            )
                            .drawBehind {
                                drawGlassSpecularSheen(
                                    timeSec = sheenTime,
                                    energy = 0.25f,
                                    glowScale = extras.glowAlphaMultiplier,
                                )
                            }
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF3A4E74),
                                        EclipseRimLight.copy(alpha = 0.55f),
                                        EclipseRimCore.copy(alpha = 0.42f),
                                    )
                                ),
                                shape = RoundedCornerShape(22.dp),
                            )
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = effectivePhoto ?: R.drawable.img_profile_avatar,
                                    contentDescription = "Profile avatar",
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = settings.displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 17.sp,
                                        ),
                                        color = Color(0xFFF8FAFC),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = effectiveEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { showEditProfileDialog = true },
                                    modifier = Modifier.testTag("edit_profile_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit profile",
                                        tint = Color(0xFF93C5FD),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                HeroStatColumn(
                                    value = stats.conversationCount.toString(),
                                    label = "Chats",
                                    modifier = Modifier.weight(1f),
                                )
                                HeroStatColumn(
                                    value = stats.userMessageCount.toString(),
                                    label = "Messages",
                                    modifier = Modifier.weight(1f),
                                )
                                HeroStatColumn(
                                    value = if (usageTileValue == "∞") "∞" else usageTileValue,
                                    label = "Credits",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Segmented Pill Tab Control ("Safety" | "Plans")
                item {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NexisCharcoal,
                        border = BorderStroke(1.dp, NexisBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                        ) {
                            listOf("Safety", "Plans").forEachIndexed { idx, label ->
                                val selected = activeTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) NexisOrange else Color.Transparent)
                                        .clickable { activeTab = idx }
                                        .padding(vertical = 10.dp)
                                        .testTag("profile_tab_${label.lowercase()}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (selected) NexisFrostWhite else NexisTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeTab == 0) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = NexisCharcoal,
                            border = BorderStroke(1.dp, NexisBorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Support",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexisTextMuted,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                )
                                ScreenshotListRow(
                                    icon = Icons.Filled.Feedback,
                                    title = "Send Feedback",
                                    onClick = { showFeedbackDialog = true },
                                    testTag = "support_send_feedback",
                                )
                                ScreenshotListRow(
                                    icon = Icons.Filled.AccessibilityNew,
                                    title = "Accessibility Discounts",
                                    onClick = { showAccessibilitySheet = true },
                                    testTag = "support_accessibility",
                                )
                                ScreenshotListRow(
                                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                                    title = "Help Center",
                                    onClick = { showHelpSheet = true },
                                    testTag = "support_help_center",
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Spread the Love",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexisTextMuted,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                )
                                ScreenshotListRow(
                                    icon = Icons.Filled.CardGiftcard,
                                    title = "Gift Cards",
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Check out Zarb-AI (The Better Version Of Lunar) — a frosted Christmas AI assistant with MAKI V2, live weather, and image generation!")
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Zarb-AI"))
                                    },
                                    testTag = "support_gift_cards",
                                )
                                ScreenshotListRow(
                                    icon = Icons.Filled.Download,
                                    title = "Request My Data",
                                    onClick = {
                                        showExportSheet = true
                                        onGenerateExport()
                                    },
                                    testTag = "support_request_data",
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Account & Safety",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexisTextMuted,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                )
                                ScreenshotListRow(
                                    icon = Icons.Filled.Shield,
                                    title = "Privacy & Guardrails",
                                    onClick = { showPrivacySheet = true },
                                    testTag = "support_privacy_guardrails",
                                )
                                ScreenshotListRow(
                                    icon = Icons.Filled.DeleteOutline,
                                    title = "Clear All Conversations",
                                    tint = NexisError,
                                    onClick = { showClearConfirm = true },
                                    testTag = "profile_clear_history_row",
                                )
                                if (isAdmin) {
                                    ScreenshotListRow(
                                        icon = Icons.Filled.AdminPanelSettings,
                                        title = "Admin Console",
                                        tint = NexisOrangeBright,
                                        onClick = onOpenAdminConsole,
                                        testTag = "open_admin_console_button",
                                    )
                                }
                                if (signedInEmail.isNullOrBlank()) {
                                    ScreenshotListRow(
                                        icon = Icons.Filled.CloudDone,
                                        title = "Connect Google Cloud Sync (Optional)",
                                        tint = NexisOrangeBright,
                                        onClick = onConnectGoogle,
                                        testTag = "connect_google_button",
                                    )
                                } else {
                                    ScreenshotListRow(
                                        icon = Icons.AutoMirrored.Filled.Logout,
                                        title = "Disconnect Google ($signedInEmail)",
                                        tint = NexisError,
                                        onClick = { showSignOutConfirm = true },
                                        testTag = "sign_out_button",
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Plans Tab: MAKI V2 Free For Now · Paying features crossed out with minor-developer notice
                    val hasPlan = settings.hasActivePlan || isAdmin
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = NexisCharcoal,
                            border = BorderStroke(1.dp, NexisBorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = NexisOrangeBright, modifier = Modifier.size(18.dp))
                                    Text(memberBadgeText, style = MaterialTheme.typography.titleSmall, color = NexisTextPrimary)
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = NexisSurfaceHigh,
                                    border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = if (isAdmin) {
                                                "Owner Unlimited Access"
                                            } else {
                                                "Free Tier · ${settings.sentencesUsedToday} / $FREE_DAILY_SENTENCE_LIMIT Sentences"
                                            },
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = NexisOrangeBright,
                                        )
                                        Text(
                                            text = "MAKI V2 is UNLOCKED & Free for now · Daily limit resets automatically at 12:00 AM local time everywhere in the world.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NexisTextPrimary,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Zarb Paid Plan ($1/month intro · $2/month after 1-week free trial · Unlimited sentences · Zarb Ultra-Swift)",
                                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                                            color = NexisTextMuted,
                                        )
                                        Text(
                                            text = "Paid Features: 7-Day Free Trial · Priority Billing · Unlimited Boost",
                                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                                            color = NexisTextMuted,
                                        )
                                        Text(
                                            text = "Features that are paid for are going to be under development for years because I'm a minor — I'm not even 18 yet.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = NexisOrangeBright,
                                        )
                                    }
                                }
                                if (!isAdmin) {
                                    if (!hasPlan) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Button(
                                                onClick = onStartFreeTrial,
                                                colors = ButtonDefaults.buttonColors(containerColor = NexisSurfaceElevated, contentColor = NexisTextMuted),
                                                border = BorderStroke(1.dp, NexisBorderSubtle),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("start_trial_button"),
                                            ) {
                                                Text(
                                                    text = "7-Day Free Trial",
                                                    fontWeight = FontWeight.SemiBold,
                                                    textDecoration = TextDecoration.LineThrough,
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = onSubscribeProPlan,
                                                border = BorderStroke(1.dp, NexisBorderSubtle),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("subscribe_pro_button"),
                                            ) {
                                                Text(
                                                    text = "$1/mo → $2/mo",
                                                    color = NexisTextMuted,
                                                    fontWeight = FontWeight.SemiBold,
                                                    textDecoration = TextDecoration.LineThrough,
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            OutlinedButton(
                                                onClick = onCancelPlan,
                                                border = BorderStroke(1.dp, NexisError.copy(alpha = 0.65f)),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("cancel_plan_button"),
                                            ) {
                                                Text("Cancel Preview", color = NexisError, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                                CreditBreakdownRow("MAKI V2 (Free for now)", "${settings.flashLiteMessages} replies")
                                CreditBreakdownRow("Zarb Flash", "${settings.flashMessages} replies")
                                CreditBreakdownRow(
                                    if (hasPlan) "Zarb Ultra-Swift" else "Zarb Swift",
                                    "${settings.hydrogenMessages} replies",
                                )
                                CreditBreakdownRow(
                                    "Daily Sentences (12 AM Reset)",
                                    if (isAdmin) "Unlimited (∞)" else "${settings.sentencesUsedToday} / $FREE_DAILY_SENTENCE_LIMIT",
                                )
                                CreditBreakdownRow("Voice sessions", settings.voiceSessionsCount.toString())
                                SectionHairline()
                                ScreenshotListRow(
                                    icon = Icons.Filled.CloudDone,
                                    title = if (signedInEmail.isNullOrBlank()) "Google Sign-In (Privacy: Name Only)" else "Google Signed In ($signedInEmail)",
                                    onClick = {
                                        if (signedInEmail.isNullOrBlank()) onOpenSettings() else showEditProfileDialog = true
                                    },
                                    testTag = "google_account_status_row",
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
        }
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            settings = settings,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, handle, email, bio ->
                onUpdateProfile(name, handle, email, bio)
                showEditProfileDialog = false
            },
        )
    }

    if (showFeedbackDialog) {
        FeedbackDialog(
            onDismiss = { showFeedbackDialog = false },
            onSubmit = { category, message ->
                onSubmitFeedback(category, message)
                showFeedbackDialog = false
            },
        )
    }

    if (showPrivacySheet) {
        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Privacy & Guardrails", style = MaterialTheme.typography.headlineSmall, color = NexisTextPrimary)
                ProfileSwitchRow(Icons.Filled.Shield, "Safe Content Filter", "OFF = No-filter mode (Zarb-AI can say anything)", settings.safeContentGuardrails, onToggleSafeGuardrails, "toggle_safe_guardrails")
                SectionHairline()
                ProfileSwitchRow(Icons.Filled.History, "Save Chat History", "Keep threads stored on this device", settings.saveChatHistory, onToggleSaveHistory, "toggle_save_history")
                SectionHairline()
                ProfileSwitchRow(Icons.Filled.PrivacyTip, "Offline Voice Preference", "Prefer on-device speech recognition", settings.onDeviceVoicePrivacy, onToggleVoicePrivacy, "toggle_voice_privacy")
            }
        }
    }

    if (showAccessibilitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showAccessibilitySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Accessibility", style = MaterialTheme.typography.headlineSmall, color = NexisTextPrimary)
                Text("Text Size", style = MaterialTheme.typography.labelLarge, color = NexisOrangeBright)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Standard" to 1.0f, "Large" to 1.12f, "X-Large" to 1.22f).forEach { (label, scale) ->
                        val selected = kotlin.math.abs(settings.fontScale - scale) < 0.03f
                        Surface(
                            onClick = { onSetFontScale(scale) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) NexisOrange else NexisSurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) NexisOrange else extras.borderColor),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) NexisTextPrimary else NexisTextSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 11.dp))
                        }
                    }
                }
                SectionHairline()
                ProfileSwitchRow(Icons.Filled.Shield, "High-Contrast Borders", "Stronger warm card outlines", settings.highContrastBorders, onToggleHighContrast)
                ProfileSwitchRow(Icons.Filled.AutoAwesome, "Reduced Motion", "Soften orb and glow animations", settings.reducedMotion, onToggleReducedMotion)
            }
        }
    }

    if (showHelpSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHelpSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            var expandedIndex by remember { mutableIntStateOf(0) }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Help Center", style = MaterialTheme.typography.headlineSmall, color = NexisTextPrimary)
                HelpFaqs.forEachIndexed { idx, faq ->
                    val expanded = expandedIndex == idx
                    Surface(
                        onClick = { expandedIndex = if (expanded) -1 else idx },
                        shape = RoundedCornerShape(16.dp),
                        color = NexisSurfaceElevated,
                        border = BorderStroke(1.dp, if (expanded) NexisOrange.copy(alpha = 0.5f) else extras.borderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(faq.question, style = MaterialTheme.typography.titleSmall, color = NexisTextPrimary, modifier = Modifier.weight(1f))
                                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = NexisOrangeBright)
                            }
                            AnimatedVisibility(visible = expanded) {
                                Text(faq.answer, style = MaterialTheme.typography.bodySmall, color = NexisTextSecondary, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false; onClearExportPreview() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Request My Data", style = MaterialTheme.typography.headlineSmall, color = NexisTextPrimary)
                if (isExporting || exportSummary == null) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = NexisOrangeBright, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Preparing export...", color = NexisTextSecondary)
                    }
                } else {
                    Surface(shape = RoundedCornerShape(16.dp), color = NexisSurfaceElevated, border = BorderStroke(1.dp, extras.borderColor), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CreditBreakdownRow("Conversations", exportSummary.conversationCount.toString())
                            CreditBreakdownRow("Messages", exportSummary.messageCount.toString())
                            CreditBreakdownRow("Feedback notes", exportSummary.feedbackCount.toString())
                            CreditBreakdownRow("Size", "${exportSummary.sizeBytes} bytes")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Zarb-AI Data Export", exportSummary.jsonPayload))
                                onNotify("JSON export copied")
                            },
                            border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = NexisOrangeBright, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", color = NexisOrangeBright)
                        }
                        Button(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "Zarb-AI Data Export")
                                    putExtra(Intent.EXTRA_TEXT, exportSummary.jsonPayload)
                                }
                                context.startActivity(Intent.createChooser(share, "Export Data"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NexisOrange, contentColor = NexisFrostWhite),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Clear all conversations?", color = NexisTextPrimary) },
            text = { Text("Removes all ${stats.conversationCount} saved threads from this device.", color = NexisTextSecondary) },
            confirmButton = {
                TextButton(onClick = { onClearAllConversations(); showClearConfirm = false }) { Text("Clear", color = NexisError) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel", color = NexisTextSecondary) }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Disconnect Google Sign-In?", color = NexisTextPrimary) },
            text = { Text("Zarb-AI will keep running in guest mode on this device.", color = NexisTextSecondary) },
            confirmButton = {
                TextButton(onClick = { showSignOutConfirm = false; onSignOut() }, modifier = Modifier.testTag("confirm_sign_out_button")) { Text("Disconnect", color = NexisError) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel", color = NexisTextSecondary) }
            },
        )
    }
}

@Composable
private fun HeroStatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
            ),
            color = NexisTextPrimary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFCBD5E1),
        )
    }
}

@Composable
private fun ScreenshotListRow(
    icon: ImageVector,
    title: String,
    tint: Color = NexisTextPrimary,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(NexisSurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (tint == NexisError) NexisError else NexisTextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp),
            color = tint,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = NexisTextMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun ProfileSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = NexisTextMuted,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = NexisCharcoal,
            border = BorderStroke(1.dp, NexisBorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) { content() }
        }
    }
}

@Composable
fun ProfileSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(NexisSurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (checked) NexisOrangeBright else NexisTextSecondary, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = NexisTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NexisTextMuted)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NexisFrostWhite,
                checkedTrackColor = NexisOrange,
                uncheckedThumbColor = NexisTextSecondary,
                uncheckedTrackColor = NexisSurfaceHigh,
                uncheckedBorderColor = NexisBorderSubtle,
            ),
        )
    }
}

@Composable
fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = NexisOrangeBright,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(NexisSurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (tint == NexisError) NexisError else NexisTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NexisTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = NexisTextMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun SectionHairline() {
    HorizontalDivider(color = NexisSurfaceHigh, thickness = 0.75.dp, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
private fun CreditBreakdownRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = NexisTextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = NexisTextPrimary)
    }
}

@Composable
private fun EditProfileDialog(
    settings: NexisUserSettings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(settings.displayName) }
    var handle by remember { mutableStateOf(settings.accountHandle) }
    var email by remember { mutableStateOf(settings.accountEmail) }
    var bio by remember { mutableStateOf(settings.bio) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NexisOrange,
        unfocusedBorderColor = NexisBorderSubtle,
        focusedTextColor = NexisTextPrimary,
        unfocusedTextColor = NexisTextPrimary,
        focusedLabelColor = NexisOrangeBright,
        unfocusedLabelColor = NexisTextMuted,
        focusedContainerColor = NexisSurfaceElevated,
        unfocusedContainerColor = NexisSurfaceElevated,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexisCharcoal,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Edit Profile", color = NexisTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("Handle") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, maxLines = 2, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, handle, email, bio) }) { Text("Save", color = NexisOrangeBright) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = NexisTextSecondary) } },
    )
}

@Composable
private fun FeedbackDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit,
) {
    val categories = listOf("Design", "Speed", "Voice", "Bug")
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var message by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexisCharcoal,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Send Feedback", color = NexisTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        val active = cat == selectedCategory
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(50),
                            color = if (active) NexisOrange else NexisSurfaceElevated,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(cat, style = MaterialTheme.typography.labelSmall, color = if (active) NexisTextPrimary else NexisTextSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                        }
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    placeholder = { Text("Share your feedback...", color = NexisTextMuted) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NexisOrange,
                        unfocusedBorderColor = NexisBorderSubtle,
                        focusedTextColor = NexisTextPrimary,
                        unfocusedTextColor = NexisTextPrimary,
                        focusedContainerColor = NexisSurfaceElevated,
                        unfocusedContainerColor = NexisSurfaceElevated,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("feedback_input_field"),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(selectedCategory, message) }, enabled = message.isNotBlank()) {
                Text("Send", color = if (message.isNotBlank()) NexisOrangeBright else NexisTextMuted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = NexisTextSecondary) } },
    )
}
