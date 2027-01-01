package com.example

import com.example.data.ai.maki.MiiKnowledgeBase
import com.example.data.web.WebAccessService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiiLogicTest {

    @Test
    fun recognizesOwnerAndAlwaysActiveLore() {
        val ownerPrompt = MiiKnowledgeBase.buildSystemPrompt(
            isVoiceMode = false,
            isScreenSharing = false,
            userDisplayName = "Muffin",
            userEmail = "uwainporter341@gmail.com",
        )
        assertTrue(ownerPrompt.contains("IS your creator and owner"))
        assertTrue(ownerPrompt.contains("ALWAYS ACTIVE"))
        assertTrue(ownerPrompt.contains("Keep your ego LOW"))
        assertTrue(ownerPrompt.contains("Miitopia"))

        val guestPrompt = MiiKnowledgeBase.buildSystemPrompt(
            isVoiceMode = false,
            isScreenSharing = false,
            userDisplayName = "Alex",
            userEmail = "alex@gmail.com",
        )
        assertFalse(guestPrompt.contains("IS your creator and owner"))
        assertTrue(guestPrompt.contains("Alex"))
    }

    @Test
    fun detectsYouTubeUrlsAndVideoQueries() {
        val web = WebAccessService()
        assertTrue(web.isYouTubeUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(web.isYouTubeUrl("https://youtu.be/abc123XYZ"))
        assertFalse(web.isYouTubeUrl("https://www.tiktok.com/@muffinbytes"))
        assertTrue(web.shouldSearchVideos("find a video about Wii Sports"))
        assertTrue(web.shouldAutoWebSearch("Find apps to animate a Mii and download video"))
    }

    @Test
    fun lyricAndBeatMakerRulesAndPresetsWork() {
        val prompt = MiiKnowledgeBase.buildSystemPrompt(
            isVoiceMode = false,
            isScreenSharing = false,
            userDisplayName = "Muffin",
            userEmail = "uwainporter341@gmail.com",
        )
        assertTrue(prompt.contains("HUMAN-LIKE LYRIC WRITER & BEAT MAKER"))
        assertTrue(prompt.contains("neon"))
        assertTrue(prompt.contains("16-step drum pattern"))

        val trap = com.example.data.music.BeatPreset.TRAP
        assertTrue(trap.bpm == 140)
        assertTrue(trap.pattern.values.all { it.size == com.example.data.music.BEAT_STEPS })
        val engine = com.example.data.music.MiiBeatEngine()
        val before = engine.state.value.pattern[com.example.data.music.DrumTrack.KICK]?.get(2) ?: false
        engine.toggleStep(com.example.data.music.DrumTrack.KICK, 2)
        val after = engine.state.value.pattern[com.example.data.music.DrumTrack.KICK]?.get(2) ?: false
        assertTrue(before != after)
        assertTrue(engine.state.value.formatPatternForPrompt().contains("152 BPM"))
        engine.release()
    }

    @Test
    fun cryyGenreAndCreatorsWork() {
        val prompt = MiiKnowledgeBase.buildSystemPrompt(
            isVoiceMode = false,
            isScreenSharing = false,
            userDisplayName = "Muffin",
            userEmail = "uwainporter341@gmail.com",
        )
        assertTrue(prompt.contains("CRYY GENRE"))
        assertTrue(prompt.contains("iketchumall_"))
        assertTrue(prompt.contains("wittyyy"))
        assertTrue(prompt.contains("kaisani"))

        assertTrue(MiiKnowledgeBase.isIketchumallTopic("make a cryy beat"))
        assertTrue(MiiKnowledgeBase.isIketchumallTopic("wittyyy type lyrics"))
        assertTrue(MiiKnowledgeBase.isIketchumallTopic("kaisani style song"))

        val web = WebAccessService()
        assertTrue(web.shouldAutoWebSearch("what is cryy music"))
        assertTrue(web.shouldAutoWebSearch("tell me about kaisani"))

        val cryy = com.example.data.music.BeatPreset.CRYY
        assertTrue(com.example.data.music.BeatPreset.ALL.contains(cryy))
        assertTrue(cryy.bpm == 152)
        assertTrue(cryy.pattern.values.all { it.size == com.example.data.music.BEAT_STEPS })
    }

    @Test
    fun aiBeatSpecVocalCoachAndDawTutorWork() {
        val prompt = MiiKnowledgeBase.buildSystemPrompt(
            isVoiceMode = false,
            isScreenSharing = false,
            userDisplayName = "Muffin",
            userEmail = "uwainporter341@gmail.com",
        )
        assertTrue(prompt.contains("[[BEAT_SPEC:"))
        assertTrue(prompt.contains("VOCAL COACH"))
        assertTrue(prompt.contains("voice cracks"))
        assertTrue(prompt.contains("BandLab Mobile"))
        assertTrue(prompt.contains("FL Studio Mobile"))
        assertTrue(prompt.contains("FL Studio PC"))

        val rawReply = """
            Here is your Cryy hook!
            [[BEAT_SPEC:name=Late Cryy;bpm=156;swing=0.08;root=69.3;kick=x...x...x..x..x.;snare=....x.......x...;hat=x x x . x x x . x x x . x x x .;open=......x.......x.;bass=x...x...x..x..x.]]
        """.trimIndent()
        val stripped = com.example.data.music.MiiBeatEngine.stripStreamingBeatTag("Hook line\n[[BEAT_SPEC:name=Late")
        assertFalse(stripped.contains("BEAT_SPEC"))

        val engine = com.example.data.music.MiiBeatEngine()
        val parsed = engine.parseAndApplyAiBeat(rawReply)
        assertFalse(parsed.cleanText.contains("BEAT_SPEC"))
        assertTrue(parsed.preset != null)
        assertTrue(engine.state.value.bpm == 156)
        assertTrue(engine.state.value.lastAiBeatName == "Late Cryy")
        assertTrue(engine.state.value.pattern[com.example.data.music.DrumTrack.HIHAT]?.size == com.example.data.music.BEAT_STEPS)
        engine.release()
    }

    @Test
    fun screenFrameMathHandlesOddSizesAndMissingRowPadding() {
        val (w, h) = com.example.data.screen.ScreenFrameMath.computeScaledEvenSize(721, 1601)
        assertTrue(w % 2 == 0)
        assertTrue(h % 2 == 0)
        assertTrue(w <= 720)

        // Simulate a 2x2 RGBA frame where rowStride=16 (8 bytes padding per row),
        // but the last row omits the trailing 8 padding bytes (total 24 bytes instead of 32).
        val width = 2
        val height = 2
        val rowStride = 16
        val bytes = ByteArray(24)
        // Row 0 pixel 0 (RGBA): 1,2,3,4; pixel 1: 5,6,7,8
        bytes[0] = 1; bytes[1] = 2; bytes[2] = 3; bytes[3] = 4
        bytes[4] = 5; bytes[5] = 6; bytes[6] = 7; bytes[7] = 8
        // Row 1 pixel 0 (RGBA): 9,10,11,12; pixel 1: 13,14,15,16
        bytes[16] = 9; bytes[17] = 10; bytes[18] = 11; bytes[19] = 12
        bytes[20] = 13; bytes[21] = 14; bytes[22] = 15; bytes[23] = 16

        val packed = com.example.data.screen.ScreenFrameMath.packRgbaRows(
            src = java.nio.ByteBuffer.wrap(bytes),
            width = width,
            height = height,
            pixelStride = 4,
            rowStride = rowStride,
        )
        assertTrue(packed.size == width * height * 4)
        assertTrue(packed[0].toInt() == 1 && packed[7].toInt() == 8)
        assertTrue(packed[8].toInt() == 9 && packed[15].toInt() == 16)
    }

    @Test
    fun screenCommentTrackerReactsToChangesWithoutSpamming() {
        val black = IntArray(64) { 0xFF000000.toInt() }
        val white = IntArray(64) { 0xFFFFFFFF.toInt() }
        val sigA = com.example.data.screen.ScreenCommentTracker.computeLuminanceGrid(black)
        val sigB = com.example.data.screen.ScreenCommentTracker.computeLuminanceGrid(black)
        val sigC = com.example.data.screen.ScreenCommentTracker.computeLuminanceGrid(white)

        assertTrue(com.example.data.screen.ScreenCommentTracker.hasMeaningfulChange(null, sigA))
        assertFalse(com.example.data.screen.ScreenCommentTracker.hasMeaningfulChange(sigA, sigB))
        assertTrue(com.example.data.screen.ScreenCommentTracker.hasMeaningfulChange(sigA, sigC))

        // First frame comments immediately
        assertTrue(
            com.example.data.screen.ScreenCommentTracker.shouldAutoComment(
                isFirstComment = true,
                elapsedSinceLastFinishMs = 0L,
                minIntervalMs = 8_000L,
                minChangeIntervalMs = 3_800L,
                screenChanged = false,
            )
        )
        // Changed screen comments quickly once minChangeIntervalMs passed
        assertTrue(
            com.example.data.screen.ScreenCommentTracker.shouldAutoComment(
                isFirstComment = false,
                elapsedSinceLastFinishMs = 4_000L,
                minIntervalMs = 8_000L,
                minChangeIntervalMs = 3_800L,
                screenChanged = true,
            )
        )
        // Unchanged screen does not spam at 4s, waits for 2x interval
        assertFalse(
            com.example.data.screen.ScreenCommentTracker.shouldAutoComment(
                isFirstComment = false,
                elapsedSinceLastFinishMs = 4_000L,
                minIntervalMs = 8_000L,
                minChangeIntervalMs = 3_800L,
                screenChanged = false,
            )
        )
        assertTrue(
            com.example.data.screen.ScreenCommentTracker.shouldAutoComment(
                isFirstComment = false,
                elapsedSinceLastFinishMs = 16_500L,
                minIntervalMs = 8_000L,
                minChangeIntervalMs = 3_800L,
                screenChanged = false,
            )
        )
    }
}
