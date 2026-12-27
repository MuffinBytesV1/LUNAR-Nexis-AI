package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cloud.AdminCommandParser
import com.example.data.cloud.AdminLog
import com.example.data.cloud.DEFAULT_LIMITED_DAILY_QUOTA
import com.example.data.cloud.GlobalConfig
import com.example.data.cloud.LUNAR_OWNER_ADMIN_EMAIL
import com.example.data.cloud.UserAccount
import com.example.ui.components.LunarSpaceBackdrop
import com.example.ui.theme.NexisBlack
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisError
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisSerifFontFamily
import com.example.ui.theme.NexisSurfaceElevated
import com.example.ui.theme.NexisSurfaceHigh
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import com.example.ui.theme.NexisTextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

private val SuccessGreen = Color(0xFF4ADE80)
private val WarningAmber = Color(0xFFFBBF24)
private val InfoCyan = Color(0xFF38BDF8)

private enum class UserFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    LIMITED("Limited"),
    UNLIMITED("Unlimited"),
    BANNED("Banned"),
}

private enum class PendingModerationAction {
    BAN,
    KICK,
    UNBAN,
    LIMIT,
    UNLIMITED,
    RESET_USAGE,
}

private data class PendingUserDialog(
    val user: UserAccount,
    val action: PendingModerationAction,
)

private enum class PendingBulkAction {
    GIVE_ALL_UNLIMITED,
    GIVE_ALL_LIMITED,
    RESET_ALL_USAGE,
}

@Composable
fun AdminConsoleScreen(
    users: List<UserAccount>,
    globalConfig: GlobalConfig?,
    adminLogs: List<AdminLog>,
    isLoadingUsers: Boolean,
    isBusy: Boolean,
    commandOutput: String?,
    onBack: () -> Unit,
    onRunCommand: (String) -> Unit,
    onBanUser: (UserAccount, String) -> Unit,
    onUnbanUser: (UserAccount) -> Unit,
    onKickUser: (UserAccount, String) -> Unit,
    onSetUserLimited: (UserAccount, Long) -> Unit,
    onSetUserUnlimited: (UserAccount) -> Unit,
    onResetUserUsage: (UserAccount) -> Unit,
    onGiveAllUnlimited: () -> Unit,
    onGiveAllLimited: (Long) -> Unit,
    onResetAllUsage: () -> Unit,
    onClearCommandOutput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UserFilter.ALL) }
    var commandText by remember { mutableStateOf("") }
    var pendingDialog by remember { mutableStateOf<PendingUserDialog?>(null) }
    var pendingBulk by remember { mutableStateOf<PendingBulkAction?>(null) }
    var limitInputText by remember { mutableStateOf(DEFAULT_LIMITED_DAILY_QUOTA.toString()) }
    var reasonInputText by remember { mutableStateOf("") }

    val totalCount = users.size
    val bannedCount = users.count { it.isBanned }
    val limitedCount = users.count { it.effectiveUsageTier(globalConfig) == "limited" }
    val unlimitedCount = users.count { it.effectiveUsageTier(globalConfig) == "unlimited" }

    val filteredUsers = remember(users, searchQuery, activeFilter, globalConfig) {
        val q = searchQuery.trim().lowercase(Locale.US)
        users.filter { user ->
            val matchesQuery = q.isEmpty() ||
                user.displayName.lowercase(Locale.US).contains(q) ||
                user.email.lowercase(Locale.US).contains(q) ||
                user.handle.lowercase(Locale.US).contains(q) ||
                user.userId.lowercase(Locale.US).contains(q)

            val matchesFilter = when (activeFilter) {
                UserFilter.ALL -> true
                UserFilter.ACTIVE -> user.accountStatus == "active"
                UserFilter.LIMITED -> user.effectiveUsageTier(globalConfig) == "limited"
                UserFilter.UNLIMITED -> user.effectiveUsageTier(globalConfig) == "unlimited"
                UserFilter.BANNED -> user.isBanned
            }
            matchesQuery && matchesFilter
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NexisBlack),
    ) {
        LunarSpaceBackdrop(
            energy = 0.10f,
            scrimAlpha = 0.68f,
            showMeteors = true,
            modifier = Modifier.fillMaxSize(),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .testTag("admin_console_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = NexisTextPrimary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = NexisOrangeBright,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Admin Console",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = NexisSerifFontFamily,
                                ),
                                color = NexisTextPrimary,
                            )
                        }
                        Text(
                            text = "Verified owner access · $LUNAR_OWNER_ADMIN_EMAIL",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexisTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = NexisOrangeBright,
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }

            // Live stats row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AdminStatCard("Users", totalCount.toString(), InfoCyan, Modifier.weight(1f))
                    AdminStatCard("Unlimited", unlimitedCount.toString(), SuccessGreen, Modifier.weight(1f))
                    AdminStatCard("Limited", limitedCount.toString(), WarningAmber, Modifier.weight(1f))
                    AdminStatCard("Banned", bannedCount.toString(), NexisError, Modifier.weight(1f))
                }
            }

            // Give All Controls
            item {
                val globalTier = globalConfig?.defaultUsageTier ?: "unlimited"
                val globalLimit = globalConfig?.defaultDailyLimit ?: DEFAULT_LIMITED_DAILY_QUOTA
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = NexisCharcoal.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = NexisOrangeBright,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Give All Controls",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NexisTextPrimary,
                                )
                            }
                            StatusPill(
                                text = if (globalTier == "unlimited") "Default: ∞" else "Default: $globalLimit/day",
                                color = if (globalTier == "unlimited") SuccessGreen else WarningAmber,
                            )
                        }
                        Text(
                            text = "Updates every existing Lunar account right now and sets the default for all future sign-ups.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexisTextSecondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { pendingBulk = PendingBulkAction.GIVE_ALL_UNLIMITED },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SuccessGreen.copy(alpha = 0.20f),
                                    contentColor = SuccessGreen,
                                ),
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_give_all_unlimited"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AllInclusive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("All Unlimited", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = {
                                    limitInputText = globalLimit.toString()
                                    pendingBulk = PendingBulkAction.GIVE_ALL_LIMITED
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarningAmber.copy(alpha = 0.18f),
                                    contentColor = WarningAmber,
                                ),
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_give_all_limited"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HourglassTop,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("All Limited", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        OutlinedButton(
                            onClick = { pendingBulk = PendingBulkAction.RESET_ALL_USAGE },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NexisSurfaceHigh),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_reset_all_usage"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = InfoCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Today's Usage Counter for All", color = InfoCyan)
                        }
                    }
                }
            }

            // Slash Command Bar
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = NexisCharcoal.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, NexisSurfaceHigh),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = NexisOrangeBright,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Admin Command Bar",
                                style = MaterialTheme.typography.titleMedium,
                                color = NexisTextPrimary,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AdminCommandParser.quickTemplates.forEach { template ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = NexisSurfaceElevated,
                                    border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable { commandText = template },
                                ) {
                                    Text(
                                        text = template.trim(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        color = NexisOrangeBright,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = commandText,
                            onValueChange = { commandText = it },
                            placeholder = {
                                Text(
                                    "/ban email reason  or  /giveall unlimited",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = NexisTextMuted,
                                )
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                color = NexisTextPrimary,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (commandText.isNotBlank() && !isBusy) {
                                        onRunCommand(commandText)
                                        commandText = ""
                                    }
                                },
                            ),
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (commandText.isNotBlank() && !isBusy) {
                                            onRunCommand(commandText)
                                            commandText = ""
                                        }
                                    },
                                    enabled = commandText.isNotBlank() && !isBusy,
                                    modifier = Modifier.testTag("admin_run_command_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Run command",
                                        tint = if (commandText.isNotBlank()) NexisOrangeBright else NexisTextMuted,
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NexisOrangeBright,
                                unfocusedBorderColor = NexisSurfaceHigh,
                                focusedContainerColor = NexisBlack.copy(alpha = 0.6f),
                                unfocusedContainerColor = NexisBlack.copy(alpha = 0.5f),
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_command_input"),
                        )

                        AnimatedVisibility(visible = !commandOutput.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NexisBlack.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, NexisOrange.copy(alpha = 0.32f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = commandOutput.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        color = NexisTextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = onClearCommandOutput,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear output",
                                            tint = NexisTextMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // User Directory search + filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Users (${filteredUsers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = NexisTextPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name, email, @handle, or UID") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = NexisTextMuted,
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = NexisTextMuted,
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexisOrangeBright,
                            unfocusedBorderColor = NexisSurfaceHigh,
                            focusedContainerColor = NexisCharcoal,
                            unfocusedContainerColor = NexisCharcoal,
                            focusedTextColor = NexisTextPrimary,
                            unfocusedTextColor = NexisTextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_user_search"),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UserFilter.entries.forEach { filter ->
                            val selected = activeFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NexisOrangeContainer,
                                    selectedLabelColor = NexisOrangeBright,
                                    containerColor = NexisCharcoal,
                                    labelColor = NexisTextSecondary,
                                ),
                            )
                        }
                    }
                }
            }

            if (isLoadingUsers) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = NexisOrangeBright)
                    }
                }
            } else if (filteredUsers.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = NexisCharcoal.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (users.isEmpty()) "No users have signed into Lunar yet."
                            else "No users match your search or filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NexisTextMuted,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            } else {
                items(filteredUsers, key = { it.userId }) { user ->
                    AdminUserCard(
                        user = user,
                        globalConfig = globalConfig,
                        enabled = !isBusy,
                        onAction = { action ->
                            reasonInputText = ""
                            limitInputText = user.effectiveDailyLimit(globalConfig).toString()
                            pendingDialog = PendingUserDialog(user, action)
                        },
                    )
                }
            }

            // Recent Activity Logs
            if (adminLogs.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = NexisCharcoal.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, NexisSurfaceHigh),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = NexisOrangeBright,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Recent Admin Activity",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NexisTextPrimary,
                                )
                            }
                            val timeFormatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }
                            adminLogs.take(12).forEachIndexed { idx, log ->
                                if (idx > 0) HorizontalDivider(color = NexisSurfaceHigh, thickness = 0.5.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = log.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NexisTextPrimary,
                                    )
                                    Text(
                                        text = buildString {
                                            append(log.action.uppercase(Locale.US))
                                            log.createdAt?.toDate()?.let { date ->
                                                append(" · ")
                                                append(timeFormatter.format(date))
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexisTextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Individual User Moderation Dialog
    pendingDialog?.let { dialog ->
        val user = dialog.user
        val action = dialog.action
        val title = when (action) {
            PendingModerationAction.BAN -> "Ban ${user.displayName}?"
            PendingModerationAction.KICK -> "Kick ${user.displayName}?"
            PendingModerationAction.UNBAN -> "Unban ${user.displayName}?"
            PendingModerationAction.LIMIT -> "Set Limited Usage"
            PendingModerationAction.UNLIMITED -> "Grant Unlimited Usage"
            PendingModerationAction.RESET_USAGE -> "Reset Today's Usage?"
        }
        val confirmLabel = when (action) {
            PendingModerationAction.BAN -> "Ban User"
            PendingModerationAction.KICK -> "Kick Now"
            PendingModerationAction.UNBAN -> "Unban"
            PendingModerationAction.LIMIT -> "Apply Limit"
            PendingModerationAction.UNLIMITED -> "Grant ∞"
            PendingModerationAction.RESET_USAGE -> "Reset to 0"
        }
        val confirmColor = when (action) {
            PendingModerationAction.BAN -> NexisError
            PendingModerationAction.KICK, PendingModerationAction.LIMIT -> WarningAmber
            PendingModerationAction.UNBAN, PendingModerationAction.UNLIMITED -> SuccessGreen
            PendingModerationAction.RESET_USAGE -> InfoCyan
        }

        AlertDialog(
            onDismissRequest = { pendingDialog = null },
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(24.dp),
            title = { Text(title, color = NexisTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when (action) {
                            PendingModerationAction.BAN -> "Blocks ${user.email} from using Lunar until you unban them."
                            PendingModerationAction.KICK -> "Signs ${user.email} out right now. They can sign back in later."
                            PendingModerationAction.UNBAN -> "Restores full Lunar access for ${user.email}."
                            PendingModerationAction.LIMIT -> "Choose the maximum AI messages/requests per day for ${user.email}."
                            PendingModerationAction.UNLIMITED -> "Removes the daily usage cap for ${user.email}."
                            PendingModerationAction.RESET_USAGE -> "Resets today's usage count back to 0 for ${user.email}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NexisTextSecondary,
                    )

                    if (action == PendingModerationAction.BAN || action == PendingModerationAction.KICK) {
                        OutlinedTextField(
                            value = reasonInputText,
                            onValueChange = { reasonInputText = it.take(240) },
                            label = { Text("Reason (optional)") },
                            singleLine = false,
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (action == PendingModerationAction.LIMIT) {
                        LimitPresetRow(
                            currentValue = limitInputText,
                            onSelect = { limitInputText = it.toString() },
                        )
                        OutlinedTextField(
                            value = limitInputText,
                            onValueChange = { input ->
                                limitInputText = input.filter { it.isDigit() }.take(5)
                            },
                            label = { Text("Daily limit (1 - 10,000)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (action) {
                            PendingModerationAction.BAN -> onBanUser(user, reasonInputText)
                            PendingModerationAction.KICK -> onKickUser(user, reasonInputText)
                            PendingModerationAction.UNBAN -> onUnbanUser(user)
                            PendingModerationAction.LIMIT -> {
                                val parsed = limitInputText.toLongOrNull()?.coerceIn(1L, 10_000L)
                                    ?: DEFAULT_LIMITED_DAILY_QUOTA
                                onSetUserLimited(user, parsed)
                            }
                            PendingModerationAction.UNLIMITED -> onSetUserUnlimited(user)
                            PendingModerationAction.RESET_USAGE -> onResetUserUsage(user)
                        }
                        pendingDialog = null
                    },
                ) { Text(confirmLabel, color = confirmColor, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDialog = null }) {
                    Text("Cancel", color = NexisTextSecondary)
                }
            },
        )
    }

    // Bulk ("Give All") Confirmation Dialog
    pendingBulk?.let { bulk ->
        AlertDialog(
            onDismissRequest = { pendingBulk = null },
            containerColor = NexisCharcoal,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = when (bulk) {
                        PendingBulkAction.GIVE_ALL_UNLIMITED -> "Give All Unlimited Usage?"
                        PendingBulkAction.GIVE_ALL_LIMITED -> "Give All Limited Usage"
                        PendingBulkAction.RESET_ALL_USAGE -> "Reset All Daily Usage?"
                    },
                    color = NexisTextPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when (bulk) {
                            PendingBulkAction.GIVE_ALL_UNLIMITED ->
                                "Grants unlimited daily usage to all $totalCount user(s) and sets Unlimited as the default for new accounts."
                            PendingBulkAction.GIVE_ALL_LIMITED ->
                                "Sets a daily AI turn limit for all $totalCount user(s) and applies it to new accounts too."
                            PendingBulkAction.RESET_ALL_USAGE ->
                                "Resets today's usage count back to 0 for all $totalCount user(s)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NexisTextSecondary,
                    )
                    if (bulk == PendingBulkAction.GIVE_ALL_LIMITED) {
                        LimitPresetRow(
                            currentValue = limitInputText,
                            onSelect = { limitInputText = it.toString() },
                        )
                        OutlinedTextField(
                            value = limitInputText,
                            onValueChange = { input ->
                                limitInputText = input.filter { it.isDigit() }.take(5)
                            },
                            label = { Text("Daily limit for all (1 - 10,000)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (bulk) {
                            PendingBulkAction.GIVE_ALL_UNLIMITED -> onGiveAllUnlimited()
                            PendingBulkAction.GIVE_ALL_LIMITED -> {
                                val parsed = limitInputText.toLongOrNull()?.coerceIn(1L, 10_000L)
                                    ?: DEFAULT_LIMITED_DAILY_QUOTA
                                onGiveAllLimited(parsed)
                            }
                            PendingBulkAction.RESET_ALL_USAGE -> onResetAllUsage()
                        }
                        pendingBulk = null
                    },
                ) {
                    Text(
                        text = when (bulk) {
                            PendingBulkAction.GIVE_ALL_UNLIMITED -> "Give All ∞"
                            PendingBulkAction.GIVE_ALL_LIMITED -> "Apply to All"
                            PendingBulkAction.RESET_ALL_USAGE -> "Reset All"
                        },
                        color = when (bulk) {
                            PendingBulkAction.GIVE_ALL_UNLIMITED -> SuccessGreen
                            PendingBulkAction.GIVE_ALL_LIMITED -> WarningAmber
                            PendingBulkAction.RESET_ALL_USAGE -> InfoCyan
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBulk = null }) {
                    Text("Cancel", color = NexisTextSecondary)
                }
            },
        )
    }
}

@Composable
private fun AdminUserCard(
    user: UserAccount,
    globalConfig: GlobalConfig?,
    enabled: Boolean,
    onAction: (PendingModerationAction) -> Unit,
) {
    val isOwner = user.email.equals(LUNAR_OWNER_ADMIN_EMAIL, ignoreCase = true)
    val effectiveTier = user.effectiveUsageTier(globalConfig)
    val effectiveLimit = user.effectiveDailyLimit(globalConfig)
    val usedToday = user.usedTodayCount()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = NexisCharcoal.copy(alpha = 0.94f),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                user.isBanned -> NexisError.copy(alpha = 0.50f)
                isOwner -> NexisOrangeBright.copy(alpha = 0.45f)
                else -> NexisSurfaceHigh
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_user_card_${user.userId}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (user.isBanned) NexisError.copy(alpha = 0.18f)
                            else NexisOrangeContainer
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = user.displayName.take(1).uppercase(Locale.US).ifBlank { "U" },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (user.isBanned) NexisError else NexisOrangeBright,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = user.displayName.ifBlank { "Lunar User" },
                            style = MaterialTheme.typography.titleSmall,
                            color = NexisTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isOwner) {
                            StatusPill(text = "OWNER", color = NexisOrangeBright)
                        }
                    }
                    Text(
                        text = "${user.email.ifBlank { user.userId }} · ${user.handle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexisTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when {
                    user.isBanned -> StatusPill(text = "BANNED", color = NexisError)
                    user.isKicked -> StatusPill(text = "KICKED", color = WarningAmber)
                    else -> StatusPill(text = "ACTIVE", color = SuccessGreen)
                }
                if (effectiveTier == "unlimited") {
                    StatusPill(text = "UNLIMITED · $usedToday today", color = SuccessGreen)
                } else {
                    StatusPill(text = "LIMITED · $usedToday / $effectiveLimit", color = WarningAmber)
                }
            }

            if (user.moderationReason.isNotBlank() && (user.isBanned || user.isKicked)) {
                Text(
                    text = "Reason: ${user.moderationReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NexisError.copy(alpha = 0.9f),
                )
            }

            // Action chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isOwner) {
                    if (user.isBanned) {
                        AdminActionChip(
                            icon = Icons.Filled.CheckCircle,
                            label = "Unban",
                            color = SuccessGreen,
                            enabled = enabled,
                            onClick = { onAction(PendingModerationAction.UNBAN) },
                        )
                    } else {
                        AdminActionChip(
                            icon = Icons.Filled.DirectionsRun,
                            label = "Kick",
                            color = WarningAmber,
                            enabled = enabled,
                            onClick = { onAction(PendingModerationAction.KICK) },
                        )
                        AdminActionChip(
                            icon = Icons.Filled.Block,
                            label = "Ban",
                            color = NexisError,
                            enabled = enabled,
                            onClick = { onAction(PendingModerationAction.BAN) },
                        )
                    }
                }
                AdminActionChip(
                    icon = Icons.Filled.AllInclusive,
                    label = "Unlimited",
                    color = SuccessGreen,
                    enabled = enabled,
                    onClick = { onAction(PendingModerationAction.UNLIMITED) },
                )
                AdminActionChip(
                    icon = Icons.Filled.HourglassTop,
                    label = "Limit",
                    color = WarningAmber,
                    enabled = enabled,
                    onClick = { onAction(PendingModerationAction.LIMIT) },
                )
                if (usedToday > 0L) {
                    AdminActionChip(
                        icon = Icons.Filled.DeleteSweep,
                        label = "Reset",
                        color = InfoCyan,
                        enabled = enabled,
                        onClick = { onAction(PendingModerationAction.RESET_USAGE) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminActionChip(
    icon: ImageVector,
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = if (enabled) 0.14f else 0.06f),
        border = BorderStroke(1.dp, color.copy(alpha = if (enabled) 0.42f else 0.16f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color.copy(alpha = if (enabled) 1f else 0.5f),
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = if (enabled) 1f else 0.5f),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NexisCharcoal.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = NexisTextMuted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.38f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun LimitPresetRow(
    currentValue: String,
    onSelect: (Int) -> Unit,
) {
    val presets = listOf(5, 10, 15, 25, 50, 100)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        presets.forEach { preset ->
            val selected = currentValue == preset.toString()
            FilterChip(
                selected = selected,
                onClick = { onSelect(preset) },
                label = { Text("$preset/day") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = WarningAmber.copy(alpha = 0.22f),
                    selectedLabelColor = WarningAmber,
                    containerColor = NexisSurfaceElevated,
                    labelColor = NexisTextSecondary,
                ),
            )
        }
    }
}
