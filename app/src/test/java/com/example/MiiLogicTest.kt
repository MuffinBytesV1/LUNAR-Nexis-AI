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
}
