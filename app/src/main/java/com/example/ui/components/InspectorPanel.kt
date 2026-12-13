package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.StylePreset
import com.example.data.model.VoiceCatalog
import com.example.ui.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioInspectorContent(
    studioState: StudioUiState,
    playbackSpeed: Float,
    onPrimaryVoiceChange: (String) -> Unit,
    onSecondaryVoiceChange: (String) -> Unit,
    onToggleMultiSpeaker: (Boolean) -> Unit,
    onStylePresetSelect: (StylePreset) -> Unit,
    onStyleDirectionChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onToggleSplitParagraphs: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onBrowseAllVoices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryVoice = VoiceCatalog.findById(studioState.primaryVoiceId)
    val secondaryVoice = VoiceCatalog.findById(studioState.secondaryVoiceId)
    val selectedLang = VoiceCatalog.languages.firstOrNull { it.code == studioState.languageCode }
        ?: VoiceCatalog.languages.first()

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Voice & Direction", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = "All 30 voices",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBrowseAllVoices)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("inspector_browse_voices_link")
            )
        }

        // Speaker Mode Switch (Single vs Multi-Speaker)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (studioState.isMultiSpeaker) Icons.Filled.People else Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Multi-Speaker Dialogue", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (studioState.isMultiSpeaker) "Assign Speaker1 & Speaker2 voices" else "Single narrator voice",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = studioState.isMultiSpeaker,
                    onCheckedChange = onToggleMultiSpeaker,
                    modifier = Modifier.testTag("inspector_multispeaker_switch")
                )
            }
        }

        // Primary Voice Selector
        VoiceDropdownSelector(
            label = if (studioState.isMultiSpeaker) "Speaker 1 Voice" else "Voice",
            selectedVoiceName = "${primaryVoice.name} • ${primaryVoice.primaryTone} (${primaryVoice.gender.label})",
            onVoiceSelected = onPrimaryVoiceChange,
            testTag = "inspector_primary_voice_selector"
        )

        if (studioState.isMultiSpeaker) {
            VoiceDropdownSelector(
                label = "Speaker 2 Voice",
                selectedVoiceName = "${secondaryVoice.name} • ${secondaryVoice.primaryTone} (${secondaryVoice.gender.label})",
                onVoiceSelected = onSecondaryVoiceChange,
                testTag = "inspector_secondary_voice_selector"
            )
        }

        // Style Direction Field + 7 Presets
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Style & Direction", style = MaterialTheme.typography.titleMedium)
            }

            OutlinedTextField(
                value = studioState.styleDirection,
                onValueChange = onStyleDirectionChange,
                label = { Text("Acting direction") },
                placeholder = { Text("e.g. calm documentary narrator, whisper, excited ad read") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspector_direction_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StylePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = studioState.selectedStylePreset == preset,
                        onClick = { onStylePresetSelect(preset) },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("preset_chip_${preset.name.lowercase()}")
                    )
                }
            }
        }

        // Language Selector
        LanguageDropdownSelector(
            selectedLabel = "${selectedLang.name} (${selectedLang.nativeName})",
            onLanguageSelected = onLanguageChange
        )

        // Paragraph Chunking Toggle
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Paragraph Auto-Chunking", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Splits long scripts cleanly without cutoff",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = studioState.splitParagraphs,
                    onCheckedChange = onToggleSplitParagraphs,
                    modifier = Modifier.testTag("inspector_split_paragraphs_switch")
                )
            }
        }

        // Playback Speed Control (0.75x - 1.5x)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Playback Speed", style = MaterialTheme.typography.titleMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                    val selected = kotlin.math.abs(playbackSpeed - speed) < 0.05f
                    FilterChip(
                        selected = selected,
                        onClick = { onSpeedChange(speed) },
                        label = { Text("${speed}x") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspector_speed_${speed}x")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun VoiceDropdownSelector(
    label: String,
    selectedVoiceName: String,
    onVoiceSelected: (String) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = true }
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(selectedVoiceName, style = MaterialTheme.typography.bodyLarge)
                Text("Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.height(340.dp)
            ) {
                VoiceCatalog.allVoices.forEach { voice ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    "${voice.name} • ${voice.primaryTone}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "${voice.gender.label} — ${voice.tags.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            onVoiceSelected(voice.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageDropdownSelector(
    selectedLabel: String,
    onLanguageSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Language", style = MaterialTheme.typography.titleMedium)
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = true }
                .testTag("inspector_language_selector")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(selectedLabel, style = MaterialTheme.typography.bodyLarge)
                Text("Select", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                VoiceCatalog.languages.forEach { lang ->
                    DropdownMenuItem(
                        text = { Text("${lang.name} (${lang.nativeName})") },
                        onClick = {
                            onLanguageSelected(lang.code)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
