package com.example

import com.example.data.voice.SpeechTextSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SpeechTextSanitizerTest {

    @Test
    fun stripsEmojisWithoutRemovingSpokenWords() {
        val result = SpeechTextSanitizer.cleanForSpeech("That's crazy 😂😭✌️💔🥀")
        assertEquals("That's crazy", result)
    }

    @Test
    fun stripsMarkdownUrlsAndCodeBlocksForTts() {
        val raw = "Check [MuffinBytes](https://www.tiktok.com/@muffinbytes) or **email** uwainporter341@gmail.com 🔥 ```val x = 1```"
        val result = SpeechTextSanitizer.cleanForSpeech(raw)
        assertFalse(result.contains("https://"))
        assertFalse(result.contains("🔥"))
        assertFalse(result.contains("**"))
        assertEquals("Check MuffinBytes or email uwainporter341@gmail.com code snippet omitted.", result)
    }
}
