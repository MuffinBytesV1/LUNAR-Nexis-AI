package com.example.data.music

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

const val BEAT_STEPS = 16
private const val SAMPLE_RATE = 22_050

enum class DrumTrack(val label: String) {
    KICK("Kick"),
    SNARE("Snare"),
    HIHAT("Hat"),
    OPEN_HAT("Open"),
    BASS_808("808"),
}

data class BeatPreset(
    val id: String,
    val name: String,
    val bpm: Int,
    val swing: Float,
    val rootFreqHz: Float,
    val pattern: Map<DrumTrack, List<Boolean>>,
) {
    companion object {
        private fun steps(spec: String): List<Boolean> =
            spec.filter { it == 'x' || it == '.' }.take(BEAT_STEPS).map { it == 'x' }
                .let { if (it.size < BEAT_STEPS) it + List(BEAT_STEPS - it.size) { false } else it }

        val TRAP = BeatPreset(
            id = "trap",
            name = "Trap 808",
            bpm = 140,
            swing = 0.08f,
            rootFreqHz = 55.0f, // A1
            pattern = mapOf(
                DrumTrack.KICK to steps("x . . . . . x . . . x . . . . ."),
                DrumTrack.SNARE to steps(". . . . x . . . . . . . x . . ."),
                DrumTrack.HIHAT to steps("x x x x x x x x x x x x x x x x"),
                DrumTrack.OPEN_HAT to steps(". . . . . . . x . . . . . . . x"),
                DrumTrack.BASS_808 to steps("x . . . . . . x . . x . . . . ."),
            ),
        )

        val BOOM_BAP = BeatPreset(
            id = "boombap",
            name = "Boom Bap",
            bpm = 92,
            swing = 0.22f,
            rootFreqHz = 65.41f, // C2
            pattern = mapOf(
                DrumTrack.KICK to steps("x . . . . . . x . . x . . . . ."),
                DrumTrack.SNARE to steps(". . . . x . . . . . . . x . . ."),
                DrumTrack.HIHAT to steps("x . x . x . x . x . x . x . x ."),
                DrumTrack.OPEN_HAT to steps(". . . . . . . . . . . . . . x ."),
                DrumTrack.BASS_808 to steps("x . . . . . . x . . . . . . x ."),
            ),
        )

        val LOFI = BeatPreset(
            id = "lofi",
            name = "Lo-Fi",
            bpm = 78,
            swing = 0.26f,
            rootFreqHz = 73.42f, // D2
            pattern = mapOf(
                DrumTrack.KICK to steps("x . . . . . x . . . . . . . x ."),
                DrumTrack.SNARE to steps(". . . . x . . . . . . . x . . ."),
                DrumTrack.HIHAT to steps("x . x . x . x . x . x . x . x ."),
                DrumTrack.OPEN_HAT to steps(". . . . . . . . . . . . . . . ."),
                DrumTrack.BASS_808 to steps("x . . . . . . . . . x . . . . ."),
            ),
        )

        val DRILL = BeatPreset(
            id = "drill",
            name = "Drill",
            bpm = 144,
            swing = 0.12f,
            rootFreqHz = 51.91f, // Ab1
            pattern = mapOf(
                DrumTrack.KICK to steps("x . . . . . . . . . x . . x . ."),
                DrumTrack.SNARE to steps(". . . . . . . . x . . . . . x ."),
                DrumTrack.HIHAT to steps("x . . x . . x . x . . x . . x ."),
                DrumTrack.OPEN_HAT to steps(". . . . . . . x . . . . . . . ."),
                DrumTrack.BASS_808 to steps("x . . . . . x . . . x . . . . x"),
            ),
        )

        val RNB_POP = BeatPreset(
            id = "rnb",
            name = "R&B Bounce",
            bpm = 108,
            swing = 0.14f,
            rootFreqHz = 61.74f, // B1
            pattern = mapOf(
                DrumTrack.KICK to steps("x . . . . . . . . . x . . . . ."),
                DrumTrack.SNARE to steps(". . . . x . . . . . . . x . . ."),
                DrumTrack.HIHAT to steps("x . x . x . x x x . x . x . x ."),
                DrumTrack.OPEN_HAT to steps(". . . . . . x . . . . . . . x ."),
                DrumTrack.BASS_808 to steps("x . . . . . x . . . . . . . x ."),
            ),
        )

        val CRYY = BeatPreset(
            id = "cryy",
            name = "Cryy",
            bpm = 152,
            swing = 0.06f,
            rootFreqHz = 69.30f, // C#2 — melancholic underground minor bounce
            pattern = mapOf(
                DrumTrack.KICK to steps("x . . . x . . . x . . x . . x ."),
                DrumTrack.SNARE to steps(". . . . x . . . . . . . x . . ."),
                DrumTrack.HIHAT to steps("x . x x x . x x x . x x x x x ."),
                DrumTrack.OPEN_HAT to steps(". . . . . . x . . . . . . . x ."),
                DrumTrack.BASS_808 to steps("x . . . x . . . x . . x . . x ."),
            ),
        )

        val ALL = listOf(CRYY, TRAP, BOOM_BAP, LOFI, DRILL, RNB_POP)
    }
}

data class BeatStudioState(
    val activePresetId: String = BeatPreset.CRYY.id,
    val bpm: Int = BeatPreset.CRYY.bpm,
    val swing: Float = BeatPreset.CRYY.swing,
    val rootFreqHz: Float = BeatPreset.CRYY.rootFreqHz,
    val pattern: Map<DrumTrack, List<Boolean>> = BeatPreset.CRYY.pattern,
    val isPlaying: Boolean = false,
    val currentStep: Int = -1,
    val lastAiBeatName: String? = null,
) {
    fun formatPatternForPrompt(): String = buildString {
        val presetName = lastAiBeatName
            ?: BeatPreset.ALL.firstOrNull { it.id == activePresetId }?.name
            ?: "Custom"
        append("Beat Studio: $presetName, $bpm BPM, ${(swing * 100).toInt()}% swing\n")
        DrumTrack.entries.forEach { track ->
            val line = pattern[track].orEmpty().joinToString("") { if (it) "x" else "." }
            append("${track.label.padEnd(6)}: $line\n")
        }
    }
}

data class ParsedBeatReply(
    val cleanText: String,
    val preset: BeatPreset?,
)

/**
 * Real 16-step PCM drum & 808 synthesizer powered by Android AudioTrack.
 * Generates punchy kicks, crisp snares, hats, and tuned sub-808 bass live on device.
 * Also supports loading custom beats directly from AI [[BEAT_SPEC:...]] directives.
 */
class MiiBeatEngine {
    companion object {
        private val beatSpecRegex = Regex("""\[\[BEAT_SPEC:([^\]]+)]]""", RegexOption.IGNORE_CASE)
        private val partialBeatTagRegex = Regex("""\[\[BEAT_SPEC:.*$""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        fun stripStreamingBeatTag(text: String): String =
            text.replace(beatSpecRegex, "").replace(partialBeatTagRegex, "").trimEnd()

        fun parseBeatSpec(rawText: String): ParsedBeatReply {
            val match = beatSpecRegex.find(rawText) ?: return ParsedBeatReply(rawText, null)
            val fields = mutableMapOf<String, String>()
            match.groupValues[1].split(';', '\n').forEach { entry ->
                val idx = entry.indexOf('=')
                if (idx > 0) {
                    val key = entry.substring(0, idx).trim().lowercase()
                    val value = entry.substring(idx + 1).trim()
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        fields[key] = value
                    }
                }
            }

            fun parseRow(raw: String?, fallback: List<Boolean>): List<Boolean> {
                if (raw.isNullOrBlank()) return fallback
                val bits = raw.lowercase().filter { it == 'x' || it == '.' || it == '-' || it == '1' || it == '0' }
                    .take(BEAT_STEPS)
                    .map { it == 'x' || it == '1' }
                if (bits.isEmpty()) return fallback
                return if (bits.size < BEAT_STEPS) bits + List(BEAT_STEPS - bits.size) { false } else bits
            }

            val bpm = fields["bpm"]?.filter { it.isDigit() }?.toIntOrNull()?.coerceIn(65, 180) ?: 140
            val rawSwing = fields["swing"]?.toFloatOrNull() ?: 0.08f
            val swing = (if (rawSwing > 1f) rawSwing / 100f else rawSwing).coerceIn(0f, 0.4f)
            val rootHz = fields["root"]?.toFloatOrNull()?.coerceIn(36f, 110f) ?: 65.41f
            val name = fields["name"]?.take(28)?.ifBlank { "AI Custom" } ?: "AI Custom"

            val kick = parseRow(fields["kick"], BeatPreset.CRYY.pattern[DrumTrack.KICK].orEmpty())
            val snare = parseRow(fields["snare"], BeatPreset.CRYY.pattern[DrumTrack.SNARE].orEmpty())
            val hat = parseRow(fields["hat"] ?: fields["hihat"], BeatPreset.CRYY.pattern[DrumTrack.HIHAT].orEmpty())
            val open = parseRow(fields["open"] ?: fields["openhat"], BeatPreset.CRYY.pattern[DrumTrack.OPEN_HAT].orEmpty())
            val bass = parseRow(fields["bass"] ?: fields["808"] ?: fields["bass808"], kick)

            val preset = BeatPreset(
                id = "ai_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                name = name,
                bpm = bpm,
                swing = swing,
                rootFreqHz = rootHz,
                pattern = mapOf(
                    DrumTrack.KICK to kick,
                    DrumTrack.SNARE to snare,
                    DrumTrack.HIHAT to hat,
                    DrumTrack.OPEN_HAT to open,
                    DrumTrack.BASS_808 to bass,
                ),
            )
            val clean = rawText.replace(beatSpecRegex, "").trim()
            return ParsedBeatReply(cleanText = clean, preset = preset)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private val _state = MutableStateFlow(BeatStudioState())
    val state: StateFlow<BeatStudioState> = _state.asStateFlow()

    // Pre-synthesized lightweight float voices for zero-allocation mixing
    private val kickBuf = synthKick()
    private val snareBuf = synthSnare()
    private val hatBuf = synthHiHat(decaySec = 0.045f, gain = 0.30f)
    private val openHatBuf = synthHiHat(decaySec = 0.19f, gain = 0.28f)
    private var bassCacheFreq = 0f
    private var bassBuf = FloatArray(0)

    fun loadPreset(preset: BeatPreset, isAiGenerated: Boolean = false) {
        _state.update {
            it.copy(
                activePresetId = preset.id,
                bpm = preset.bpm,
                swing = preset.swing,
                rootFreqHz = preset.rootFreqHz,
                pattern = preset.pattern.mapValues { e -> e.value.toList() },
                lastAiBeatName = if (isAiGenerated) preset.name else null,
            )
        }
    }

    fun parseAndApplyAiBeat(rawText: String): ParsedBeatReply {
        val parsed = parseBeatSpec(rawText)
        if (parsed.preset != null) {
            loadPreset(parsed.preset, isAiGenerated = true)
        }
        return parsed
    }

    fun setBpm(bpm: Int) {
        _state.update { it.copy(bpm = bpm.coerceIn(65, 180)) }
    }

    fun setSwing(swing: Float) {
        _state.update { it.copy(swing = swing.coerceIn(0f, 0.4f)) }
    }

    fun toggleStep(track: DrumTrack, step: Int) {
        if (step !in 0 until BEAT_STEPS) return
        _state.update { cur ->
            val updatedRow = cur.pattern[track].orEmpty().toMutableList()
            if (updatedRow.size == BEAT_STEPS) {
                updatedRow[step] = !updatedRow[step]
            }
            cur.copy(pattern = cur.pattern + (track to updatedRow))
        }
    }

    fun clearPattern() {
        _state.update { cur ->
            cur.copy(pattern = DrumTrack.entries.associateWith { List(BEAT_STEPS) { false } })
        }
    }

    fun randomizeGroove() {
        val rng = Random(System.currentTimeMillis())
        _state.update { cur ->
            val kick = List(BEAT_STEPS) { i -> i == 0 || (i % 2 == 0 && rng.nextFloat() < 0.28f) || (i == 10 && rng.nextBoolean()) }
            val snare = List(BEAT_STEPS) { i -> i == 4 || i == 12 || (i == 15 && rng.nextFloat() < 0.25f) }
            val hat = List(BEAT_STEPS) { i -> i % 2 == 0 || rng.nextFloat() < 0.42f }
            val openHat = List(BEAT_STEPS) { i -> (i == 7 || i == 14 || i == 15) && rng.nextFloat() < 0.45f }
            val bass = List(BEAT_STEPS) { i -> i == 0 || (kick[i] && rng.nextFloat() < 0.7f) }
            cur.copy(
                activePresetId = "custom",
                pattern = mapOf(
                    DrumTrack.KICK to kick,
                    DrumTrack.SNARE to snare,
                    DrumTrack.HIHAT to hat,
                    DrumTrack.OPEN_HAT to openHat,
                    DrumTrack.BASS_808 to bass,
                ),
            )
        }
    }

    fun togglePlay() {
        if (_state.value.isPlaying) stop() else start()
    }

    fun start() {
        if (playJob?.isActive == true) return
        _state.update { it.copy(isPlaying = true, currentStep = 0) }
        playJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: run {
                _state.update { it.copy(isPlaying = false, currentStep = -1) }
                return@launch
            }

            audioTrack = track
            track.play()

            var step = 0
            try {
                while (isActive && _state.value.isPlaying) {
                    val snap = _state.value
                    _state.update { it.copy(currentStep = step) }

                    val baseStepSamples = ((60.0 / snap.bpm) / 4.0 * SAMPLE_RATE).toInt().coerceAtLeast(512)
                    val swingOffset = (baseStepSamples * snap.swing * 0.45f).toInt()
                    val stepSamples = if (step % 2 == 0) baseStepSamples + swingOffset else (baseStepSamples - swingOffset).coerceAtLeast(256)

                    val mix = FloatArray(stepSamples)
                    val pat = snap.pattern
                    if (pat[DrumTrack.KICK]?.getOrNull(step) == true) addVoice(mix, kickBuf)
                    if (pat[DrumTrack.SNARE]?.getOrNull(step) == true) addVoice(mix, snareBuf)
                    if (pat[DrumTrack.HIHAT]?.getOrNull(step) == true) addVoice(mix, hatBuf)
                    if (pat[DrumTrack.OPEN_HAT]?.getOrNull(step) == true) addVoice(mix, openHatBuf)
                    if (pat[DrumTrack.BASS_808]?.getOrNull(step) == true) {
                        val b = getOrBuild808(snap.rootFreqHz, stepSamples)
                        addVoice(mix, b)
                    }

                    val pcm = ShortArray(stepSamples) { i ->
                        // Soft clip limiter so layered kicks + 808s never crackle
                        val v = softClip(mix[i])
                        (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                    step = (step + 1) % BEAT_STEPS
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
                audioTrack = null
                _state.update { it.copy(isPlaying = false, currentStep = -1) }
            }
        }
    }

    fun stop() {
        _state.update { it.copy(isPlaying = false, currentStep = -1) }
        playJob?.cancel()
        playJob = null
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun getOrBuild808(freq: Float, minLen: Int): FloatArray {
        val targetLen = (SAMPLE_RATE * 0.42f).toInt().coerceAtLeast(minLen)
        if (bassCacheFreq == freq && bassBuf.size >= targetLen) return bassBuf
        bassCacheFreq = freq
        var phase = 0.0
        bassBuf = FloatArray(targetLen) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val pitchEnv = freq * (1f + 0.35f * exp(-t * 32f))
            phase += 2.0 * PI * pitchEnv / SAMPLE_RATE
            val ampEnv = exp(-t * 5.2f)
            (sin(phase).toFloat() * 0.72f + sin(phase * 2.0).toFloat() * 0.14f) * ampEnv
        }
        return bassBuf
    }

    private fun synthKick(): FloatArray {
        val len = (SAMPLE_RATE * 0.28f).toInt()
        var phase = 0.0
        return FloatArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 48f + 125f * exp(-t * 28f)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val amp = exp(-t * 11f)
            sin(phase).toFloat() * amp * 0.92f
        }
    }

    private fun synthSnare(): FloatArray {
        val len = (SAMPLE_RATE * 0.16f).toInt()
        val rng = Random(42)
        var phase = 0.0
        return FloatArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            phase += 2.0 * PI * 185.0 / SAMPLE_RATE
            val body = sin(phase).toFloat() * exp(-t * 22f) * 0.42f
            val noise = (rng.nextFloat() * 2f - 1f) * exp(-t * 19f) * 0.62f
            body + noise
        }
    }

    private fun synthHiHat(decaySec: Float, gain: Float): FloatArray {
        val len = (SAMPLE_RATE * decaySec).toInt()
        val rng = Random(1337)
        var prev = 0f
        return FloatArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            // Simple high-pass difference filter for crisp metallic hat shimmer
            val hp = (n - prev) * 0.7f
            prev = n
            hp * exp(-t * (5.2f / decaySec)) * gain
        }
    }

    private fun addVoice(dest: FloatArray, voice: FloatArray) {
        val count = minOf(dest.size, voice.size)
        for (i in 0 until count) {
            dest[i] += voice[i]
        }
    }

    private fun softClip(x: Float): Float = when {
        x > 1.25f -> 0.95f
        x < -1.25f -> -0.95f
        else -> x - (x * x * x) / 6f
    }
}
