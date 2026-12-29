package com.muffinai.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image as SkiaImage

private val ObsidianBg = Color(0xFFD5DDE8)
private val ObsidianPanel = Color(0xFFE3E9F2)
private val ObsidianCard = Color(0xFFECF1F7)
private val ObsidianElevated = Color(0xFFF3F6FB)
private val WarmOrange = Color(0xFFC62828)
private val WarmAmber = Color(0xFF1D5FD6)
private val WarmOrangeContainer = Color(0xFFF4D9DA)
private val BorderSubtle = Color(0xFFB3C0D3)
private val TextPrimary = Color(0xFF0F172A)
private val TextSecondary = Color(0xFF394860)
private val TextMuted = Color(0xFF5D6D85)
private val SuccessMint = Color(0xFF15803D)

private val ZarbDesktopScheme = lightColorScheme(
    primary = WarmOrange,
    onPrimary = Color(0xFFF9FBFD),
    primaryContainer = WarmOrangeContainer,
    onPrimaryContainer = WarmOrange,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianPanel,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
)

private fun loadResourceImageBitmap(path: String): ImageBitmap? = runCatching {
    val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(path)
        ?: return@runCatching null
    val bytes = stream.use { it.readAllBytes() }
    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
}.getOrNull()

fun main() = application {
    val windowState = rememberWindowState(width = 1200.dp, height = 800.dp)
    val appIconPainter = remember {
        loadResourceImageBitmap("zarb_logo.jpg")?.let { androidx.compose.ui.graphics.painter.BitmapPainter(it) }
    }

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "Zarb-AI — The Better Version Of Lunar",
        icon = appIconPainter,
        undecorated = true,
    ) {
        MaterialTheme(colorScheme = ZarbDesktopScheme) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg)
                    .border(1.dp, BorderSubtle),
            ) {
                WindowDraggableArea(modifier = Modifier.fillMaxWidth()) {
                    MacOsZarbTitleBar(
                        isMaximized = windowState.placement == WindowPlacement.Maximized,
                        onExit = ::exitApplication,
                        onMinimize = { windowState.isMinimized = true },
                        onCloseOrToggle = {
                            windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                                WindowPlacement.Floating
                            } else {
                                WindowPlacement.Maximized
                            }
                        },
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    MuffinDesktopRoot()
                }
            }
        }
    }
}

@Composable
private fun MacOsZarbTitleBar(
    isMaximized: Boolean,
    onExit: () -> Unit,
    onMinimize: () -> Unit,
    onCloseOrToggle: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(ObsidianPanel)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // macOS-style traffic lights: Red (Exit), Dark Orange (Minimize), Green (Close/Toggle)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MacTrafficDot(color = Color(0xFFFF5F57), symbol = "×", onClick = onExit)
                MacTrafficDot(color = Color(0xFFE65100), symbol = "−", onClick = onMinimize)
                MacTrafficDot(
                    color = Color(0xFF28C840),
                    symbol = if (isMaximized) "⤢" else "×",
                    onClick = onCloseOrToggle,
                )
            }
            Text(
                text = "Zarb-AI — The Better Version Of Lunar",
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "Side-by-Side Mode",
                color = TextMuted,
                fontSize = 11.sp,
            )
        }
        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
    }
}

@Composable
private fun MacTrafficDot(
    color: Color,
    symbol: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(0.8.dp, Color.Black.copy(alpha = 0.28f), CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = symbol,
            color = Color.Black.copy(alpha = 0.68f),
            fontSize = 10.sp,
            lineHeight = 10.sp,
        )
    }
}

@Composable
private fun MuffinDesktopRoot() {
    var showSplash by remember { mutableStateOf(true) }
    val logoBitmap = remember { loadResourceImageBitmap("zarb_logo.jpg") }

    LaunchedEffect(Unit) {
        delay(1200)
        showSplash = false
    }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
    ) { isSplash ->
        if (isSplash) {
            MuffinDesktopSplash(logoBitmap = logoBitmap)
        } else {
            MuffinDesktopWorkspace(logoBitmap = logoBitmap)
        }
    }
}

@Composable
private fun MuffinDesktopSplash(logoBitmap: ImageBitmap?) {
    val scale = remember { Animatable(0.76f) }
    val alpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(340)) }
        launch {
            scale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            )
        }
        launch { progress.animateTo(1f, tween(1050, easing = FastOutSlowInEasing)) }
    }

    val spin = rememberInfiniteTransition()
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFFF3F6FB), ObsidianBg),
                    radius = 900f,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.scale(scale.value).alpha(alpha.value),
        ) {
            Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(WarmAmber.copy(alpha = 0f), WarmAmber, WarmOrange, WarmAmber.copy(alpha = 0f)),
                        ),
                        startAngle = angle,
                        sweepAngle = 220f,
                        useCenter = false,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap,
                        contentDescription = "Zarb-AI",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(106.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, WarmAmber.copy(alpha = 0.55f), CircleShape),
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = WarmOrangeContainer,
                        modifier = Modifier.size(106.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = WarmAmber, modifier = Modifier.size(44.dp))
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Zarb-AI",
                    color = TextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = "The Better Version Of Lunar · Windows Edition",
                    color = TextSecondary,
                    fontSize = 13.sp,
                )
            }

            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ObsidianElevated),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value.coerceIn(0.05f, 1f))
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(WarmOrange, WarmAmber))),
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun MuffinDesktopWorkspace(logoBitmap: ImageBitmap?) {
    val scope = rememberCoroutineScope()
    val client = remember { GeminiDesktopClient() }
    val messages = remember { mutableStateListOf<DesktopChatMessage>() }
    var draft by remember { mutableStateOf("") }
    var selectedModel by remember { mutableStateOf(DesktopModel.MAKI_V2) }
    var permissions by remember { mutableStateOf(WindowsControlExecutor.loadPermissions()) }
    var isThinking by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var vfxEnabled by remember { mutableStateOf(true) }
    var unfilteredAi by remember { mutableStateOf(true) }
    var cursorPos by remember { mutableStateOf(Offset(540f, 340f)) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val pulseTransition = rememberInfiniteTransition()
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    val rainPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
    )

    fun runDirectCommand(command: DesktopCommand) {
        val result = WindowsControlExecutor.execute(command, permissions)
        statusBanner = result.summary
        if (!result.executed && result.missingPermission != null) {
            messages += DesktopChatMessage(
                id = System.nanoTime(),
                role = "model",
                text = result.summary,
                actionNote = WindowsControlExecutor.commandLabel(command),
                missingPermission = result.missingPermission,
                pendingCommand = command,
            )
        }
    }

    fun sendPrompt(overridePrompt: String? = null) {
        val promptText = (overridePrompt ?: draft).trim()
        if (promptText.isBlank() || isThinking) return
        if (overridePrompt == null) draft = ""

        val userMsg = DesktopChatMessage(id = System.nanoTime(), role = "user", text = promptText)
        val historySnapshot = messages.toList()
        messages += userMsg

        // Fast-path obvious local PC command if user typed a direct device command
        val localCmd = WindowsControlExecutor.parseLocalCommand(promptText)
        if (localCmd != null) {
            val res = WindowsControlExecutor.execute(localCmd, permissions)
            messages += DesktopChatMessage(
                id = System.nanoTime(),
                role = "model",
                text = res.summary,
                actionNote = WindowsControlExecutor.commandLabel(localCmd),
                missingPermission = res.missingPermission,
                pendingCommand = if (!res.executed) localCmd else null,
            )
            return
        }

        isThinking = true
        scope.launch {
            try {
                val rawReply = client.generateReply(
                    model = selectedModel,
                    history = historySnapshot,
                    userPrompt = promptText,
                    permissionsState = permissions,
                    unfiltered = unfilteredAi,
                )
                val parsed = WindowsControlExecutor.parseAiDirectives(rawReply)
                var firstMissing: DesktopPermissionGroup? = null
                var firstPending: DesktopCommand? = null
                val summaries = mutableListOf<String>()
                for (cmd in parsed.commands) {
                    val res = WindowsControlExecutor.execute(cmd, permissions)
                    summaries += res.summary
                    if (!res.executed && res.missingPermission != null && firstMissing == null) {
                        firstMissing = res.missingPermission
                        firstPending = cmd
                    }
                }
                messages += DesktopChatMessage(
                    id = System.nanoTime(),
                    role = "model",
                    text = parsed.cleanReply.ifBlank { summaries.joinToString("\n") },
                    actionNote = if (summaries.isNotEmpty()) summaries.joinToString(" · ") else null,
                    missingPermission = firstMissing,
                    pendingCommand = firstPending,
                )
            } catch (e: Exception) {
                val isMissingKey = e.message == "NO_API_KEY"
                messages += DesktopChatMessage(
                    id = System.nanoTime(),
                    role = "model",
                    text = if (isMissingKey) {
                        "Add your Gemini API key in Settings (top-left gear) or set the GEMINI_API_KEY environment variable so I can think online. Local Windows controls work right away!"
                    } else {
                        "Something tripped me up: ${e.message ?: "Unknown error"}"
                    },
                )
                if (isMissingKey) showSettingsDialog = true
            } finally {
                isThinking = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .onPointerEvent(PointerEventType.Move) { event ->
                event.changes.firstOrNull()?.position?.let { cursorPos = it }
            },
    ) {
        if (vfxEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF93C5FD).copy(alpha = 0.24f), Color.Transparent),
                        center = cursorPos,
                        radius = 380f * pulse,
                    ),
                    center = cursorPos,
                    radius = 380f * pulse,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(WarmOrange.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.65f, 40f),
                        radius = 520f,
                    ),
                    center = Offset(size.width * 0.65f, 40f),
                    radius = 520f,
                )
                // Falling Christmas Snow & Ice particles on desktop
                val count = 28
                for (i in 0 until count) {
                    val xf = ((i * 137) % 100) / 100f
                    val speed = 1f + (i % 3) * 0.35f
                    val yf = ((rainPhase * speed + (i * 0.19f)) % 1f)
                    val px = xf * size.width
                    val py = yf * size.height
                    val tint = when (i % 3) {
                        0 -> Color.White.copy(alpha = 0.72f)
                        1 -> Color(0xFF60A5FA).copy(alpha = 0.42f)
                        else -> WarmOrange.copy(alpha = 0.25f)
                    }
                    drawCircle(color = tint, radius = 3.5f + (i % 3) * 2f, center = Offset(px, py))
                }
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Left Sidebar
            Surface(
                color = ObsidianPanel.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.width(276.dp).fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = "Zarb-AI",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, WarmAmber.copy(alpha = 0.5f), CircleShape),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Zarb-AI", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("The Better Version Of Lunar", color = TextMuted, fontSize = 11.sp)
                        }
                        IconButton(onClick = { showSettingsDialog = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = TextSecondary)
                        }
                    }

                    Button(
                        onClick = {
                            messages.clear()
                            statusBanner = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarmOrange, contentColor = Color(0xFFF9FBFD)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("New Chat", fontWeight = FontWeight.SemiBold)
                    }

                    HorizontalDivider(color = BorderSubtle)

                    Text("MODEL INTELLIGENCE", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DesktopModel.entries.forEach { model ->
                            val active = model == selectedModel
                            Surface(
                                onClick = { selectedModel = model },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) WarmOrangeContainer else ObsidianCard,
                                border = BorderStroke(1.dp, if (active) WarmOrange else BorderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                    Text(
                                        text = model.displayName,
                                        color = if (active) WarmAmber else TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = model.subtitle,
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = BorderSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("WINDOWS CONTROLS", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${permissions.grantedCount}/3 allowed",
                            color = if (permissions.grantedCount == 3) SuccessMint else WarmAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { showPermissionsDialog = true },
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickControlButton(Icons.AutoMirrored.Outlined.VolumeDown, "Vol -", Modifier.weight(1f)) {
                                runDirectCommand(DesktopCommand.VolumeDown)
                            }
                            QuickControlButton(Icons.AutoMirrored.Outlined.VolumeUp, "Vol +", Modifier.weight(1f)) {
                                runDirectCommand(DesktopCommand.VolumeUp)
                            }
                            QuickControlButton(Icons.AutoMirrored.Outlined.VolumeOff, "Mute", Modifier.weight(1f)) {
                                runDirectCommand(DesktopCommand.ToggleMute)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickControlButton(Icons.Filled.PlayArrow, "Play/Pause", Modifier.weight(1f)) {
                                runDirectCommand(DesktopCommand.MediaControl("play_pause"))
                            }
                            QuickControlButton(Icons.Filled.BrightnessHigh, "75% Light", Modifier.weight(1f)) {
                                runDirectCommand(DesktopCommand.SetBrightness(75))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickControlButton(Icons.Filled.FolderOpen, "Explorer", Modifier.weight(1f)) {
                                runDirectCommand(DesktopCommand.LaunchApp("explorer"))
                            }
                            QuickControlButton(Icons.Filled.Lock, "Lock PC", Modifier.weight(1f)) {
                                runDirectCommand(DesktopCommand.LockWorkstation)
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    OutlinedButton(
                        onClick = { showPermissionsDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Device Permissions", color = TextPrimary, fontSize = 13.sp)
                    }
                }
            }

            // Main Chat Area
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 28.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Status Pill
                AnimatedVisibility(visible = statusBanner != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ObsidianElevated,
                        border = BorderStroke(1.dp, WarmOrange.copy(alpha = 0.45f)),
                        modifier = Modifier.padding(bottom = 10.dp),
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            color = WarmAmber,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.widthIn(max = 580.dp),
                        ) {
                            if (logoBitmap != null) {
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = "Zarb-AI",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, WarmAmber.copy(alpha = 0.45f), CircleShape),
                                )
                            }
                            Text(
                                text = "Hey, what are we building or solving today?",
                                color = TextPrimary,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Ask deep technical questions, plan projects, or tell Zarb-AI to adjust your Windows PC.",
                                color = TextSecondary,
                                fontSize = 14.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(
                                    "Turn volume up",
                                    "Help debug a Kotlin coroutine leak",
                                    "Open Windows display settings",
                                ).forEach { starter ->
                                    Surface(
                                        onClick = { sendPrompt(starter) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = ObsidianCard,
                                        border = BorderStroke(1.dp, BorderSubtle),
                                    ) {
                                        Text(
                                            text = starter,
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).widthIn(max = 820.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            MessageBubble(
                                msg = msg,
                                onAllowPermission = { perm, pendingCmd ->
                                    permissions = WindowsControlExecutor.setPermission(perm, true)
                                    if (pendingCmd != null) {
                                        val res = WindowsControlExecutor.execute(pendingCmd, permissions)
                                        statusBanner = res.summary
                                    }
                                },
                            )
                        }
                        if (isThinking) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = WarmAmber,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text("${selectedModel.displayName} is thinking...", color = TextSecondary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Composer
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text("Ask Zarb-AI anything, or type a Windows command...", color = TextMuted) },
                            maxLines = 6,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                cursorColor = WarmAmber,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown &&
                                        keyEvent.key == Key.Enter &&
                                        !keyEvent.isShiftPressed
                                    ) {
                                        sendPrompt()
                                        true
                                    } else {
                                        false
                                    }
                                },
                        )
                        Surface(
                            onClick = { sendPrompt() },
                            shape = CircleShape,
                            color = if (draft.isNotBlank() && !isThinking) WarmOrange else ObsidianElevated,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = if (draft.isNotBlank() && !isThinking) Color(0xFFF9FBFD) else TextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPermissionsDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionsDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Windows Device Permissions", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Choose exactly what Zarb-AI is allowed to control on your computer.",
                        color = TextSecondary,
                        fontSize = 13.sp,
                    )
                    DesktopPermissionGroup.entries.forEach { group ->
                        val granted = permissions.isGranted(group)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianElevated,
                            border = BorderStroke(1.dp, if (granted) WarmOrange.copy(alpha = 0.5f) else BorderSubtle),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(group.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(group.description, color = TextMuted, fontSize = 12.sp)
                                }
                                Switch(
                                    checked = granted,
                                    onCheckedChange = { permissions = WindowsControlExecutor.setPermission(group, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFFF9FBFD),
                                        checkedTrackColor = WarmOrange,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        permissions = WindowsControlExecutor.grantAllPermissions()
                        showPermissionsDialog = false
                    },
                ) { Text("Allow All", color = WarmAmber) }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionsDialog = false }) { Text("Done", color = TextSecondary) }
            },
        )
    }

    if (showSettingsDialog) {
        var apiKeyInput by remember { mutableStateOf(if (client.hasEnvKey()) "" else client.getApiKey()) }
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Zarb-AI Settings", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (client.hasEnvKey()) "Using GEMINI_API_KEY from environment" else "Gemini API Key (saved locally)",
                            color = TextPrimary,
                            fontSize = 14.sp,
                        )
                    }
                    if (!client.hasEnvKey()) {
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            placeholder = { Text("Paste Gemini API key (optional if using env var)", color = TextMuted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = WarmOrange,
                                unfocusedBorderColor = BorderSubtle,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Snowfall & Frost VFX", color = TextPrimary, fontSize = 14.sp)
                        Switch(
                            checked = vfxEnabled,
                            onCheckedChange = { vfxEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFF9FBFD), checkedTrackColor = WarmOrange),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Unfiltered Mode (Can Say Anything)", color = TextPrimary, fontSize = 14.sp)
                        Switch(
                            checked = unfilteredAi,
                            onCheckedChange = { unfilteredAi = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = WarmOrange),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!client.hasEnvKey()) {
                            client.saveUserApiKey(apiKeyInput)
                        }
                        showSettingsDialog = false
                    },
                ) { Text("Save", color = WarmAmber) }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Close", color = TextSecondary) }
            },
        )
    }
}

@Composable
private fun QuickControlButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = WarmAmber, modifier = Modifier.size(16.dp))
            Text(label, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MessageBubble(
    msg: DesktopChatMessage,
    onAllowPermission: (DesktopPermissionGroup, DesktopCommand?) -> Unit,
) {
    val isUser = msg.role == "user"
    val clipboard = LocalClipboardManager.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isUser) WarmOrangeContainer else ObsidianCard,
            border = BorderStroke(1.dp, if (isUser) WarmOrange.copy(alpha = 0.5f) else BorderSubtle),
            modifier = Modifier.widthIn(max = 680.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = msg.text,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        fontFamily = if (msg.text.contains("```")) FontFamily.Monospace else FontFamily.SansSerif,
                    )
                }

                if (msg.actionNote != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianElevated,
                        border = BorderStroke(1.dp, if (msg.missingPermission != null) WarmOrange else SuccessMint.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = if (msg.missingPermission != null) Icons.Filled.Security else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (msg.missingPermission != null) WarmAmber else SuccessMint,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = msg.actionNote,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (msg.missingPermission != null) {
                                TextButton(
                                    onClick = { onAllowPermission(msg.missingPermission, msg.pendingCommand) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                ) {
                                    Text("Allow", color = WarmAmber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { clipboard.setText(AnnotatedString(msg.text)) }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = TextMuted, modifier = Modifier.size(13.dp))
                            Text("Copy", color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
