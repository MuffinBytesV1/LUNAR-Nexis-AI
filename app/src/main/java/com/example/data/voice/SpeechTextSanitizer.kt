package com.example.data.voice

/**
 * Strips markdown tokens, URLs, code blocks, and ALL Unicode emoji/pictograph sequences
 * from text passed to Text-To-Speech, WITHOUT altering the written chat text.
 *
 * Ensures e.g. "That's crazy 😂😭✌️" is spoken aloud cleanly as "That's crazy".
 */
object SpeechTextSanitizer {

    // Matches variation selectors, zero-width joiners, combining enclosing keycaps,
    // skin-tone modifiers, tag sequences (flags), regional indicators, and Unicode
    // pictographic/symbol code points including surrogate pairs.
    private val EMOJI_AND_SYMBOL_REGEX = Regex(
        buildString {
            append("(?:")
            // Regional indicator flag pairs (e.g., 🇺🇸)
            append("[\\x{1F1E6}-\\x{1F1FF}]{2}")
            // Keycap sequences (e.g., 1️⃣, #️⃣)
            append("|[#*0-9]\\uFE0F?\\u20E3")
            // Surrogate-backed emoji blocks (emoticons, symbols, pictographs, transport, flags, supplemental)
            append("|[\\x{1F000}-\\x{1FAFF}]")
            append("|[\\x{1F600}-\\x{1F64F}]")
            append("|[\\x{1F300}-\\x{1F5FF}]")
            append("|[\\x{1F680}-\\x{1F6FF}]")
            append("|[\\x{1F700}-\\x{1F77F}]")
            append("|[\\x{1F780}-\\x{1F7FF}]")
            append("|[\\x{1F800}-\\x{1F8FF}]")
            append("|[\\x{1F900}-\\x{1F9FF}]")
            append("|[\\x{1FA00}-\\x{1FA6F}]")
            append("|[\\x{1FA70}-\\x{1FAFF}]")
            // BMP dingbats, misc symbols, arrows used as emoji (e.g., ✌️ ❤️ ✨ 💔 ☀️ ☠️)
            append("|[\\u2600-\\u27BF]")
            append("|[\\u2300-\\u23FF]")
            append("|[\\u2B00-\\u2BFF]")
            append("|[\\u2934-\\u2935]")
            append("|[\\u25AA-\\u25FE]")
            append("|[\\u2194-\\u21AA]")
            append("|[\\u203C\\u2049\\u2122\\u2139\\u3030\\u303D\\u3297\\u3299\\u00A9\\u00AE]")
            // Skin tones, variation selectors, ZWJ, keycap combiner, tag characters
            append("|[\\x{1F3FB}-\\x{1F3FF}]")
            append("|[\\uFE0E\\uFE0F\\u200D\\u20E3]")
            append("|[\\x{E0020}-\\x{E007F}]")
            append(")+")
        }
    )

    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\((?:https?|mailto):[^)]+\\)")
    private val CODE_BLOCK_REGEX = Regex("```[\\s\\S]*?```")
    private val URL_REGEX = Regex("(?:https?|mailto)://\\S+|mailto:\\S+")
    private val INLINE_CODE_REGEX = Regex("`([^`]*)`")
    private val BOLD_REGEX = Regex("\\*\\*([^*]+)\\*\\*")
    private val ITALIC_REGEX = Regex("\\*([^*]+)\\*")
    private val HEADING_REGEX = Regex("^#{1,6}\\s+", RegexOption.MULTILINE)
    private val BULLET_REGEX = Regex("^[-*]\\s+", RegexOption.MULTILINE)
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun stripEmojis(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val cp = raw.codePointAt(i)
            val charCount = Character.charCount(cp)
            val isEmojiCp =
                cp in 0x1F000..0x1FAFF ||
                    cp in 0x2600..0x27BF ||
                    cp in 0x2300..0x23FF ||
                    cp in 0x2B00..0x2BFF ||
                    cp in 0x25AA..0x25FE ||
                    cp in 0x2194..0x21AA ||
                    cp in 0xE0020..0xE007F ||
                    cp == 0x200D ||
                    cp == 0xFE0E ||
                    cp == 0xFE0F ||
                    cp == 0x20E3 ||
                    cp == 0x203C ||
                    cp == 0x2049 ||
                    cp == 0x2122 ||
                    cp == 0x2139 ||
                    cp == 0x2934 ||
                    cp == 0x2935 ||
                    cp == 0x3030 ||
                    cp == 0x303D ||
                    cp == 0x3297 ||
                    cp == 0x3299 ||
                    cp == 0x00A9 ||
                    cp == 0x00AE ||
                    Character.getType(cp) == Character.OTHER_SYMBOL.toInt()
            if (!isEmojiCp) {
                sb.appendCodePoint(cp)
            }
            i += charCount
        }
        return EMOJI_AND_SYMBOL_REGEX.replace(sb.toString(), "")
    }

    fun cleanForSpeech(raw: String): String {
        val noMarkdown = raw
            .replace(CODE_BLOCK_REGEX, " code snippet omitted. ")
            .replace(MARKDOWN_LINK_REGEX, "$1")
            .replace(URL_REGEX, "")
            .replace(INLINE_CODE_REGEX, "$1")
            .replace(BOLD_REGEX, "$1")
            .replace(ITALIC_REGEX, "$1")
            .replace(HEADING_REGEX, "")
            .replace(BULLET_REGEX, "")
        return stripEmojis(noMarkdown)
            .replace(WHITESPACE_REGEX, " ")
            .replace(Regex("\\s+([.,!?;:])"), "$1")
            .trim()
    }
}
