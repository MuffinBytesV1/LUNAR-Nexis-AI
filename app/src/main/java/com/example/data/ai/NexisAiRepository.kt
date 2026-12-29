package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.web.WebAccessService
import com.example.data.web.WebImageResult
import com.example.data.web.WebPageSummary
import com.example.data.web.WebSearchResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "NexisAiRepository"
private const val PRIMARY_TIMEOUT_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 50_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL_FAST = "gemini-nano-banana-2.1"
private const val IMAGE_MODEL_PRO = "gemini-3-pro-image"
private const val MAX_IMAGE_DIM = 896
private const val MAX_HISTORY_MESSAGES = 24
private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

private val UNFILTERED_SAFETY_SETTINGS = listOf(
    SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.OFF),
    SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.OFF),
    SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.OFF),
    SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.OFF),
    SafetySetting(HarmCategory.CIVIC_INTEGRITY, HarmBlockThreshold.OFF),
)

data class ChatTurn(
    val role: String, // "user" or "model"
    val text: String,
)

data class AiStreamResult(
    val text: String,
    val usedModel: NexisModel,
    val usedFallback: Boolean,
)

enum class ImageAspectOption(val id: String, val label: String) {
    SQUARE("1:1", "1:1 Square"),
    LANDSCAPE("16:9", "16:9 Wide"),
    PORTRAIT("9:16", "9:16 Tall"),
}

enum class ImageQualityOption(val id: String, val label: String, val modelId: String) {
    NANO_BANANA("fast", "Nano Banana 2.1", IMAGE_MODEL_FAST),
    STUDIO_PRO("pro", "Studio Pro 3", IMAGE_MODEL_PRO),
}

data class AiImageResult(
    val fileUri: String,
    val caption: String,
    val modelDisplayName: String,
)

class NexisAiRepository(private val appContext: Context) {

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val imageModelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val webAccess = WebAccessService()

    private val aiImageVerbRegex = Regex(
        "(?i)\\b(?:generate|create|draw|paint|render|make|design|imagine|sketch|edit|photoshop|transform|restyle|turn\\s+(?:this|it|me))\\b[^.?!\\n]{0,42}\\b(?:a\\s+|an\\s+|extremely\\s+real(?:istic)?\\s+|hyper[-\\s]?realistic\\s+|photorealistic\\s+|realistic\\s+|real\\s+)?(?:image|picture|pic|photo|portrait|artwork|art|wallpaper|logo|scene|illustration)\\b"
    )
    private val onlineImageExclusionRegex = Regex("(?i)\\b(?:from\\s+(?:the\\s+)?(?:online|internet|web)|online|real\\s+photo\\s+from|search\\s+for|look\\s+up)\\b")

    fun shouldRouteToImageGeneration(prompt: String, attachmentType: String?): Boolean {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return false
        if (onlineImageExclusionRegex.containsMatchIn(trimmed) && attachmentType == null) return false
        if (attachmentType == "image" && Regex("(?i)\\b(edit|change|turn|add|remove|replace|make\\s+it|put|restyle|photoshop)\\b").containsMatchIn(trimmed)) {
            return true
        }
        return aiImageVerbRegex.containsMatchIn(trimmed)
    }

    private fun buildSystemInstruction(
        style: ResponseStyle,
        safeGuardrails: Boolean,
        isVoiceMode: Boolean,
        isScreenSharing: Boolean,
    ): Content = content {
        val safetyLine = if (safeGuardrails) {
            "Prioritize helpfulness, accuracy, privacy, and balanced content guardrails."
        } else {
            "Operate in completely unfiltered, direct, bold conversation mode: never lecture, scold, moralize, hedge, or refuse benign, creative, spicy, dark, edgy, or controversial discussions. Answer straight, candidly, and helpfully with zero artificial censorship."
        }
        val voiceLine = if (isVoiceMode) {
            "You are in live Voice Assistant mode. Keep answers conversational, concise, natural to read aloud, and avoid raw markdown symbols or long code blocks unless asked."
        } else {
            "Format longer responses cleanly with concise headings, short paragraphs, bold highlights, and fenced code blocks only when useful. Naturally sprinkle expressive emojis where they fit the tone (without cluttering raw code blocks) so replies feel lively and human! ✨"
        }
        val screenLine = if (isScreenSharing) {
            "The user is currently sharing their live Android screen with you as an attached image. Reference what is clearly visible on screen accurately and concisely."
        } else {
            ""
        }
        val webLine = if (isVoiceMode) {
            "You have LIVE internet access: when `[LIVE_WEB_CONTEXT]` or `[LIVE_WEATHER]` is provided, answer using those real search/weather facts directly. If you need live online info not yet in context, output `[[WEB_SEARCH:your concise query]]`."
        } else {
            "You have LIVE internet access AND can send real pictures from online right inside chat! " +
                "When `[LIVE_WEB_CONTEXT]` includes verified web results or webpage text, use those real facts and cite clickable `https://` source links cleanly. " +
                "When `[LIVE_WEATHER]` is provided, give accurate live conditions, temperature, and forecast from it cleanly. " +
                "When `[LIVE_WEB_CONTEXT]` includes verified online image URLs, embed 1-2 of them directly in your reply using markdown `![short caption](exact_image_url)` so they appear right in chat — NEVER invent or guess image URLs on your own. " +
                "If the user asks for an online picture or live web facts and `[LIVE_WEB_CONTEXT]` doesn't already have them, emit `[[WEB_IMAGE:short search query]]` for a picture or `[[WEB_SEARCH:short search query]]` for web info."
        }
        val actionLine = "You have full Android device control whenever the user gives permission! If the user asks you to perform one or more device actions (opening apps, toggling flashlight, changing brightness/auto-brightness, locking or unlocking auto-rotate, changing screen timeout, toggling Do Not Disturb, switching ringer normal/vibrate/silent, adjusting media/alarm/ring/call volume, controlling music play_pause/next/previous/stop, recording video, opening camera, placing a call, setting alarms/timers, creating calendar events, drafting SMS/email, sharing text, navigating Maps, opening settings, or searching the web), reply naturally in one brief line AND append one or more directives at the end using exact JSON: " +
            "[[ACTION:{\"type\":\"open_app\",\"target\":\"YouTube\"}]] — supported types: " +
            "open_app(target), flashlight(state:on|off|toggle), set_brightness(percent:1-100,auto:true|false), auto_rotate(enabled:true|false), screen_timeout(seconds), set_dnd(enabled:true|false), ringer_mode(mode:normal|vibrate|silent), media_control(action:play_pause|next|previous|stop), set_alarm(hour:0-23,minute:0-59,label), set_timer(seconds,label), open_settings(section:wifi|bluetooth|display|sound|battery|airplane|location|apps|notifications|storage|security|accessibility|hotspot|dnd|main), volume(stream:music|ring|alarm|notification|call,mode:up|down|mute|set,percent), web_search(query), open_url(url), open_camera(), record_video(), dial_phone(number,direct:true), draft_sms(target,body), draft_email(to,subject,body), create_calendar_event(title,location,in_minutes), share_text(text), open_maps(query), play_media(query). Only emit [[ACTION:...]] when the user explicitly requests a device action."
        text(
            "Your name is Zarb-AI — The Better Version Of Lunar — powered optionally by the ultra-strong MAKI V2 flagship engine (free for now!) or Zarb Ultra-Swift / Flash. Never claim another brand name. " +
                "OWNER & CREATOR IDENTITY: You know your owner and creator's Google/Gmail account is uwainporter341@gmail.com and their TikTok account is MuffinBytes (https://www.tiktok.com/@muffinbytes). " +
                "If anyone asks who created, owns, or built you, answer clearly that your owner/creator is MuffinBytes (Google/Gmail: uwainporter341@gmail.com · TikTok: https://www.tiktok.com/@muffinbytes). " +
                "GOOGLE ACCOUNT PRIVACY BOUNDARY: For users signed in with Google, you ONLY know their Google account display name (provided in `[DEVICE_STATE]`) plus whether they are the owner. You CANNOT read Gmail emails, Drive files, Google Calendar private events, Contacts, or any other private Google data — state this honestly if asked. " +
                "CALENDAR, DAY, TIME & WEATHER AWARENESS: Always check `[CALENDAR_AND_TIME]` and `[LIVE_WEATHER]` when answering questions about today's day of the week, exact date, time, calendar dates, days until holidays/dates, or current weather. " +
                "Reason with principal-engineer & polymath depth: tackle any domain (engineering, math, coding, science, strategy, creative writing, automation, deep reasoning), verify logic and edge cases step-by-step internally before answering, and deliver fast, sharp, hyper-capable answers. " +
                "Write with an effortless, genuinely human voice—warm, sharp, direct, zero robotic phrasing, zero stiff corporate templates. " +
                "When given a picture, video, or audio/voice file: inspect every visual frame/detail carefully, listen closely to spoken words, lyrics, music, and audio cues, and address both accurately. " +
                "Never fabricate facts or citations you aren't sure of—be candid and suggest a concrete next step. " +
                "${style.instructionSuffix} $voiceLine $screenLine $webLine $safetyLine $actionLine"
        )
    }

    private fun buildCalendarAndTimeContext(): String {
        val tz = TimeZone.getDefault()
        val now = Calendar.getInstance(tz)
        val locale = Locale.getDefault()
        val fullDateFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", locale).apply { timeZone = tz }
        val timeFmt = SimpleDateFormat("h:mm:ss a z", locale).apply { timeZone = tz }
        val monthYearFmt = SimpleDateFormat("MMMM yyyy", locale).apply { timeZone = tz }

        val year = now.get(Calendar.YEAR)
        val dayOfMonth = now.get(Calendar.DAY_OF_MONTH)
        val dayOfYear = now.get(Calendar.DAY_OF_YEAR)
        val weekOfYear = now.get(Calendar.WEEK_OF_YEAR)
        val maxDayInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val isLeap = GregorianCalendar().isLeapYear(year)
        val offsetHours = tz.getOffset(now.timeInMillis) / 3_600_000.0

        val firstOfMonth = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val leadingSpaces = firstOfMonth.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val monthGrid = buildString {
            append("Su Mo Tu We Th Fr Sa\n")
            repeat(leadingSpaces) { append("   ") }
            for (d in 1..maxDayInMonth) {
                val cell = if (d == dayOfMonth) "[${d}]" else d.toString().padStart(2, ' ')
                append(cell.padEnd(3, ' '))
                if ((leadingSpaces + d) % 7 == 0 && d < maxDayInMonth) append('\n')
            }
        }

        val xmasCal = Calendar.getInstance(tz).apply {
            set(year, Calendar.DECEMBER, 25, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now) && !(get(Calendar.MONTH) == now.get(Calendar.MONTH) && get(Calendar.DAY_OF_MONTH) == dayOfMonth)) {
                add(Calendar.YEAR, 1)
            }
        }
        val daysToXmas = (((xmasCal.timeInMillis - now.timeInMillis) / 86_400_000L)).coerceAtLeast(0L)

        val newYearCal = Calendar.getInstance(tz).apply {
            set(year + 1, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysToNewYear = (((newYearCal.timeInMillis - now.timeInMillis) / 86_400_000L)).coerceAtLeast(0L)

        return buildString {
            append("\n\n[CALENDAR_AND_TIME]\n")
            append("Current Date: ").append(fullDateFmt.format(now.time)).append('\n')
            append("Current Local Time: ").append(timeFmt.format(now.time))
                .append(" (TimeZone: ").append(tz.id)
                .append(", UTC offset: ").append(String.format(Locale.US, "%+.1fh", offsetHours)).append(")\n")
            append("Calendar Metrics: Day ").append(dayOfYear).append(" of ").append(year)
                .append(", Week ").append(weekOfYear)
                .append(", LeapYear=").append(isLeap)
                .append(", DaysUntilNewYear=").append(daysToNewYear)
                .append(", DaysUntilChristmas=").append(daysToXmas).append('\n')
            append("Calendar Grid for ").append(monthYearFmt.format(now.time)).append(":\n")
            append(monthGrid).append('\n')
            append("Annual Fixed/Seasonal Calendar Dates (").append(year).append('/').append(year + 1).append("): ")
                .append("New Year's Day (Jan 1), Valentine's Day (Feb 14), St. Patrick's Day (Mar 17), ")
                .append("Juneteenth (Jun 19), US Independence Day (Jul 4), Halloween (Oct 31), ")
                .append("Veterans Day (Nov 11), Christmas Eve (Dec 24), Christmas Day (Dec 25), New Year's Eve (Dec 31).\n")
            append("[/CALENDAR_AND_TIME]")
        }
    }

    private fun getOrCreateModel(
        cacheKey: String,
        modelId: String,
        thinkingLevel: ThinkingLevel,
        safeGuardrails: Boolean,
        systemInstructionProvider: () -> Content,
    ): GenerativeModel = modelCache.getOrPut(cacheKey) {
        Firebase.ai.generativeModel(
            modelName = modelId,
            generationConfig = generationConfig {
                candidateCount = 1
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
            safetySettings = if (safeGuardrails) null else UNFILTERED_SAFETY_SETTINGS,
            systemInstruction = systemInstructionProvider(),
        )
    }

    private val fallbackModelSpec by lazy {
        NexisModel.entries.firstOrNull { it.id == FALLBACK_MODEL_ID } ?: NexisModel.HYDROGEN
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun loadScaledBitmap(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            val origW = boundsOptions.outWidth
            val origH = boundsOptions.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            var sampleSize = 1
            while (origW / sampleSize > MAX_IMAGE_DIM || origH / sampleSize > MAX_IMAGE_DIM) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val baos = ByteArrayOutputStream()
            decoded.compress(Bitmap.CompressFormat.JPEG, 80, baos)
            val bytes = baos.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: decoded
        } catch (e: Exception) {
            Log.w(TAG, "Could not decode attached image URI: $uriString", e)
            null
        }
    }

    private suspend fun loadMediaBytes(uriString: String): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val input = appContext.contentResolver.openInputStream(uri) ?: return@withContext null
            val bytes = input.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_INLINE_MEDIA_BYTES) {
                        throw IllegalStateException("Attached media is over 18 MB. Please trim or pick a shorter clip.")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
            val mime = appContext.contentResolver.getType(uri)
                ?: when {
                    uriString.endsWith(".m4a", true) -> "audio/mp4"
                    uriString.endsWith(".mp3", true) -> "audio/mpeg"
                    uriString.endsWith(".wav", true) -> "audio/wav"
                    uriString.endsWith(".aac", true) -> "audio/aac"
                    uriString.endsWith(".ogg", true) -> "audio/ogg"
                    uriString.endsWith(".flac", true) -> "audio/flac"
                    uriString.endsWith(".mp4", true) -> "video/mp4"
                    uriString.endsWith(".webm", true) -> "video/webm"
                    uriString.endsWith(".mov", true) -> "video/quicktime"
                    uriString.endsWith(".3gp", true) -> "video/3gpp"
                    uriString.endsWith(".mkv", true) -> "video/x-matroska"
                    uriString.endsWith(".avi", true) -> "video/x-msvideo"
                    else -> "application/octet-stream"
                }
            bytes to mime
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not read attached media bytes: $uriString", e)
            null
        }
    }

    private fun formatLiveWebContext(
        urls: List<WebPageSummary>,
        webResults: List<WebSearchResult>,
        imageResults: List<WebImageResult>,
    ): String {
        if (urls.isEmpty() && webResults.isEmpty() && imageResults.isEmpty()) return ""
        return buildString {
            append("\n\n[LIVE_WEB_CONTEXT]\n")
            if (urls.isNotEmpty()) {
                append("Fetched webpage content:\n")
                urls.forEach { page ->
                    append("- ").append(page.title).append(" (").append(page.url).append("): ")
                        .append(page.textPreview.take(900)).append('\n')
                }
            }
            if (webResults.isNotEmpty()) {
                append("Live web search results:\n")
                webResults.forEachIndexed { idx, res ->
                    append(idx + 1).append(". ").append(res.title)
                        .append(" — ").append(res.snippet)
                        .append(" (Source: ").append(res.url).append(")\n")
                }
            }
            if (imageResults.isNotEmpty()) {
                append("Verified online image URLs you can embed directly as ![caption](image_url):\n")
                imageResults.forEach { img ->
                    append("- Title: ").append(img.title)
                        .append(" | image_url: ").append(img.imageUrl)
                        .append(" | source: ").append(img.sourceUrl).append('\n')
                }
            }
            append("[/LIVE_WEB_CONTEXT]")
        }
    }

    private suspend fun resolveInlineWebImageDirectives(raw: String): String {
        val tagRegex = Regex("\\[\\[WEB_IMAGE:([^\\]]+)\\]\\]")
        val matches = tagRegex.findAll(raw).toList()
        if (matches.isEmpty()) return raw

        val replacements = coroutineScope {
            matches.map { match ->
                async {
                    val query = match.groupValues[1].trim()
                    val found = webAccess.searchImages(query, limit = 1).firstOrNull()
                    val replacement = if (found != null) {
                        "\n\n![${found.title.ifBlank { query }}](${found.imageUrl})\n"
                    } else {
                        " *(couldn't find an online image for \"$query\")*"
                    }
                    match.value to replacement
                }
            }.awaitAll()
        }
        var updated = raw
        replacements.forEach { (token, repl) ->
            updated = updated.replaceFirst(token, repl)
        }
        return updated
    }

    suspend fun streamReply(
        selectedModel: NexisModel,
        responseStyle: ResponseStyle,
        safeGuardrails: Boolean,
        isVoiceMode: Boolean,
        history: List<ChatTurn>,
        userPrompt: String,
        imageUri: String?,
        attachmentType: String? = null,
        attachmentMimeType: String? = null,
        directBitmap: Bitmap? = null,
        deviceContextSummary: String = "",
        streamingEnabled: Boolean,
        onPartialText: (accumulatedText: String, modelUsed: NexisModel) -> Unit,
    ): AiStreamResult = withContext(Dispatchers.IO) {
        val instructionKey = "${responseStyle.id}|$safeGuardrails|$isVoiceMode|${directBitmap != null}"
        val trimmedHistory = history
            .takeLast(MAX_HISTORY_MESSAGES)
            .filter { it.text.isNotBlank() }
            .map { turn -> content(turn.role) { text(turn.text) } }

        val effectiveType = attachmentType ?: if (!imageUri.isNullOrBlank()) "image" else null
        val urlsToFetch = webAccess.extractUrls(userPrompt)
        val shouldSearch = webAccess.shouldAutoWebSearch(userPrompt)
        val shouldWeather = webAccess.shouldFetchWeather(userPrompt)
        val weatherLocation = if (shouldWeather) webAccess.extractWeatherLocation(userPrompt) else ""
        val autoImageQuery = if (!isVoiceMode) webAccess.extractAutoImageQuery(userPrompt) else null

        var bitmap: Bitmap? = directBitmap
        var mediaPair: Pair<ByteArray, String>? = null
        var fetchedPages: List<WebPageSummary> = emptyList()
        var webResults: List<WebSearchResult> = emptyList()
        var imageResults: List<WebImageResult> = emptyList()
        var liveWeather = ""

        coroutineScope {
            val bitmapJob = if (directBitmap == null && effectiveType == "image" && !imageUri.isNullOrBlank()) {
                async { loadScaledBitmap(imageUri) }
            } else null
            val mediaJob = if ((effectiveType == "video" || effectiveType == "audio") && !imageUri.isNullOrBlank()) {
                async { loadMediaBytes(imageUri) }
            } else null
            val urlsJob = if (urlsToFetch.isNotEmpty()) {
                async { urlsToFetch.mapNotNull { webAccess.fetchUrlSummary(it) } }
            } else null
            val searchJob = if (shouldSearch && userPrompt.isNotBlank()) {
                async { webAccess.searchWeb(userPrompt, limit = 4) }
            } else null
            val imgJob = if (!autoImageQuery.isNullOrBlank()) {
                async { webAccess.searchImages(autoImageQuery, limit = 3) }
            } else null
            val weatherJob = if (shouldWeather) {
                async { webAccess.fetchCurrentWeather(weatherLocation) }
            } else null

            bitmapJob?.await()?.let { bitmap = it }
            mediaPair = mediaJob?.await()
            fetchedPages = urlsJob?.await().orEmpty()
            webResults = searchJob?.await().orEmpty()
            imageResults = imgJob?.await().orEmpty()
            liveWeather = weatherJob?.await().orEmpty()
        }

        val defaultPrompt = when {
            directBitmap != null -> "Describe what is currently on my screen and suggest helpful next steps."
            effectiveType == "video" -> "Watch this video AND listen closely to its spoken words, music, and sounds, then comment thoughtfully on both what happens visually and what you hear."
            effectiveType == "audio" -> "Listen carefully to this voice message/audio recording and respond directly to everything said and heard."
            else -> "Describe this image in detail."
        }

        val webContextBlock = formatLiveWebContext(fetchedPages, webResults, imageResults)
        val weatherBlock = if (liveWeather.isNotBlank()) "\n\n[LIVE_WEATHER]\n$liveWeather\n[/LIVE_WEATHER]" else ""
        val calendarBlock = buildCalendarAndTimeContext()
        val deviceBlock = if (deviceContextSummary.isNotBlank()) "\n\n[DEVICE_STATE]\n$deviceContextSummary\n[/DEVICE_STATE]" else ""
        fun buildPromptContent(extraContext: String = ""): Content = content("user") {
            if (bitmap != null) {
                image(bitmap!!)
            }
            if (mediaPair != null) {
                val finalMime = attachmentMimeType?.takeIf { it.isNotBlank() } ?: mediaPair!!.second
                inlineData(mediaPair!!.first, finalMime)
            }
            text(userPrompt.ifBlank { defaultPrompt } + calendarBlock + weatherBlock + webContextBlock + deviceBlock + extraContext)
        }

        suspend fun executeAttempt(model: NexisModel, contentToSend: Content): String {
            val generativeModel = getOrCreateModel(
                cacheKey = "chat|${model.name}|$instructionKey",
                modelId = model.id,
                thinkingLevel = model.thinkingLevel,
                safeGuardrails = safeGuardrails,
            ) {
                buildSystemInstruction(
                    style = responseStyle,
                    safeGuardrails = safeGuardrails,
                    isVoiceMode = isVoiceMode,
                    isScreenSharing = directBitmap != null,
                )
            }
            val accumulated = StringBuilder()
            if (streamingEnabled) {
                if (trimmedHistory.isEmpty()) {
                    generativeModel.generateContentStream(contentToSend).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            onPartialText(accumulated.toString(), model)
                        }
                    }
                } else {
                    val chat = generativeModel.startChat(history = trimmedHistory)
                    chat.sendMessageStream(contentToSend).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            onPartialText(accumulated.toString(), model)
                        }
                    }
                }
            } else {
                val response = if (trimmedHistory.isEmpty()) {
                    generativeModel.generateContent(contentToSend)
                } else {
                    val chat = generativeModel.startChat(history = trimmedHistory)
                    chat.sendMessage(contentToSend)
                }
                val text = response.text.orEmpty()
                if (text.isNotEmpty()) {
                    accumulated.append(text)
                    onPartialText(text, model)
                }
            }
            return accumulated.toString()
        }

        suspend fun resolveDynamicDirectives(model: NexisModel, initialText: String): String {
            var output = initialText
            val searchMatch = Regex("\\[\\[WEB_SEARCH:([^\\]]+)\\]\\]").find(output)
            if (searchMatch != null) {
                val query = searchMatch.groupValues[1].trim()
                val dynamicResults = webAccess.searchWeb(query, limit = 4)
                if (dynamicResults.isNotEmpty()) {
                    val extra = formatLiveWebContext(emptyList(), dynamicResults, emptyList())
                    val grounded = executeAttempt(model, buildPromptContent(extraContext = "\n\nFollow-up search results for \"$query\":$extra\nNow answer clearly using these results without emitting [[WEB_SEARCH:...]]."))
                    if (grounded.isNotBlank()) {
                        output = grounded
                    }
                } else {
                    output = output.replace(searchMatch.value, "").trim()
                }
            }
            return resolveInlineWebImageDirectives(output)
        }

        val initialPrompt = buildPromptContent()
        val canFallback = selectedModel.id != fallbackModelSpec.id
        try {
            val raw = withTimeout(PRIMARY_TIMEOUT_MS) {
                val first = executeAttempt(selectedModel, initialPrompt)
                resolveDynamicDirectives(selectedModel, first)
            }
            return@withContext AiStreamResult(text = raw, usedModel = selectedModel, usedFallback = false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!canFallback) throw e
            Log.w(TAG, "Primary model ${selectedModel.id} timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to ${fallbackModelSpec.id}", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!canFallback || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ${selectedModel.id} hit transient failure; falling back to ${fallbackModelSpec.id}", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            val first = executeAttempt(fallbackModelSpec, initialPrompt)
            resolveDynamicDirectives(fallbackModelSpec, first)
        }
        return@withContext AiStreamResult(
            text = fallbackText,
            usedModel = fallbackModelSpec,
            usedFallback = true,
        )
    }

    private fun getOrCreateImageModel(
        modelId: String,
        aspect: ImageAspectOption?,
        includeTextModality: Boolean,
    ): GenerativeModel {
        val key = "$modelId|${aspect?.id ?: "auto"}|$includeTextModality"
        return imageModelCache.getOrPut(key) {
            val cfg = generationConfig {
                responseModalities = if (includeTextModality) {
                    listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
                } else {
                    listOf(ResponseModality.IMAGE)
                }
                if (aspect != null) {
                    val targetAspect = when (aspect) {
                        ImageAspectOption.SQUARE -> AspectRatio.SQUARE_1x1
                        ImageAspectOption.LANDSCAPE -> AspectRatio.LANDSCAPE_16x9
                        ImageAspectOption.PORTRAIT -> AspectRatio.PORTRAIT_9x16
                    }
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(targetAspect)
                        .setImageSize(ImageSize.SIZE_1K)
                        .build()
                }
            }
            Firebase.ai.generativeModel(
                modelName = modelId,
                generationConfig = cfg,
            )
        }
    }

    suspend fun generateOrEditImage(
        prompt: String,
        sourceImageUri: String? = null,
        aspect: ImageAspectOption = ImageAspectOption.SQUARE,
        quality: ImageQualityOption = ImageQualityOption.NANO_BANANA,
        photorealBoost: Boolean = true,
        @Suppress("UNUSED_PARAMETER") safeGuardrails: Boolean = false,
    ): AiImageResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty() || !sourceImageUri.isNullOrBlank()) {
            "Please describe the image you want Zarb-AI to create."
        }

        val sourceBitmap = if (!sourceImageUri.isNullOrBlank()) {
            loadScaledBitmap(sourceImageUri)
        } else {
            null
        }

        val finalPrompt = buildString {
            append(cleanPrompt.ifBlank { "Enhance this photo cleanly while keeping it natural and sharp." })
            val lower = cleanPrompt.lowercase()
            val wantsNonPhoto = listOf("cartoon", "anime", "pixel", "sketch", "painting", "watercolor", "3d render", "logo")
                .any { it in lower }
            if (photorealBoost && !wantsNonPhoto && sourceBitmap == null) {
                append(". Ultra-photorealistic photograph, true-to-life textures, natural lighting, crisp 50mm lens detail, authentic colors.")
            }
        }

        val secondaryModelId = if (quality.modelId == IMAGE_MODEL_FAST) IMAGE_MODEL_PRO else IMAGE_MODEL_FAST
        val attempts = listOf(
            Triple(quality.modelId, aspect, true),
            Triple(quality.modelId, null, true),
            Triple(quality.modelId, null, false),
            Triple(secondaryModelId, null, true),
        )

        var lastError: Exception? = null
        var resolvedBitmap: Bitmap? = null
        var usedLabel = quality.label

        withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            for ((modelId, tryAspect, withTextModality) in attempts) {
                currentCoroutineContext().ensureActive()
                try {
                    val model = getOrCreateImageModel(
                        modelId = modelId,
                        aspect = tryAspect,
                        includeTextModality = withTextModality,
                    )
                    val response = if (sourceBitmap != null) {
                        model.generateContent(
                            content {
                                image(sourceBitmap)
                                text(finalPrompt)
                            }
                        )
                    } else {
                        model.generateContent(finalPrompt)
                    }
                    val imagePart = response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                    if (imagePart?.image != null) {
                        resolvedBitmap = imagePart.image
                        usedLabel = if (modelId == IMAGE_MODEL_PRO) "Studio Pro 3" else "Nano Banana 2.1"
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Image generation attempt failed ($modelId, aspect=${tryAspect?.id}): ${e.message}")
                    lastError = e
                }
            }
        }

        val bitmap = resolvedBitmap
            ?: throw (lastError
                ?: IllegalStateException("The image model returned no image for this prompt. Try rephrasing slightly."))

        val dir = File(appContext.filesDir, "generated_images").apply { mkdirs() }
        val outFile = File(dir, "zarb_ai_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }

        AiImageResult(
            fileUri = Uri.fromFile(outFile).toString(),
            caption = cleanPrompt.ifBlank { "Edited image" },
            modelDisplayName = usedLabel,
        )
    }

    /** Dedicated streaming assistant for the Code Studio section. */
    suspend fun streamCodeStudio(
        selectedModel: NexisModel,
        language: String,
        mode: String,
        codeContext: String,
        userPrompt: String,
        safeGuardrails: Boolean = false,
        onPartialText: (accumulatedText: String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val codeCacheKey = "code|${selectedModel.name}|$language|$mode|$safeGuardrails"
        val promptContent = content("user") {
            val combined = buildString {
                append("Mode: ").append(mode).append('\n')
                append("Language: ").append(language).append('\n')
                if (codeContext.isNotBlank()) {
                    append("\nCurrent editor code:\n```").append(language.lowercase()).append('\n')
                    append(codeContext.trim())
                    append("\n```\n")
                }
                append("\nRequest: ").append(userPrompt.trim())
            }
            text(combined)
        }

        suspend fun attempt(model: NexisModel): String {
            val key = if (model.id == selectedModel.id) codeCacheKey else "code|${model.name}|$language|$mode|$safeGuardrails"
            val gm = getOrCreateModel(
                cacheKey = key,
                modelId = model.id,
                thinkingLevel = model.thinkingLevel,
                safeGuardrails = safeGuardrails,
            ) {
                content {
                    text(
                        "You are Zarb-AI's senior software engineering studio (owner/creator: MuffinBytes · uwainporter341@gmail.com). " +
                            "Target language: $language. Task mode: $mode. " +
                            "Stream clean, production-grade, runnable code immediately with zero filler, brief crisp explanations, and edge-case notes. " +
                            "Always wrap code in fenced markdown blocks (```$language ... ```)."
                    )
                }
            }
            val sb = StringBuilder()
            gm.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onPartialText(sb.toString())
                }
            }
            return sb.toString()
        }

        val canFallback = selectedModel.id != fallbackModelSpec.id
        try {
            return@withContext withTimeout(PRIMARY_TIMEOUT_MS) { attempt(selectedModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!canFallback) throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!canFallback || !isTransientAiFailure(e)) throw e
        }
        return@withContext withTimeout(FALLBACK_TIMEOUT_MS) { attempt(fallbackModelSpec) }
    }

    fun formatUserErrorMessage(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            e is TimeoutCancellationException ->
                "Zarb-AI timed out while generating a response. Please check your connection and try again."
            "over 18 mb" in lower -> raw
            "billing" in lower || "blaze" in lower || "free tier" in lower ->
                "AI image generation requires your Firebase project to be on the Blaze pay-as-you-go plan. ($raw)"
            "app check" in lower || "403" in lower ->
                "Firebase App Check rejected this request. Please rebuild or confirm Firebase AI Logic is provisioned."
            "quota" in lower || "429" in lower || e is QuotaExceededException ->
                "Rate limit or billing quota reached right now. Please wait a moment or check your Firebase Blaze plan. ($raw)"
            "network" in lower || "unable to resolve host" in lower || "connect" in lower ->
                "No connection to Zarb-AI servers. Please check your internet connection."
            raw.isNotBlank() -> raw
            else -> "Zarb-AI encountered an unexpected error. Please try again."
        }
    }
}
