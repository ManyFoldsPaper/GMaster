package com.gmaster.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gmaster.app.BuildConfig
import com.gmaster.app.data.audio.LocalSoundEffects
import com.gmaster.app.data.audio.SoundCue
import com.gmaster.app.data.prefs.UserSettings
import com.gmaster.app.domain.coach.CoachEvent
import com.gmaster.app.domain.coach.CoachVoice
import com.gmaster.app.domain.coach.DialogueComposer
import com.gmaster.app.domain.coach.VoiceStatus
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.Difficulty
import com.gmaster.app.domain.model.ThemeId
import com.gmaster.app.domain.model.TimeControl
import com.gmaster.app.ui.components.CoachAvatar
import com.gmaster.app.ui.components.GmDropdown
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.InfoBanner
import com.gmaster.app.ui.components.SettingsSwitchRow
import com.gmaster.app.ui.components.StatusBadge
import com.gmaster.app.ui.theme.ThemeVisuals

@Composable
fun SettingsScreen(
    settings: UserSettings,
    voice: CoachVoice,
    onThemeSelected: (ThemeId) -> Unit,
    onTabletModeChanged: (Boolean) -> Unit,
    onCoachSelected: (CoachId) -> Unit,
    onDifficultySelected: (Difficulty) -> Unit,
    onTimeControlSelected: (TimeControl) -> Unit,
    onVoiceEnabledChanged: (Boolean) -> Unit,
    onVoiceVolumeChanged: (Float) -> Unit,
    onVoiceRateChanged: (Float) -> Unit,
    onSoundEnabledChanged: (Boolean) -> Unit,
    onSoundVolumeChanged: (Float) -> Unit,
    onHapticsEnabledChanged: (Boolean) -> Unit,
    onPlayerNameChanged: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onReassess: () -> Unit,
    onResetSettings: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showReassessDialog by remember { mutableStateOf(false) }
    var nameDraft by remember(settings.playerName) { mutableStateOf(settings.playerName) }
    val voiceStatus by voice.status.collectAsStateWithLifecycle()
    val sound = LocalSoundEffects.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Everything is stored locally and applies immediately.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        GmSectionCard(
            title = "Appearance",
            subtitle = "The selected theme applies to the whole app, including the board.",
        ) {
            ThemeId.entries.forEach { theme ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            sound?.play(SoundCue.TAP)
                            onThemeSelected(theme)
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = settings.theme == theme,
                        onClick = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = theme.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        Text(
                            text = theme.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ThemeSwatch(theme)
                }
            }
        }


        GmSectionCard(
            title = "Sound & feel",
            subtitle = "Quiet, tactile feedback for moves, captures and coaching.",
        ) {
            SettingsSwitchRow(
                title = "Sound effects",
                description = "Button taps, piece placement, captures, checks and results.",
                checked = settings.soundEnabled,
                onCheckedChange = onSoundEnabledChanged,
            )
            VoiceSlider(
                label = "Sound volume",
                value = settings.soundVolume,
                range = 0f..1f,
                format = { "${(it * 100).toInt()}%" },
                onCommit = onSoundVolumeChanged,
            )
            SettingsSwitchRow(
                title = "Haptics",
                description = "A short vibration when a piece lands or an action completes.",
                checked = settings.hapticsEnabled,
                onCheckedChange = onHapticsEnabledChanged,
            )
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    sound?.play(SoundCue.MOVE)
                    sound?.play(SoundCue.CAPTURE)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Preview board sounds")
            }
        }

        GmSectionCard(
            title = "Player profile",
            subtitle = "Your local identity and measured playing strength.",
        ) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it.take(24) },
                label = { Text("Your name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onPlayerNameChanged(nameDraft) },
                    enabled = nameDraft.trim() != settings.playerName,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Save name")
                }
                OutlinedButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("View profile")
                }
            }
            Spacer(Modifier.height(10.dp))
            if (settings.assessmentElo > 0) {
                Text(
                    text = "Estimated strength: ${settings.assessmentElo} " +
                        "(${settings.assessmentLow}–${settings.assessmentHigh})",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    text = "No assessment recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showReassessDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Reassess my strength")
            }
        }

        GmSectionCard(
            title = "Layout",
            subtitle = "Tablet Mode is off by default.",
        ) {
            SettingsSwitchRow(
                title = "Tablet Mode",
                description = "When ON, landscape uses a navigation rail. " +
                    "Side-by-side board and panels arrive in Phase 13.",
                checked = settings.tabletMode,
                onCheckedChange = onTabletModeChanged,
            )
        }

        GmSectionCard(
            title = "Defaults",
            subtitle = "Your starting setup for new games.",
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoachAvatar(coach = settings.defaultCoach, size = 38)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = settings.defaultCoach.displayName,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = settings.defaultCoach.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            GmDropdown(
                label = "Default coach",
                selectedText = settings.defaultCoach.displayName,
                options = CoachId.entries,
                optionText = { it.displayName },
                onSelected = onCoachSelected,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            GmDropdown(
                label = "Default difficulty",
                selectedText = settings.defaultDifficulty.label,
                options = Difficulty.entries,
                optionText = { it.label },
                onSelected = onDifficultySelected,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Default timer",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeControl.entries.forEach { timeControl ->
                    FilterChip(
                        selected = settings.defaultTimeControl == timeControl,
                        onClick = { onTimeControlSelected(timeControl) },
                        label = { Text(timeControl.label) },
                    )
                }
            }
        }

        GmSectionCard(
            title = "Coach voice",
            subtitle = "Five distinct neural voices, bundled and fully offline.",
        ) {
            SettingsSwitchRow(
                title = "Speak coach lines",
                description = "New explanations and verdicts are read aloud during a game.",
                checked = settings.voiceEnabled,
                onCheckedChange = onVoiceEnabledChanged,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = voiceStatus.describe(),
                style = MaterialTheme.typography.bodySmall,
                color = if (voiceStatus is VoiceStatus.Ready) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (voiceStatus is VoiceStatus.Unavailable) {
                Spacer(Modifier.height(8.dp))
                InfoBanner(
                    title = "Voice engine unavailable",
                    body = (voiceStatus as VoiceStatus.Unavailable).detail,
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    sound?.play(SoundCue.TAP)
                    voice.refresh()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Reload coach voices") }

            VoiceSlider(
                label = "Volume",
                value = settings.voiceVolume,
                range = 0f..1f,
                format = { "${(it * 100).toInt()}%" },
                onCommit = onVoiceVolumeChanged,
            )
            VoiceSlider(
                label = "Speed",
                value = settings.voiceRate,
                range = 0.5f..2f,
                format = { String.format(java.util.Locale.US, "%.1f×", it) },
                onCommit = onVoiceRateChanged,
            )

            Text(
                text = "Preview a coach",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 6.dp),
            )
            CoachId.entries.forEach { coach ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CoachAvatar(coach = coach, size = 24)
                    Text(
                        text = coach.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            voice.speak(
                                coach = coach,
                                text = DialogueComposer.line(coach, CoachEvent.GameStart),
                                rateMultiplier = settings.voiceRate,
                                volume = settings.voiceVolume,
                            )
                        },
                        enabled = voiceStatus is VoiceStatus.Ready,
                    ) {
                        Text("Preview")
                    }
                }
            }
        }

        GmSectionCard(
            title = "Local data",
            subtitle = "You stay in control.",
        ) {
            OutlinedButton(
                onClick = { showResetDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Reset all settings")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showClearHistoryDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Clear game history")
            }
        }

        GmSectionCard(
            title = "About GMaster",
            subtitle = "Offline-first chess training.",
            trailing = { StatusBadge(text = "PHASE 7+") },
        ) {
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "A native Kotlin + Jetpack Compose application. Chess rules, " +
                    "Stockfish analysis, five coaches and all training data run on-device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "GMaster is GPL-3.0-or-later. It bundles Stockfish sf_19 " +
                    "(GPL-3.0-or-later) and its NNUE net. The complete engine source is " +
                    "inside the APK at assets/engine/source/ and in the project at " +
                    "engine/Stockfish-sf_19/. The build script is " +
                    "engine/build-stockfish.sh.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Coach voices are generated on-device by sherpa-onnx " +
                    "(Apache-2.0) using a Piper VITS model trained on LibriTTS-R " +
                    "(CC BY 4.0). No speech data leaves the device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Piece artwork is the Staunty set by sadsnake1, sourced from " +
                    "Lichess and used under CC BY-NC-SA 4.0. This non-commercial " +
                    "project is not affiliated with Lichess or Chess.com.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = "GMaster does not guarantee a specific rating gain. Improvement depends " +
                "on consistent, deliberate practice.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showReassessDialog) {
        AlertDialog(
            onDismissRequest = { showReassessDialog = false },
            title = { Text("Reassess your strength?") },
            text = {
                Text(
                    "This reopens the mandatory assessment: 8 tactics and 2 short games. " +
                        "The app stays on that screen until it is finished. Your previous " +
                        "estimates stay in the history.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReassessDialog = false
                        onReassess()
                    },
                ) { Text("Start") }
            },
            dismissButton = {
                TextButton(onClick = { showReassessDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all settings?") },
            text = {
                Text(
                    "Theme, defaults and layout options return to their initial values. " +
                        "Game history and training records are not deleted.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetSettings()
                    },
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear game history?") },
            text = {
                Text(
                    "This permanently deletes stored game records on this device. " +
                        "It cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ThemeSwatch(theme: ThemeId) {
    val colors = ThemeVisuals.forId(theme).gmaster
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.accent)
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .size(16.dp)
                .background(colors.boardLight),
        )
        Box(
            Modifier
                .size(16.dp)
                .background(colors.boardDark),
        )
    }
}

/** Smooth local slider value, committed to DataStore when the drag ends. */
@Composable
private fun VoiceSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onCommit: (Float) -> Unit,
) {
    var local by remember(value) { mutableStateOf(value) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = format(local),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            valueRange = range,
            onValueChangeFinished = { onCommit(local) },
        )
    }
}

/** Human-readable status; never claims voice works when it does not. */
private fun VoiceStatus.describe(): String = when (this) {
    VoiceStatus.Initializing -> "Loading the bundled coach voices…"
    is VoiceStatus.Ready -> "Neural voices ready — $voice."
    is VoiceStatus.NoOfflineVoice -> detail
    is VoiceStatus.Unavailable -> detail
}
