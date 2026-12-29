package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.actions.DevicePermissionsStatus
import com.example.data.actions.InstalledAppInfo
import com.example.data.actions.PhoneCommand
import com.example.ui.theme.LocalNexisVisualExtras
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisSuccess
import com.example.ui.theme.NexisSurfaceElevated
import com.example.ui.theme.NexisSurfaceHigh
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import com.example.ui.theme.NexisTextSecondary

private data class QuickControlTile(
    val label: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val command: PhoneCommand,
    val tag: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneActionsSheet(
    isFlashlightOn: Boolean,
    installedApps: List<InstalledAppInfo>,
    permissionsStatus: DevicePermissionsStatus = DevicePermissionsStatus(),
    onRefreshPermissions: () -> Unit = {},
    onOpenPermissionSetting: (String) -> Unit = {},
    onExecuteCommand: (PhoneCommand) -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = LocalNexisVisualExtras.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showPermissionsPanel by remember { mutableStateOf(permissionsStatus.grantedCount < permissionsStatus.totalCount) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onRefreshPermissions()
    }

    val controls = listOf(
        QuickControlTile(
            label = if (isFlashlightOn) "Torch ON" else "Torch OFF",
            icon = if (isFlashlightOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
            active = isFlashlightOn,
            command = PhoneCommand.Flashlight(null),
            tag = "action_torch",
        ),
        QuickControlTile(
            label = "Bright 50%",
            icon = Icons.Filled.BrightnessMedium,
            command = PhoneCommand.SetBrightness(50, auto = false),
            tag = "action_bright_50",
        ),
        QuickControlTile(
            label = "Bright Max",
            icon = Icons.Filled.BrightnessHigh,
            command = PhoneCommand.SetBrightness(100, auto = false),
            tag = "action_bright_100",
        ),
        QuickControlTile(
            label = "DND On",
            icon = Icons.Filled.DoNotDisturbOn,
            command = PhoneCommand.SetDoNotDisturb(true),
            tag = "action_dnd_on",
        ),
        QuickControlTile(
            label = "Vibrate",
            icon = Icons.Filled.Vibration,
            command = PhoneCommand.SetRingerMode("vibrate"),
            tag = "action_vibrate",
        ),
        QuickControlTile(
            label = "Auto-Rotate",
            icon = Icons.Filled.ScreenRotation,
            command = PhoneCommand.SetAutoRotate(true),
            tag = "action_rotate",
        ),
        QuickControlTile(
            label = "Vol Up",
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            command = PhoneCommand.AdjustVolume("up"),
            tag = "action_vol_up",
        ),
        QuickControlTile(
            label = "Vol Down",
            icon = Icons.AutoMirrored.Filled.VolumeDown,
            command = PhoneCommand.AdjustVolume("down"),
            tag = "action_vol_down",
        ),
        QuickControlTile(
            label = "Mute",
            icon = Icons.AutoMirrored.Filled.VolumeOff,
            command = PhoneCommand.AdjustVolume("mute"),
            tag = "action_mute",
        ),
        QuickControlTile(
            label = "Play/Pause",
            icon = Icons.Filled.PlayArrow,
            command = PhoneCommand.MediaControl("play_pause"),
            tag = "action_media_play",
        ),
        QuickControlTile(
            label = "Next Track",
            icon = Icons.Filled.SkipNext,
            command = PhoneCommand.MediaControl("next"),
            tag = "action_media_next",
        ),
        QuickControlTile(
            label = "Camera",
            icon = Icons.Filled.CameraAlt,
            command = PhoneCommand.OpenCamera,
            tag = "action_camera",
        ),
        QuickControlTile(
            label = "Record Vid",
            icon = Icons.Filled.Videocam,
            command = PhoneCommand.RecordVideo,
            tag = "action_video",
        ),
        QuickControlTile(
            label = "Wi-Fi",
            icon = Icons.Filled.Wifi,
            command = PhoneCommand.OpenSettings("wifi"),
            tag = "action_wifi",
        ),
        QuickControlTile(
            label = "Bluetooth",
            icon = Icons.Filled.Bluetooth,
            command = PhoneCommand.OpenSettings("bluetooth"),
            tag = "action_bluetooth",
        ),
        QuickControlTile(
            label = "5m Timer",
            icon = Icons.Filled.Timer,
            command = PhoneCommand.SetTimer(300, "Zarb-AI 5 min Timer"),
            tag = "action_timer",
        ),
        QuickControlTile(
            label = "Alarm 7AM",
            icon = Icons.Filled.Alarm,
            command = PhoneCommand.SetAlarm(7, 0, "Morning Alarm"),
            tag = "action_alarm",
        ),
        QuickControlTile(
            label = "Event",
            icon = Icons.Filled.Event,
            command = PhoneCommand.CreateCalendarEvent("Reminder from Zarb-AI"),
            tag = "action_calendar",
        ),
        QuickControlTile(
            label = "Battery",
            icon = Icons.Filled.BatteryChargingFull,
            command = PhoneCommand.OpenSettings("battery"),
            tag = "action_battery",
        ),
        QuickControlTile(
            label = "Maps",
            icon = Icons.Filled.Map,
            command = PhoneCommand.OpenMaps("nearby"),
            tag = "action_maps",
        ),
        QuickControlTile(
            label = "Settings",
            icon = Icons.Filled.Settings,
            command = PhoneCommand.OpenSettings("main"),
            tag = "action_settings",
        ),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NexisCharcoal,
        contentColor = NexisTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Device Control",
                            style = MaterialTheme.typography.headlineSmall,
                            color = NexisTextPrimary,
                        )
                        Surface(
                            onClick = { showPermissionsPanel = !showPermissionsPanel },
                            shape = RoundedCornerShape(50),
                            color = if (permissionsStatus.grantedCount == permissionsStatus.totalCount) {
                                NexisSuccess.copy(alpha = 0.16f)
                            } else {
                                NexisOrangeContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (permissionsStatus.grantedCount == permissionsStatus.totalCount) {
                                    NexisSuccess.copy(alpha = 0.5f)
                                } else {
                                    NexisOrange.copy(alpha = 0.55f)
                                },
                            ),
                            modifier = Modifier.testTag("toggle_permissions_hub"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (permissionsStatus.grantedCount == permissionsStatus.totalCount) {
                                        Icons.Filled.CheckCircle
                                    } else {
                                        Icons.Filled.Security
                                    },
                                    contentDescription = null,
                                    tint = if (permissionsStatus.grantedCount == permissionsStatus.totalCount) {
                                        NexisSuccess
                                    } else {
                                        NexisOrangeBright
                                    },
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Permissions ${permissionsStatus.grantedCount}/${permissionsStatus.totalCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexisTextPrimary,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Grant permissions below for full system control, or ask Zarb-AI naturally (e.g. \"brightness 40% and turn on DND\").",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexisTextSecondary,
                    )
                }
            }

            item {
                AnimatedVisibility(visible = showPermissionsPanel) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NexisSurfaceElevated,
                        border = BorderStroke(1.dp, extras.borderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Device Access Permissions",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = NexisOrangeBright,
                            )
                            PermissionRow(
                                title = "System Settings (Brightness, Rotation, Timeout)",
                                granted = permissionsStatus.writeSettingsGranted,
                                onAllow = { onOpenPermissionSetting("write_settings") },
                                tag = "perm_write_settings",
                            )
                            PermissionRow(
                                title = "Do Not Disturb & Silent Mode",
                                granted = permissionsStatus.dndPolicyGranted,
                                onAllow = { onOpenPermissionSetting("dnd_policy") },
                                tag = "perm_dnd_policy",
                            )
                            PermissionRow(
                                title = "Direct Phone Calling",
                                granted = permissionsStatus.callPhoneGranted,
                                onAllow = {
                                    runtimePermLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE))
                                },
                                tag = "perm_call_phone",
                            )
                            PermissionRow(
                                title = "Microphone & Voice Control",
                                granted = permissionsStatus.micGranted,
                                onAllow = {
                                    val perms = buildList {
                                        add(Manifest.permission.RECORD_AUDIO)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                    runtimePermLauncher.launch(perms.toTypedArray())
                                },
                                tag = "perm_mic",
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                PermissionRow(
                                    title = "Background Alerts & Coach",
                                    granted = permissionsStatus.notificationsGranted,
                                    onAllow = {
                                        runtimePermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                    },
                                    tag = "perm_notifications",
                                )
                            }
                        }
                    }
                }
            }

            // Quick device control grid (3 columns)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    controls.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { item ->
                                Surface(
                                    onClick = {
                                        onExecuteCommand(item.command)
                                        val staysOpen = item.command is PhoneCommand.Flashlight ||
                                            item.command is PhoneCommand.AdjustVolume ||
                                            item.command is PhoneCommand.SetBrightness ||
                                            item.command is PhoneCommand.SetAutoRotate ||
                                            item.command is PhoneCommand.SetDoNotDisturb ||
                                            item.command is PhoneCommand.SetRingerMode ||
                                            item.command is PhoneCommand.MediaControl
                                        if (!staysOpen) {
                                            onDismiss()
                                        }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (item.active) NexisOrangeContainer else NexisSurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (item.active) NexisOrangeBright else extras.borderColor,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(item.tag),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                            tint = if (item.active) NexisOrangeBright else NexisTextPrimary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.active) NexisOrangeBright else NexisTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (installedApps.isNotEmpty()) {
                item {
                    HorizontalDivider(color = NexisSurfaceHigh, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = null,
                            tint = NexisOrangeBright,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Launch Installed Apps (${installedApps.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = NexisTextPrimary,
                        )
                    }
                }

                items(installedApps.take(24), key = { it.packageName }) { app ->
                    Surface(
                        onClick = {
                            onLaunchApp(app)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = NexisSurfaceElevated,
                        border = BorderStroke(1.dp, extras.borderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(NexisOrangeContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = app.label.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NexisOrangeBright,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = NexisTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexisOrange,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onAllow: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = NexisTextPrimary,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = { if (!granted) onAllow() },
            shape = RoundedCornerShape(50),
            color = if (granted) NexisSuccess.copy(alpha = 0.16f) else NexisOrange,
            modifier = Modifier.testTag(tag),
        ) {
            Text(
                text = if (granted) "Allowed" else "Grant",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (granted) NexisSuccess else com.example.ui.theme.NexisFrostWhite,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}
