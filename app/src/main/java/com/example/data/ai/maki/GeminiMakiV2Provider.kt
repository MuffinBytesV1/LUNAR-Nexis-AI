package com.example.data.ai.maki

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.web.WebAccessService
import com.example.data.web.WebPageSummary
import com.example.data.web.WebSearchResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiMakiV2Provider"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val IMAGE_MODEL_PRIMARY = "gemini-nano-banana-2.1"
private const val IMAGE_MODEL_FALLBACK = "gemini-3-pro-image"
private const val MAX_IMAGE_DIM = 1024
private const val MAX_HISTORY_MESSAGES = 30
private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)
private val WEB_SEARCH_DIRECTIVE_REGEX = Regex("\\[\\[WEB_SEARCH:([^\\]]+)\\]\\]")

/**
 * Firebase AI Logic (Gemini) implementation of the modular MAKI V2 provider contract.
 * Keeps safety guardrails permanently enabled while preserving Mii AI's humor and depth.
 */
class GeminiMakiV2Provider(
    private val appContext: Context,
    private val webAccess: WebAccessService = WebAccessService(),
) : MakiAiProvider {

    override val providerName: String = "MAKI V2 · Firebase AI Logic"

    private val chatModelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val imageModelCache = ConcurrentHashMap<String, GenerativeModel>()

    private fun getOrCreateChatModel(
        engine: MakiEngineOption,
        isVoiceMode: Boolean,
        isScreenSharing: Boolean,
        userDisplayName: String,
        userEmail: String,
    ): GenerativeModel {
        val key = "${engine.id}|$isVoiceMode|$isScreenSharing|${userDisplayName.take(24)}|${userEmail.take(36)}"
        return chatModelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = engine.id,
                generationConfig = generationConfig {
                    candidateCount = 1
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = engine.thinkingLevel
                    }
                },
                systemInstruction = content {
                    text(
                        MiiKnowledgeBase.buildSystemPrompt(
                            isVoiceMode = isVoiceMode,
                            isScreenSharing = isScreenSharing,
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                        )
                    )
                },
            )
        }
    }

    private fun getOrCreateImageModel(
        modelId: String,
        aspect: MakiImageAspect?,
        includeText: Boolean,
    ): GenerativeModel {
        val key = "$modelId|${aspect?.id ?: "auto"}|$includeText"
        return imageModelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelId,
                generationConfig = generationConfig {
                    responseModalities = if (includeText) {
                        listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
                    } else {
                        listOf(ResponseModality.IMAGE)
                    }
                    if (aspect != null) {
                        imageConfig = ImageConfig.builder()
                            .setAspectRatio(
                                when (aspect) {
                                    MakiImageAspect.SQUARE -> AspectRatio.SQUARE_1x1
                                    MakiImageAspect.LANDSCAPE -> AspectRatio.LANDSCAPE_16x9
                                    MakiImageAspect.PORTRAIT -> AspectRatio.PORTRAIT_9x16
                                }
                            )
                            .setImageSize(ImageSize.SIZE_1K)
                            .build()
                    }
                },
            )
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun buildDateHeader(): String {
        val fmt = SimpleDateFormat("EEEE, MMMM d, yyyy · h:mm a z", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
        return "[CURRENT_DATE_TIME: ${fmt.format(Date())}]"
    }

    private fun formatWebContext(
        pages: List<WebPageSummary>,
        results: List<WebSearchResult>,
    ): String {
        if (pages.isEmpty() && results.isEmpty()) return ""
        return buildString {
            append("\n\n[LIVE_WEB_CONTEXT]\n")
            if (pages.isNotEmpty()) {
                append("Fetched webpage content:\n")
                pages.forEach { p ->
                    append("- ").append(p.title).append(" (").append(p.url).append("): ")
                        .append(p.textPreview.take(1000)).append('\n')
                }
            }
            if (results.isNotEmpty()) {
                append("Live web search results (cite with clickable markdown links):\n")
                results.forEachIndexed { idx, r ->
                    append(idx + 1).append(". ").append(r.title)
                        .append(" — ").append(r.snippet)
                        .append(" (URL: ").append(r.url).append(")\n")
                }
            }
            append("[/LIVE_WEB_CONTEXT]")
        }
    }

    private fun collectSources(
        pages: List<WebPageSummary>,
        results: List<WebSearchResult>,
    ): List<MakiWebSource> {
        val list = mutableListOf<MakiWebSource>()
        pages.forEach { p ->
            list.add(MakiWebSource(title = p.title, url = p.url, snippet = p.textPreview.take(140)))
        }
        results.forEach { r ->
            list.add(MakiWebSource(title = r.title, url = r.url, snippet = r.snippet))
        }
        return list.distinctBy { it.url }.take(6)
    }

    override suspend fun streamResponse(
        engine: MakiEngineOption,
        history: List<MakiConversationTurn>,
        prompt: String,
        attachment: MakiAttachment?,
        screenFrame: Bitmap?,
        forceWebSearch: Boolean,
        isVoiceMode: Boolean,
        userDisplayName: String,
        userEmail: String,
        onPartial: (accumulatedText: String, engineUsed: MakiEngineOption, sources: List<MakiWebSource>) -> Unit,
    ): MakiResponseResult = withContext(Dispatchers.IO) {
        val trimmedHistory = history
            .takeLast(MAX_HISTORY_MESSAGES)
            .filter { it.text.isNotBlank() }
            .map { turn -> content(turn.role) { text(turn.text) } }

        val urlsToFetch = webAccess.extractUrls(prompt)
        val shouldSearchVideos = webAccess.shouldSearchVideos(prompt)
        val shouldSearch = forceWebSearch ||
            webAccess.shouldAutoWebSearch(prompt) ||
            shouldSearchVideos ||
            MiiKnowledgeBase.isIketchumallTopic(prompt) ||
            MiiKnowledgeBase.isMiiOrWiiTopic(prompt) && (
                prompt.contains("app", ignoreCase = true) ||
                    prompt.contains("download", ignoreCase = true) ||
                    prompt.contains("animate", ignoreCase = true) ||
                    prompt.contains("news", ignoreCase = true)
                )

        // Safely copy live MediaProjection frame so an ImageReader swap never recycles mid-upload
        var attachedBitmap: Bitmap? = screenFrame?.let { frame ->
            runCatching {
                if (frame.isRecycled) null else frame.copy(Bitmap.Config.ARGB_8888, false)
            }.getOrNull()
        }
        var mediaPair: Pair<ByteArray, String>? = null
        var fetchedPages: List<WebPageSummary> = emptyList()
        var webResults: List<WebSearchResult> = emptyList()
        var videoResults: List<WebSearchResult> = emptyList()

        coroutineScope {
            val imgJob = if (screenFrame == null && attachment?.kind == MakiAttachmentKind.IMAGE) {
                async { loadScaledBitmap(attachment.uri) }
            } else null
            val mediaJob = if (attachment?.kind == MakiAttachmentKind.VIDEO || attachment?.kind == MakiAttachmentKind.AUDIO) {
                async { loadMediaBytes(attachment.uri) }
            } else null
            val urlJob = if (urlsToFetch.isNotEmpty()) {
                async { urlsToFetch.mapNotNull { webAccess.fetchUrlSummary(it) } }
            } else null
            val searchJob = if (shouldSearch && prompt.isNotBlank()) {
                val query = if (MiiKnowledgeBase.isIketchumallTopic(prompt)) {
                    "${prompt.trim()} tiktok music"
                } else {
                    prompt.trim()
                }
                async { webAccess.searchWeb(query, limit = 5) }
            } else null
            val videoJob = if (shouldSearchVideos && prompt.isNotBlank()) {
                async { webAccess.searchYouTubeVideos(prompt.trim(), limit = 4) }
            } else null

            imgJob?.await()?.let { attachedBitmap = it }
            mediaPair = mediaJob?.await()
            fetchedPages = urlJob?.await().orEmpty()
            webResults = searchJob?.await().orEmpty()
            videoResults = videoJob?.await().orEmpty()
        }

        val combinedWebResults = (webResults + videoResults).distinctBy { it.url.ifBlank { it.title } }.take(8)
        webResults = combinedWebResults

        val sources = collectSources(fetchedPages, webResults).toMutableList()
        val performedSearch = shouldSearch || urlsToFetch.isNotEmpty()

        val defaultPrompt = when {
            screenFrame != null -> "Look at what's currently on my screen and react naturally to it."
            attachment?.kind == MakiAttachmentKind.VIDEO ->
                "Analyze this video carefully — describe the visible actions, events, and any spoken dialogue or audio present."
            attachment?.kind == MakiAttachmentKind.AUDIO ->
                "Listen to this audio clip, transcribe the speech if present, summarize what you hear, and answer any spoken instructions."
            attachment?.kind == MakiAttachmentKind.IMAGE ->
                "Analyze this image in detail, identifying visible objects, text, style, and anything funny or notable."
            else -> prompt
        }

        val searchStatusNote = if (forceWebSearch && webResults.isEmpty() && fetchedPages.isEmpty()) {
            "\n\n[WEB_SEARCH_STATUS: Live web search returned no results for this query. Be honest about not finding live web sources.]"
        } else {
            ""
        }

        fun buildPayload(extraWebContext: String = ""): Content = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap!!)
            }
            if (mediaPair != null) {
                val mime = attachment?.mimeType?.takeIf { it.isNotBlank() } ?: mediaPair!!.second
                inlineData(mediaPair!!.first, mime)
            }
            val webBlock = formatWebContext(fetchedPages, webResults)
            text(
                buildString {
                    append(prompt.ifBlank { defaultPrompt })
                    append("\n\n").append(buildDateHeader())
                    append(webBlock)
                    append(searchStatusNote)
                    if (extraWebContext.isNotBlank()) append(extraWebContext)
                }
            )
        }

        suspend fun runAttempt(targetEngine: MakiEngineOption, payload: Content): String {
            val model = getOrCreateChatModel(
                engine = targetEngine,
                isVoiceMode = isVoiceMode,
                isScreenSharing = screenFrame != null,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
            )
            val sb = StringBuilder()
            val flow = if (trimmedHistory.isEmpty()) {
                model.generateContentStream(payload)
            } else {
                model.startChat(history = trimmedHistory).sendMessageStream(payload)
            }
            flow.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    // Strip trailing incomplete [[WEB_SEARCH: directive from live UI text
                    val visible = sb.toString().replace(Regex("\\[\\[WEB_SEARCH:[^\\]]*$"), "")
                    onPartial(visible, targetEngine, sources.toList())
                }
            }
            return sb.toString()
        }

        suspend fun maybeResolveDynamicSearch(targetEngine: MakiEngineOption, initial: String): String {
            val match = WEB_SEARCH_DIRECTIVE_REGEX.find(initial) ?: return initial
            val query = match.groupValues[1].trim()
            val dynamicResults = webAccess.searchWeb(query, limit = 5)
            return if (dynamicResults.isNotEmpty()) {
                sources.addAll(collectSources(emptyList(), dynamicResults))
                val distinct = sources.distinctBy { it.url }.take(6)
                sources.clear()
                sources.addAll(distinct)
                val extra = "\n\nFollow-up search results for \"$query\":${formatWebContext(emptyList(), dynamicResults)}\nAnswer clearly using these real sources with clickable markdown links. Do not emit [[WEB_SEARCH:...]]."
                runAttempt(targetEngine, buildPayload(extra))
            } else {
                initial.replace(match.value, "").trim()
                    .ifBlank { "I searched the web for \"$query\" and didn't find verified results right now." }
            }
        }

        val initialPayload = buildPayload()
        val canFallback = engine != MakiEngineOption.MAKI_SWIFT

        try {
            val finalText = withTimeout(PRIMARY_TIMEOUT_MS) {
                val first = runAttempt(engine, initialPayload)
                maybeResolveDynamicSearch(engine, first)
            }
            return@withContext MakiResponseResult(
                text = finalText,
                sources = sources.toList(),
                usedEngine = engine,
                usedFallback = false,
                performedWebSearch = performedSearch || sources.isNotEmpty(),
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!canFallback) throw e
            Log.w(TAG, "${engine.displayName} timed out; failing over to Swift", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!canFallback || !isTransientFailure(e)) throw e
            Log.w(TAG, "${engine.displayName} hit transient error; failing over to Swift", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            val first = runAttempt(MakiEngineOption.MAKI_SWIFT, initialPayload)
            maybeResolveDynamicSearch(MakiEngineOption.MAKI_SWIFT, first)
        }
        return@withContext MakiResponseResult(
            text = fallbackText,
            sources = sources.toList(),
            usedEngine = MakiEngineOption.MAKI_SWIFT,
            usedFallback = true,
            performedWebSearch = performedSearch || sources.isNotEmpty(),
        )
    }

    override suspend fun generateImage(
        prompt: String,
        sourceImageUri: String?,
        aspect: MakiImageAspect,
    ): MakiImageResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty() || !sourceImageUri.isNullOrBlank()) {
            "Describe the image you want Mii AI to generate."
        }
        val sourceBitmap = if (!sourceImageUri.isNullOrBlank()) loadScaledBitmap(sourceImageUri) else null

        val attempts = listOf(
            Triple(IMAGE_MODEL_PRIMARY, aspect, true),
            Triple(IMAGE_MODEL_PRIMARY, null, false),
            Triple(IMAGE_MODEL_FALLBACK, null, true),
        )

        var lastError: Exception? = null
        var outputBitmap: Bitmap? = null
        var usedLabel = "Nano Banana 2.1"

        withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            for ((modelId, tryAspect, includeText) in attempts) {
                currentCoroutineContext().ensureActive()
                try {
                    val model = getOrCreateImageModel(modelId, tryAspect, includeText)
                    val response = if (sourceBitmap != null) {
                        model.generateContent(
                            content {
                                image(sourceBitmap)
                                text(cleanPrompt.ifBlank { "Enhance this image cleanly." })
                            }
                        )
                    } else {
                        model.generateContent(cleanPrompt)
                    }
                    val imagePart = response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                    if (imagePart?.image != null) {
                        outputBitmap = imagePart.image
                        usedLabel = if (modelId == IMAGE_MODEL_FALLBACK) "Studio Pro 3" else "Nano Banana 2.1"
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Image generation attempt failed ($modelId): ${e.message}")
                    lastError = e
                }
            }
        }

        val bitmap = outputBitmap
            ?: throw (lastError ?: IllegalStateException("No image was returned by the model. Try rephrasing your prompt."))

        val dir = File(appContext.filesDir, "generated_images").apply { mkdirs() }
        val outFile = File(dir, "mii_ai_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        MakiImageResult(
            localFileUri = Uri.fromFile(outFile).toString(),
            prompt = cleanPrompt.ifBlank { "Generated image" },
            modelLabel = usedLabel,
        )
    }

    private suspend fun loadScaledBitmap(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (bounds.outWidth / sample > MAX_IMAGE_DIM || bounds.outHeight / sample > MAX_IMAGE_DIM) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@withContext null
            val baos = ByteArrayOutputStream()
            decoded.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            val bytes = baos.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: decoded
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode image URI: $uriString", e)
            null
        }
    }

    private suspend fun loadMediaBytes(uriString: String): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val stream = appContext.contentResolver.openInputStream(uri) ?: return@withContext null
            val bytes = stream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_INLINE_MEDIA_BYTES) {
                        throw IllegalStateException("Attached file exceeds the 18 MB inline limit. Please trim or pick a shorter clip.")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
            val mime = appContext.contentResolver.getType(uri)
                ?: when {
                    uriString.endsWith(".mp3", true) -> "audio/mpeg"
                    uriString.endsWith(".wav", true) -> "audio/wav"
                    uriString.endsWith(".m4a", true) -> "audio/mp4"
                    uriString.endsWith(".aac", true) -> "audio/aac"
                    uriString.endsWith(".ogg", true) -> "audio/ogg"
                    uriString.endsWith(".flac", true) -> "audio/flac"
                    uriString.endsWith(".mp4", true) -> "video/mp4"
                    uriString.endsWith(".webm", true) -> "video/webm"
                    uriString.endsWith(".mov", true) -> "video/quicktime"
                    else -> "application/octet-stream"
                }
            bytes to mime
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read media bytes: $uriString", e)
            null
        }
    }

    override fun formatUserError(error: Exception): String {
        val raw = error.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            error is TimeoutCancellationException ->
                "Mii AI timed out waiting for a reply. Check your connection and try again."
            "18 mb" in lower -> raw
            "billing" in lower || "blaze" in lower || "free tier" in lower ->
                "AI image generation requires your Firebase project to be on the Blaze pay-as-you-go plan. ($raw)"
            "app check" in lower || "403" in lower ->
                "Firebase App Check rejected this request (${if (raw.isNotBlank()) raw.take(180) else "HTTP 403"}). Try updating from the latest GitHub APK after refreshing AI Logic & App Check."
            "quota" in lower || "429" in lower || error is QuotaExceededException ->
                "Rate limit or quota reached right now. Wait a moment and try again. ($raw)"
            "network" in lower || "unable to resolve host" in lower || "connect" in lower ->
                "Couldn't reach Mii AI servers. Check your internet connection."
            raw.isNotBlank() -> raw
            else -> "Mii AI hit an unexpected hiccup. Try again in a second."
        }
    }
}
