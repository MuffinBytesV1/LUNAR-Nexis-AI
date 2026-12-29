package com.example.ui.mii

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.maki.MakiWebSource
import com.example.data.ai.maki.MiiKnowledgeBase

/**
 * Permanent creator message required at the top of the application.
 */
@Composable
fun MiiCreatorBanner(
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MiiPalette.BannerBg,
        border = BorderStroke(1.dp, MiiPalette.BannerBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("mii_creator_banner"),
    ) {
        Text(
            text = MiiKnowledgeBase.CREATOR_BANNER_EXACT,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = MiiPalette.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/**
 * Transparent Mii character mascot logo rendered cleanly with no white background.
 */
@Composable
fun MiiCharacterLogo(
    size: Dp,
    contentDescription: String = stringResource(R.string.cd_mii_logo),
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        Image(
            painter = painterResource(R.drawable.img_mii_logo),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    } else {
        AsyncImage(
            model = R.drawable.img_mii_logo,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    }
}

/**
 * Small transparent Mii character that spins continuously in place beside
 * an actively generating response and stops cleanly once complete.
 */
@Composable
fun MiiSpinningTypingIndicator(
    isSpinning: Boolean,
    size: Dp = 26.dp,
    modifier: Modifier = Modifier,
) {
    val angle = if (isSpinning) {
        val transition = rememberInfiniteTransition(label = "mii_spin")
        val rot by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "mii_spin_angle",
        )
        rot
    } else {
        0f
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle }
            .testTag(if (isSpinning) "mii_typing_spinner_active" else "mii_typing_spinner_idle"),
    ) {
        MiiCharacterLogo(
            size = size,
            contentDescription = if (isSpinning) "Mii AI is thinking" else "Mii AI",
        )
    }
}

/**
 * Signature circular red Send button with a pure white upward arrow.
 * Smooth spring press animation, clear disabled state when empty, and Stop mode when generating.
 */
@Composable
fun MiiRedSendButton(
    enabled: Boolean,
    isGenerating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && (enabled || isGenerating)) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 550f),
        label = "send_btn_scale",
    )

    val containerColor = when {
        isGenerating -> MiiPalette.SendRed
        enabled && pressed -> MiiPalette.SendRedPressed
        enabled -> MiiPalette.SendRed
        else -> MiiPalette.SendRedDisabled
    }
    val iconTint = if (enabled || isGenerating) MiiPalette.White else MiiPalette.White.copy(alpha = 0.7f)
    val label = if (isGenerating) stringResource(R.string.cd_stop_generation) else stringResource(R.string.cd_send_message)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled || isGenerating,
                role = Role.Button,
                onClick = { if (isGenerating) onStop() else onSend() },
            )
            .semantics { contentDescription = label }
            .testTag(if (isGenerating) "stop_button" else "send_button"),
    ) {
        Surface(
            color = containerColor,
            shape = CircleShape,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isGenerating) Icons.Filled.Stop else Icons.Filled.ArrowUpward,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

/**
 * Clickable verified web source chips rendered beneath AI responses.
 */
@Composable
fun MiiSourceChipsRow(
    sources: List<MakiWebSource>,
    modifier: Modifier = Modifier,
) {
    if (sources.isEmpty()) return
    val context = LocalContext.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 6.dp),
    ) {
        sources.forEach { src ->
            Surface(
                color = MiiPalette.SurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MiiPalette.Border),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { openExternalUri(context, src.url) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = MiiPalette.LinkBlue,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = src.title.ifBlank { Uri.parse(src.url).host ?: "Source" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MiiPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Displays a generated AI image inline with a working Save-to-Gallery action.
 */
@Composable
fun MiiGeneratedImageCard(
    imageUri: String,
    caption: String,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MiiPalette.SurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MiiPalette.Border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("generated_image_card"),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AsyncImage(
                model = Uri.parse(imageUri),
                contentDescription = caption.ifBlank { "Generated image" },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiiPalette.Black),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = caption.ifBlank { "Generated with MAKI V2" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MiiPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = MiiPalette.Surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MiiPalette.BorderLight),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSave)
                        .testTag("save_generated_image_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Save image",
                            tint = MiiPalette.TextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelMedium,
                            color = MiiPalette.TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

private sealed class MarkdownSegment {
    data class TextBlock(val text: String) : MarkdownSegment()
    data class CodeBlock(val language: String, val code: String) : MarkdownSegment()
}

/**
 * Lightweight markdown renderer with copyable fenced code blocks and clickable
 * https:// and mailto: links for TikTok and creator email.
 */
@Composable
fun MiiRichMarkdownText(
    markdown: String,
    textColor: Color = MiiPalette.TextPrimary,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val segments = remember(markdown) { splitMarkdownSegments(markdown) }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.CodeBlock -> CodeBlockCard(
                    language = segment.language,
                    code = segment.code,
                    onCopy = {
                        copyTextToClipboard(context, "Mii AI code", segment.code)
                        Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                    },
                )
                is MarkdownSegment.TextBlock -> {
                    val annotated = remember(segment.text, textColor) {
                        buildMarkdownAnnotatedString(segment.text, textColor)
                    }
                    @Suppress("DEPRECATION")
                    ClickableText(
                        text = annotated,
                        style = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                        onClick = { offset ->
                            annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                                .firstOrNull()?.item?.let { url ->
                                    openExternalUri(context, url)
                                }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    onCopy: () -> Unit,
) {
    Surface(
        color = Color(0xFF101014),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MiiPalette.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF191920))
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            ) {
                Text(
                    text = language.ifBlank { "code" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MiiPalette.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy code",
                        tint = MiiPalette.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Copy",
                        style = MaterialTheme.typography.labelSmall,
                        color = MiiPalette.TextSecondary,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = MiiMonoFont,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    ),
                    color = Color(0xFFE7E7F0),
                )
            }
        }
    }
}

private fun splitMarkdownSegments(raw: String): List<MarkdownSegment> {
    val result = mutableListOf<MarkdownSegment>()
    val regex = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)(?:```|$)")
    var lastEnd = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > lastEnd) {
            val text = raw.substring(lastEnd, match.range.first).trim('\n')
            if (text.isNotEmpty()) result += MarkdownSegment.TextBlock(text)
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trimEnd('\n')
        result += MarkdownSegment.CodeBlock(lang, code)
        lastEnd = match.range.last + 1
    }
    if (lastEnd < raw.length) {
        val tail = raw.substring(lastEnd).trim('\n')
        if (tail.isNotEmpty()) result += MarkdownSegment.TextBlock(tail)
    }
    if (result.isEmpty() && raw.isNotBlank()) {
        result += MarkdownSegment.TextBlock(raw)
    }
    return result
}

private val INLINE_TOKEN_REGEX = Regex(
    "(\\[([^\\]]+)]\\(((?:https?|mailto):[^)\\s]+)\\))" + // markdown link
        "|(\\*\\*([^*]+)\\*\\*)" + // bold
        "|(`([^`]+)`)" + // inline code
        "|((?:https?://|mailto:)[^\\s)\\]>]+)" + // bare url / mailto
        "|(\\*([^\\n*]+)\\*)" // italic
)

private fun buildMarkdownAnnotatedString(text: String, baseColor: Color): AnnotatedString =
    buildAnnotatedString {
        val lines = text.split('\n')
        lines.forEachIndexed { index, rawLine ->
            val headingMatch = Regex("^(#{1,4})\\s+(.*)$").matchEntire(rawLine)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length
                val content = headingMatch.groupValues[2]
                val size = when (level) {
                    1 -> 19.sp
                    2 -> 17.5.sp
                    else -> 16.sp
                }
                pushStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = size,
                        color = baseColor,
                    )
                )
                appendInlineMarkdown(content)
                pop()
            } else {
                val bulletMatch = Regex("^[-*]\\s+(.*)$").matchEntire(rawLine)
                if (bulletMatch != null) {
                    append("•  ")
                    appendInlineMarkdown(bulletMatch.groupValues[1])
                } else {
                    appendInlineMarkdown(rawLine)
                }
            }
            if (index < lines.lastIndex) append('\n')
        }
    }

private fun AnnotatedString.Builder.appendInlineMarkdown(line: String) {
    var lastEnd = 0
    for (match in INLINE_TOKEN_REGEX.findAll(line)) {
        if (match.range.first > lastEnd) {
            append(line.substring(lastEnd, match.range.first))
        }
        when {
            match.groups[1] != null -> {
                val label = match.groupValues[2]
                val url = match.groupValues[3]
                val start = length
                pushStyle(
                    SpanStyle(
                        color = MiiPalette.LinkBlue,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.Medium,
                    )
                )
                append(label)
                pop()
                addStringAnnotation("URL", url, start, length)
            }
            match.groups[4] != null -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(match.groupValues[5])
                pop()
            }
            match.groups[6] != null -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = MiiMonoFont,
                        background = Color(0xFF282834),
                        color = Color(0xFFD8D8F5),
                    )
                )
                append(" ${match.groupValues[7]} ")
                pop()
            }
            match.groups[8] != null -> {
                val rawUrl = match.groupValues[8].trimEnd('.', ',', ';')
                val trailing = match.groupValues[8].removePrefix(rawUrl)
                val start = length
                pushStyle(
                    SpanStyle(
                        color = MiiPalette.LinkBlue,
                        textDecoration = TextDecoration.Underline,
                    )
                )
                append(rawUrl)
                pop()
                addStringAnnotation("URL", rawUrl, start, length)
                if (trailing.isNotEmpty()) append(trailing)
            }
            match.groups[9] != null -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(match.groupValues[10])
                pop()
            }
        }
        lastEnd = match.range.last + 1
    }
    if (lastEnd < line.length) append(line.substring(lastEnd))
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun openExternalUri(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    val intent = if (trimmed.startsWith("mailto:", ignoreCase = true)) {
        Intent(Intent.ACTION_SENDTO, Uri.parse(trimmed))
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, "No app found to open link", Toast.LENGTH_SHORT).show()
    }
}
