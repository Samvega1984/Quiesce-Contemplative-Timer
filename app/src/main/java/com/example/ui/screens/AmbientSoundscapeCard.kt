package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.theme.AppIcons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioOutputRoute
import com.example.data.model.AmbientCategory
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.preferences.UserPreferences

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AmbientSoundscapeCard(
    selectedAmbient: AmbientSound,
    endBell: BellSound,
    previewingAmbient: AmbientSound?,
    audioOutputRoute: AudioOutputRoute,
    prefs: UserPreferences,
    onSelectAmbient: (AmbientSound) -> Unit,
    onPreviewAmbient: (AmbientSound) -> Unit,
    onStopPreviewAmbient: () -> Unit,
    onPreviewBell: (BellSound) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
    onSetAmbientFadeOutSec: (Int) -> Unit,
    onSetAmbientAutoStopMin: (Int) -> Unit,
    onSetAmbientSpeakerOptimization: (Boolean) -> Unit,
    onSetAmbientBreathModulation: (Boolean) -> Unit,
) {

    val naturalSounds = remember {
        AmbientSound.entries.filter { it.category == AmbientCategory.NATURAL }
    }
    val acousticColors = remember {
        AmbientSound.entries.filter { it.category == AmbientCategory.ACOUSTIC_COLOR }
    }

    val isPreviewingSelected = selectedAmbient != AmbientSound.SILENCE &&
        previewingAmbient == selectedAmbient

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Card Header + Preview/Stop control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "AMBIENT SOUNDSCAPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )

                if (selectedAmbient != AmbientSound.SILENCE) {
                    TextButton(
                        onClick = {
                            if (isPreviewingSelected) {
                                onStopPreviewAmbient()
                            } else {
                                onPreviewAmbient(selectedAmbient)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ambient_preview_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isPreviewingSelected) {
                                AppIcons.Stop
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = stringResource(
                                if (isPreviewingSelected) {
                                    R.string.cd_stop_preview_sound
                                } else {
                                    R.string.cd_preview_sound
                                }
                            ),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPreviewingSelected) "Stop" else "Preview",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Group 1: Natural soundscapes
            Text(
                text = "Natural",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                naturalSounds.forEach { ambient ->
                    AmbientChoiceChip(
                        ambient = ambient,
                        selected = selectedAmbient == ambient,
                        isPreviewing = previewingAmbient == ambient,
                        onClick = { onSelectAmbient(ambient) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Group 2: Acoustic Colors
            Text(
                text = "Acoustic Colors",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                acousticColors.forEach { ambient ->
                    AmbientChoiceChip(
                        ambient = ambient,
                        selected = selectedAmbient == ambient,
                        isPreviewing = previewingAmbient == ambient,
                        onClick = { onSelectAmbient(ambient) },
                    )
                }
            }

            // Quiet acoustic profile caption for the selected sound
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ambient_selected_caption"),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        text = "${selectedAmbient.displayName} · ${selectedAmbient.acousticSpec}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedAmbient == AmbientSound.SILENCE) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = selectedAmbient.contemplativeUse,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Volume & Sound Engine controls only appear when an active soundscape is chosen
            AnimatedVisibility(visible = selectedAmbient != AmbientSound.SILENCE) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Ambient Volume",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
            Text(
                text = "Equal-loudness calibrated across all sounds (−20 LUFS).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = AppIcons.VolumeUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Slider(
                    value = prefs.ambientVolume,
                    onValueChange = onSetAmbientVolume,
                    onValueChangeFinished = {
                        if (selectedAmbient != AmbientSound.SILENCE) {
                            onPreviewAmbient(selectedAmbient)
                        }
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "Ambient volume"
                            stateDescription = "${(prefs.ambientVolume * 100).toInt()} percent"
                        }
                        .testTag("ambient_volume_slider"),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "${(prefs.ambientVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Gentle high-volume listening-level cue (especially for bass-dominant colors)
            val showBassSafetyCue = selectedAmbient.isBassDominant && prefs.ambientVolume > 0.70f
            val showHighVolumeCue = selectedAmbient != AmbientSound.SILENCE && prefs.ambientVolume > 0.82f
            AnimatedVisibility(visible = showBassSafetyCue || showHighVolumeCue) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("ambient_volume_safety_cue"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = AppIcons.Headphones,
                            contentDescription = stringResource(R.string.cd_ambient_safety_note),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (showBassSafetyCue) {
                                "Human ears perceive deep bass more quietly than mid-tones. Keep listening levels gentle (~45–50 dBA) to protect hearing."
                            } else {
                                "Gentle background levels (~45–50 dBA) preserve stillness and reduce listening fatigue."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Calm bell-vs-ambient balance cue when Alarm stream separates channels or sliders diverge
            val alarmStreamSeparatesVolumes = prefs.useAlarmAudioStream &&
                selectedAmbient != AmbientSound.SILENCE &&
                endBell != BellSound.NONE &&
                prefs.bellVolume > 0.01f
            val ambientMuchLouderThanBell = !alarmStreamSeparatesVolumes &&
                selectedAmbient != AmbientSound.SILENCE &&
                endBell != BellSound.NONE &&
                prefs.bellVolume > 0.01f &&
                (prefs.ambientVolume - prefs.bellVolume) >= 0.25f
            val bellMuchLouderThanAmbient = !alarmStreamSeparatesVolumes &&
                selectedAmbient != AmbientSound.SILENCE &&
                endBell != BellSound.NONE &&
                prefs.ambientVolume > 0.05f &&
                (prefs.bellVolume - prefs.ambientVolume) >= 0.45f
            AnimatedVisibility(visible = alarmStreamSeparatesVolumes || ambientMuchLouderThanBell || bellMuchLouderThanAmbient) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("ambient_bell_balance_cue"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = when {
                                alarmStreamSeparatesVolumes ->
                                    "Bells use Android's Alarm volume while soundscapes use Media volume. Tap Test Bell to check balance."
                                ambientMuchLouderThanBell ->
                                    "Ambient (${(prefs.ambientVolume * 100).toInt()}%) is above your bell (${(prefs.bellVolume * 100).toInt()}%). Quiesce gently ducks ambient and lifts soft bells so chimes stay clear."
                                else ->
                                    "Bell (${(prefs.bellVolume * 100).toInt()}%) is much higher than ambient (${(prefs.ambientVolume * 100).toInt()}%). Quiesce softly moderates chimes over quiet soundscapes to prevent startles."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        TextButton(
                            onClick = { onPreviewBell(endBell) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ambient_test_end_bell_button"),
                        ) {
                            Text(
                                text = "Test Bell",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }

            SectionDivider()

            // Progressive Disclosure 1: Sound Engine & Sleep Fade
            var engineExpanded by rememberSaveable { mutableStateOf(false) }
            val autoFadeSummary = if (prefs.ambientAutoStopMin > 0) {
                "Auto-fade ${prefs.ambientAutoStopMin}m"
            } else {
                "Full session"
            }
            val engineSummary = buildString {
                append("${prefs.ambientFadeOutSec}s log fade · $autoFadeSummary")
                if (prefs.ambientBreathModulation) append(" · Breath swell")
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (engineExpanded) {
                            "Collapse sound engine and sleep fade options"
                        } else {
                            "Expand sound engine and sleep fade options"
                        },
                    ) { engineExpanded = !engineExpanded }
                    .semantics {
                        stateDescription = if (engineExpanded) "Expanded" else "Collapsed"
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("ambient_engine_disclosure_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Sound Engine & Sleep Fade",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = engineSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (engineExpanded) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = engineExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Text(
                        text = "Ending Fade-Out Ramp",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Logarithmic fade-out so silence arrives smoothly without startling.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(15, 30, 45, 60).forEach { seconds ->
                            FilterChip(
                                selected = prefs.ambientFadeOutSec == seconds,
                                onClick = { onSetAmbientFadeOutSec(seconds) },
                                label = { Text("${seconds}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier.testTag("ambient_fade_${seconds}s"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Ambient Auto-Fade Timer",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Fades ambient sound off early during long or open sessions to protect REM sleep.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0 to "Full session", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m")
                            .forEach { (minutes, label) ->
                                FilterChip(
                                    selected = prefs.ambientAutoStopMin == minutes,
                                    onClick = { onSetAmbientAutoStopMin(minutes) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                    ),
                                    modifier = Modifier.testTag("ambient_autostop_${minutes}m"),
                                )
                            }
                    }

                    SectionDivider()

                    val speakerSubtitle = when (audioOutputRoute) {
                        AudioOutputRoute.HEADPHONES ->
                            "Headphones detected — full-range 25 Hz bass active. Switches to 80 Hz protection + warmth on phone speaker."
                        AudioOutputRoute.EXTERNAL_AUDIO ->
                            "External audio detected — full-range 25 Hz bass active. Switches to 80 Hz protection + warmth on phone speaker."
                        AudioOutputRoute.PHONE_SPEAKER -> if (prefs.ambientSpeakerOptimization) {
                            "Active on phone speaker — 80 Hz subsonic guard with subtle 185 Hz warmth prevents distortion."
                        } else {
                            "Off — full-range 25 Hz bass output on all speakers."
                        }
                    }
                    SettingsSwitchRow(
                        title = "Phone Speaker Optimization",
                        subtitle = speakerSubtitle,
                        checked = prefs.ambientSpeakerOptimization,
                        onCheckedChange = onSetAmbientSpeakerOptimization,
                        testTag = "ambient_speaker_opt_switch",
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val cycleLabel = BreathCadence.formatTenths(prefs.breathCadence.totalCycleTenths)
                    SettingsSwitchRow(
                        title = "Organic Breath Swell",
                        subtitle = "Subtle ±1.5 dB acoustic ebb and flow synced to your $cycleLabel breath cadence.",
                        checked = prefs.ambientBreathModulation,
                        onCheckedChange = onSetAmbientBreathModulation,
                        testTag = "ambient_breath_mod_switch",
                    )
                }
            }
                }
            }

            // Progressive Disclosure 2: Acoustic & Research Notes
            Spacer(modifier = Modifier.height(6.dp))
            var guideExpanded by rememberSaveable { mutableStateOf(false) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (guideExpanded) {
                            "Collapse acoustic and research notes"
                        } else {
                            "Expand acoustic and research notes"
                        },
                    ) { guideExpanded = !guideExpanded }
                    .semantics {
                        stateDescription = if (guideExpanded) "Expanded" else "Collapsed"
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("ambient_guide_disclosure_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Real-time 32-bit offline DSP · Acoustic guide",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (guideExpanded) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = guideExpanded) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AcousticNoteParagraph(
                            title = "Infinite non-repeating synthesis",
                            body = "Generated live offline in 32-bit float at your device's native sample rate using dual uncorrelated stereo generators and Gaussian shaping—no repeating MP3 loops or codec hiss.",
                        )
                        AcousticNoteParagraph(
                            title = "Choosing an acoustic color",
                            body = "Brown (−6 dB/oct) masks deep HVAC and traffic rumble; Pink (−3 dB/oct) balances every octave like steady rain; Green softens lows and highs around 500 Hz; Grey follows inverted ISO 226 equal-loudness contours; Soft White gently rolls off piercing >8 kHz hiss; Velvet produces ultra-smooth sparse broadband masking.",
                        )
                        AcousticNoteParagraph(
                            title = "Sleep & listening safety",
                            body = "Lab trials show continuous all-night noise at ~50 dB can reduce REM sleep—use the Auto-Fade Timer for bedtime sits and keep volume comfortable (~45–50 dBA).",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientChoiceChip(
    ambient: AmbientSound,
    selected: Boolean,
    isPreviewing: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(ambient.displayName) },
        leadingIcon = if (selected && ambient != AmbientSound.SILENCE) {
            {
                Icon(
                    imageVector = AppIcons.GraphicEq,
                    contentDescription = if (isPreviewing) "Playing preview" else null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.secondary,
        ),
        modifier = Modifier.testTag("ambient_chip_${ambient.id}"),
    )
}

@Composable
private fun AcousticNoteParagraph(
    title: String,
    body: String,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
