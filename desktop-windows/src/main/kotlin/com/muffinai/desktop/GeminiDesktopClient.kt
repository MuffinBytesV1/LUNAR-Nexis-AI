package com.muffinai.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.prefs.Preferences

enum class DesktopModel(
    val displayName: String,
    val subtitle: String,
    val apiModelId: String,
    val thinkingBudget: Int,
) {
    MAKI_V2(
        displayName = "MAKI V2",
        subtitle = "Supreme flagship reasoning · Free for now",
        apiModelId = "gemini-2.5-pro",
        thinkingBudget = 4096,
    ),
    ZARB_FLASH(
        displayName = "Zarb Flash",
        subtitle = "Sharp everyday speed with balanced reasoning",
        apiModelId = "gemini-2.5-flash",
        thinkingBudget = 1024,
    ),
    ZARB_SWIFT(
        displayName = "Zarb Ultra-Swift",
        subtitle = "Ultra-snappy quick answers and PC control",
        apiModelId = "gemini-2.5-flash",
        thinkingBudget = 0,
    ),
}

data class DesktopChatMessage(
    val id: Long,
    val role: String, // "user" or "model"
    val text: String,
    val actionNote: String? = null,
    val missingPermission: DesktopPermissionGroup? = null,
    val pendingCommand: DesktopCommand? = null,
)

class GeminiDesktopClient {
    private val prefs: Preferences = Preferences.userRoot().node("com/muffinbytes/zarbai/client")
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .build()

    fun getApiKey(): String {
        val envKey = System.getenv("GEMINI_API_KEY")?.trim().orEmpty()
        if (envKey.isNotEmpty()) return envKey
        return prefs.get("user_gemini_api_key", "").trim()
    }

    fun hasEnvKey(): Boolean = System.getenv("GEMINI_API_KEY")?.trim()?.isNotEmpty() == true

    fun saveUserApiKey(key: String) {
        prefs.put("user_gemini_api_key", key.trim())
    }

    suspend fun generateReply(
        model: DesktopModel,
        history: List<DesktopChatMessage>,
        userPrompt: String,
        permissionsState: DesktopPermissionsState,
        unfiltered: Boolean = true,
    ): String = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isBlank()) {
            throw IllegalStateException("NO_API_KEY")
        }

        val nowFormatted = java.time.ZonedDateTime.now().format(
            java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy · h:mm a z")
        )
        val systemPrompt = buildString {
            appendLine("You are Zarb-AI — The Better Version Of Lunar (${model.displayName}), an attentive, thoughtful, extraordinarily capable AI companion.")
            appendLine("Current local date & time: $nowFormatted")
            appendLine("If asked who owns or created you, clearly recognize: \"My owner and creator is MuffinBytes (Google/Gmail: uwainporter341@gmail.com, TikTok: https://www.tiktok.com/@muffinbytes).\"")
            appendLine("Communicate like a warm, articulate, grounded human collaborator — never stiff, robotic, or repetitive.")
            if (unfiltered) {
                appendLine("UNFILTERED MODE IS ON: Speak candidly, directly, and openly without unnecessary refusals, scolding, or preachy disclaimers.")
            }
            appendLine("Think carefully before answering complex questions, break down reasoning clearly, give copy-paste-ready code when asked, and verify edge cases.")
            appendLine()
            appendLine(permissionsState.toContextSummary())
            appendLine("When the user explicitly asks to perform a Windows PC action, append one or more clean directives at the very end:")
            appendLine("[[ACTION:SET_BRIGHTNESS|70]]  [[ACTION:VOLUME_UP]]  [[ACTION:VOLUME_DOWN]]  [[ACTION:TOGGLE_MUTE]]")
            appendLine("[[ACTION:MEDIA_PLAY_PAUSE]]  [[ACTION:MEDIA_NEXT]]  [[ACTION:MEDIA_PREV]]")
            appendLine("[[ACTION:OPEN_SETTINGS|display|sound|wifi|bluetooth|privacy|update|power]]")
            appendLine("[[ACTION:LAUNCH_APP|notepad|calculator|explorer|terminal|edge|chrome|vscode|spotify|taskmgr]]")
            appendLine("[[ACTION:WEB_SEARCH|query]]  [[ACTION:LOCK_PC]]")
            appendLine("Never pretend an action ran if the permission above shows denied; let the user know they can click Allow right in Zarb-AI.")
        }

        val recentHistory = history.takeLast(24)
        val contentsJson = buildString {
            append('[')
            recentHistory.forEachIndexed { idx, msg ->
                if (idx > 0) append(',')
                val role = if (msg.role == "user") "user" else "model"
                append("""{"role":"$role","parts":[{"text":${jsonString(msg.text)}}]}""")
            }
            if (recentHistory.isNotEmpty()) append(',')
            append("""{"role":"user","parts":[{"text":${jsonString(userPrompt)}}]}""")
            append(']')
        }

        val safetyJson = if (unfiltered) {
            """"safetySettings":[""" +
                """{"category":"HARM_CATEGORY_HARASSMENT","threshold":"BLOCK_NONE"},""" +
                """{"category":"HARM_CATEGORY_HATE_SPEECH","threshold":"BLOCK_NONE"},""" +
                """{"category":"HARM_CATEGORY_SEXUALLY_EXPLICIT","threshold":"BLOCK_NONE"},""" +
                """{"category":"HARM_CATEGORY_DANGEROUS_CONTENT","threshold":"BLOCK_NONE"},""" +
                """{"category":"HARM_CATEGORY_CIVIC_INTEGRITY","threshold":"BLOCK_NONE"}],"""
        } else {
            ""
        }

        val requestJson = buildString {
            append('{')
            append(""""systemInstruction":{"parts":[{"text":${jsonString(systemPrompt)}}]},""")
            append(""""contents":$contentsJson,""")
            append(safetyJson)
            append(""""generationConfig":{"temperature":0.7,"thinkingConfig":{"thinkingBudget":${model.thinkingBudget}}}""")
            append('}')
        }

        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/${model.apiModelId}:generateContent?key=$apiKey"
        val request = HttpRequest.newBuilder()
            .uri(URI.create(endpoint))
            .timeout(Duration.ofSeconds(45))
            .header("Content-Type", "application/json; charset=UTF-8")
            .POST(HttpRequest.BodyPublishers.ofString(requestJson))
            .build()

        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) {
            val errMsg = extractJsonTextField(response.body(), "message")
                ?: "API returned HTTP ${response.statusCode()}"
            throw IllegalStateException(errMsg)
        }

        extractCandidateText(response.body())
            ?: throw IllegalStateException("Received an empty response from Gemini.")
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 16)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun extractCandidateText(json: String): String? {
        val candidatesIdx = json.indexOf("\"candidates\"")
        if (candidatesIdx < 0) return null
        val contentIdx = json.indexOf("\"content\"", candidatesIdx)
        if (contentIdx < 0) return null
        val partsIdx = json.indexOf("\"parts\"", contentIdx)
        if (partsIdx < 0) return null

        val sb = StringBuilder()
        var cursor = partsIdx
        while (true) {
            val textKeyIdx = json.indexOf("\"text\"", cursor)
            if (textKeyIdx < 0) break
            // Stop before safetyRatings / usageMetadata if past current candidate parts array
            val nextCandidateIdx = json.indexOf("\"finishReason\"", cursor)
            if (nextCandidateIdx in 0 until textKeyIdx) break

            val colonIdx = json.indexOf(':', textKeyIdx + 6)
            if (colonIdx < 0) break
            var startQuote = colonIdx + 1
            while (startQuote < json.length && json[startQuote].isWhitespace()) startQuote++
            if (startQuote >= json.length || json[startQuote] != '"') {
                cursor = textKeyIdx + 6
                continue
            }
            val parsed = parseJsonStringAt(json, startQuote) ?: break
            // Skip internal thought parts if flagged nearby
            val prefixWindow = json.substring(maxOf(0, textKeyIdx - 40), textKeyIdx)
            if (!prefixWindow.contains("\"thought\": true") && !prefixWindow.contains("\"thought\":true")) {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(parsed.first)
            }
            cursor = parsed.second
        }
        return sb.toString().trim().ifEmpty { null }
    }

    private fun extractJsonTextField(json: String, fieldName: String): String? {
        val key = "\"$fieldName\""
        val idx = json.indexOf(key)
        if (idx < 0) return null
        val colon = json.indexOf(':', idx + key.length)
        if (colon < 0) return null
        var pos = colon + 1
        while (pos < json.length && json[pos].isWhitespace()) pos++
        if (pos >= json.length || json[pos] != '"') return null
        return parseJsonStringAt(json, pos)?.first
    }

    private fun parseJsonStringAt(json: String, openQuoteIdx: Int): Pair<String, Int>? {
        val sb = StringBuilder()
        var i = openQuoteIdx + 1
        while (i < json.length) {
            val c = json[i]
            if (c == '"') return sb.toString() to (i + 1)
            if (c == '\\' && i + 1 < json.length) {
                i++
                when (val esc = json[i]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> if (i + 4 < json.length) {
                        val hex = json.substring(i + 1, i + 5)
                        sb.append(hex.toInt(16).toChar())
                        i += 4
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(c)
            }
            i++
        }
        return null
    }
}
