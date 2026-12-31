package com.example.ui.mii

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.music.BEAT_STEPS
import com.example.data.music.BeatPreset
import com.example.data.music.BeatStudioState
import com.example.data.music.DrumTrack

@Composable
fun MiiMusicStudioScreen(
    beatState: BeatStudioState,
    resultText: String,
    isRunning: Boolean,
    errorText: String?,
    onBack: () -> Unit,
    onSelectPreset: (BeatPreset) -> Unit,
    onBpmChange: (Int) -> Unit,
    onSwingChange: (Float) -> Unit,
    onToggleStep: (DrumTrack, Int) -> Unit,
    onTogglePlay: () -> Unit,
    onRandomize: () -> Unit,
    onClearGrid: () -> Unit,
    onRunMusicTask: (mode: String, genre: String, topic: String) -> Unit,
    onSpeakOutput: (String) -> Unit,
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    val genres = listOf("Cryy", "Trap", "Boom Bap", "R&B", "Lo-Fi", "Drill", "Pop", "Afrobeats", "Indie")
    val modes = listOf("Beat + Lyrics", "Vocal Coach", "DAW Tutor", "Fix My Lyrics")
    val vocalQuickTopics = listOf(
        "Stop voice cracks on high notes",
        "5-minute warm-up before recording",
        "Smooth Cryy falsetto & mix voice",
        "Sing on pitch with breath control",
    )
    val dawQuickTopics = listOf(
        "BandLab Mobile: record & tune vocals",
        "FL Studio Mobile: make a Cryy beat",
        "FL Studio PC: 808 glides & mixing",
        "Best free mobile & PC beat apps",
    )
    var selectedGenre by remember { mutableStateOf(genres.first()) }
    var selectedMode by remember { mutableStateOf(modes.first()) }
    var topicInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiiPalette.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("music_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MiiPalette.TextPrimary)
            }
            MiiCharacterLogo(size = 24.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Lyrics & Beat Studio",
                style = MaterialTheme.typography.titleMedium,
                color = MiiPalette.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("music_top_play_button"),
            ) {
                Icon(
                    imageVector = if (beatState.isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = if (beatState.isPlaying) "Stop beat" else "Play beat",
                    tint = if (beatState.isPlaying) MiiPalette.SendRed else MiiPalette.TextPrimary,
                )
            }
        }

        MiiCreatorBanner()

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
        ) {
            // Live Beat Maker Card (real Android AudioTrack PCM synthesizer)
            Surface(
                color = MiiPalette.Surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MiiPalette.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MiiPalette.SendRed, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Live Beat Maker", style = MaterialTheme.typography.titleSmall, color = MiiPalette.TextPrimary, modifier = Modifier.weight(1f))
                        Surface(
                            color = if (beatState.isPlaying) MiiPalette.SendRed else MiiPalette.SurfaceElevated,
                            shape = CircleShape,
                            onClick = onTogglePlay,
                            modifier = Modifier.size(48.dp).testTag("beat_play_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (beatState.isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (beatState.isPlaying) "Stop beat" else "Play beat",
                                    tint = MiiPalette.White,
                                )
                            }
                        }
                    }

                    if (!beatState.lastAiBeatName.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MiiPalette.LinkBlue.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MiiPalette.LinkBlue.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("ai_beat_loaded_badge"),
                        ) {
                            Text(
                                text = "AI Beat loaded: ${beatState.lastAiBeatName} · ${beatState.bpm} BPM — tap Play!",
                                style = MaterialTheme.typography.labelSmall,
                                color = MiiPalette.LinkBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Presets
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        BeatPreset.ALL.forEach { preset ->
                            val active = beatState.activePresetId == preset.id
                            Surface(
                                color = if (active) MiiPalette.SendRed else MiiPalette.SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectPreset(preset) },
                            ) {
                                Text(
                                    text = "${preset.name} · ${preset.bpm}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MiiPalette.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // BPM & Swing sliders
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "BPM: ${beatState.bpm}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MiiPalette.TextPrimary,
                            modifier = Modifier.width(68.dp),
                        )
                        Slider(
                            value = beatState.bpm.toFloat(),
                            onValueChange = { onBpmChange(it.toInt()) },
                            valueRange = 65f..180f,
                            colors = SliderDefaults.colors(thumbColor = MiiPalette.SendRed, activeTrackColor = MiiPalette.SendRed),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Swing: ${(beatState.swing * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MiiPalette.TextSecondary,
                            modifier = Modifier.width(68.dp),
                        )
                        Slider(
                            value = beatState.swing,
                            onValueChange = onSwingChange,
                            valueRange = 0f..0.4f,
                            colors = SliderDefaults.colors(thumbColor = MiiPalette.LinkBlue, activeTrackColor = MiiPalette.LinkBlue),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    // Interactive 5x16 Step Sequencer Grid (horizontally scrollable for phone widths)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        DrumTrack.entries.forEach { track ->
                            val row = beatState.pattern[track].orEmpty()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = track.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MiiPalette.TextSecondary,
                                    modifier = Modifier.width(44.dp),
                                )
                                for (step in 0 until BEAT_STEPS) {
                                    val on = row.getOrNull(step) == true
                                    val isCurrent = beatState.isPlaying && beatState.currentStep == step
                                    val isDownbeat = step % 4 == 0
                                    val cellColor = when {
                                        on && isCurrent -> Color(0xFFFF8A80)
                                        on && track == DrumTrack.BASS_808 -> MiiPalette.LinkBlue
                                        on -> MiiPalette.SendRed
                                        isCurrent -> Color(0xFF3E3E4E)
                                        isDownbeat -> Color(0xFF2B2B36)
                                        else -> Color(0xFF1F1F27)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(cellColor)
                                            .clickable { onToggleStep(track, step) },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onRandomize,
                            modifier = Modifier.weight(1f).testTag("beat_randomize_button"),
                        ) {
                            Icon(Icons.Filled.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Groove")
                        }
                        OutlinedButton(
                            onClick = onClearGrid,
                            modifier = Modifier.weight(1f).testTag("beat_clear_button"),
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear")
                        }
                    }
                }
            }

            // Human-Like Lyric Writer & Producer Card
            Surface(
                color = MiiPalette.Surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MiiPalette.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("AI Beat Maker, Vocal Coach & DAW Tutor", style = MaterialTheme.typography.titleSmall, color = MiiPalette.TextPrimary)
                    Text(
                        text = when (selectedMode) {
                            "Vocal Coach" -> "Fixes voice cracks, smooths mixed voice, warms you up, and sharpens pitch control."
                            "DAW Tutor" -> "Step-by-step guides for BandLab Mobile, FL Studio Mobile, FL Studio PC & more."
                            "Fix My Lyrics" -> "Tightens your draft lyrics to hit cleanly on the ${beatState.bpm} BPM pocket."
                            else -> "Writes human-sounding lyrics AND builds a playable beat straight into the Beat Maker."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MiiPalette.TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))

                    // Mode selector
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        modes.forEach { mode ->
                            val active = mode == selectedMode
                            Surface(
                                color = if (active) MiiPalette.SendRed else MiiPalette.SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedMode = mode },
                            ) {
                                Text(
                                    text = mode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MiiPalette.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Genre selector
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        genres.forEach { genre ->
                            val active = genre == selectedGenre
                            Surface(
                                color = if (active) MiiPalette.LinkBlue.copy(alpha = 0.25f) else MiiPalette.SurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (active) MiiPalette.LinkBlue else MiiPalette.Border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedGenre = genre
                                        if (genre == "Cryy") {
                                            onSelectPreset(BeatPreset.CRYY)
                                        }
                                    },
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MiiPalette.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    if (selectedGenre == "Cryy") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Cryy sound · Inspired by iketchumall_, wittyyy & kaisani · 152 BPM bouncy emo-electronic pocket",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiiPalette.LinkBlue,
                        )
                    }

                    if (selectedMode == "Vocal Coach" || selectedMode == "DAW Tutor") {
                        val quickList = if (selectedMode == "Vocal Coach") vocalQuickTopics else dawQuickTopics
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            quickList.forEach { quick ->
                                Surface(
                                    color = MiiPalette.SurfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MiiPalette.Border),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { topicInput = quick },
                                ) {
                                    Text(
                                        text = quick,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MiiPalette.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { topicInput = it },
                        label = {
                            Text(
                                when (selectedMode) {
                                    "Fix My Lyrics" -> "Paste your draft lyrics here"
                                    "Vocal Coach" -> "Where does your voice crack or need work?"
                                    "DAW Tutor" -> "Ask about BandLab Mobile, FL Studio Mobile, or PC"
                                    else -> "Song mood, story, or beat idea"
                                }
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("music_topic_input"),
                    )

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onRunMusicTask(selectedMode, selectedGenre, topicInput) },
                        enabled = !isRunning && topicInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MiiPalette.SendRed),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("music_generate_button"),
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(color = MiiPalette.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (isRunning) "Working..." else when (selectedMode) {
                                "Vocal Coach" -> "Coach Me ($selectedGenre)"
                                "DAW Tutor" -> "Show Step-by-Step Guide"
                                "Fix My Lyrics" -> "Rewrite My Lyrics"
                                else -> "Make Beat + Lyrics ($selectedGenre)"
                            },
                            color = MiiPalette.White,
                            fontSize = 14.sp,
                        )
                    }

                    if (!errorText.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(errorText, color = MiiPalette.ErrorRed, style = MaterialTheme.typography.bodySmall)
                    }

                    if (resultText.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = Color(0xFF121216),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MiiPalette.Border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    TextButton(onClick = { onSpeakOutput(resultText) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Read")
                                    }
                                    TextButton(onClick = {
                                        copyTextToClipboard(context, "Mii AI Lyrics", resultText)
                                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy")
                                    }
                                }
                                MiiRichMarkdownText(markdown = resultText)
                            }
                        }
                    }
                }
            }
        }
    }
}
