package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TakeEntity
import com.example.ui.components.InteractiveWaveform
import com.example.ui.components.formatDurationMs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    takes: List<TakeEntity>,
    searchQuery: String,
    playingClipId: String?,
    isPlaying: Boolean,
    onSearchChange: (String) -> Unit,
    onPlayTake: (TakeEntity) -> Unit,
    onLoadIntoEditor: (TakeEntity) -> Unit,
    onRenameTake: (String, String) -> Unit,
    onToggleFavorite: (TakeEntity) -> Unit,
    onExportTake: (TakeEntity) -> Unit,
    onDeleteTake: (TakeEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var renamingTake by remember { mutableStateOf<TakeEntity?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deletingTake by remember { mutableStateOf<TakeEntity?>(null) }
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("Generation History", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${takes.size} saved voiceover clip${if (takes.size == 1) "" else "s"} synced to cloud",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search by title, script, voice, or direction...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )

        if (takes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text("No saved takes yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Every speech clip you generate in Studio or Batch syncs to your account for replay, re-generation, and export.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(takes, key = { it.id }) { take ->
                    val isThisPlaying = playingClipId == take.id && isPlaying
                    val peaks = remember(take.waveformPeaksCsv) {
                        take.waveformPeaksCsv.split(",").mapNotNull { it.toFloatOrNull() }
                    }
                    val voiceBadge = if (take.isMultiSpeaker && take.voiceSecondary != null) {
                        "${take.voicePrimary} + ${take.voiceSecondary}"
                    } else {
                        take.voicePrimary
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .testTag("history_item_${take.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = take.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$voiceBadge • ${take.languageCode} • ${formatDurationMs(take.durationMs)} • ${dateFormatter.format(Date(take.createdAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(take) },
                                    modifier = Modifier.testTag("history_fav_${take.id}")
                                ) {
                                    Icon(
                                        imageVector = if (take.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = "Favorite take",
                                        tint = if (take.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = take.scriptSnapshot,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            InteractiveWaveform(
                                peaks = peaks,
                                progress = if (playingClipId == take.id) 0.5f else 0f,
                                onSeekFraction = { onPlayTake(take) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { onPlayTake(take) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("history_play_${take.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isThisPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isThisPlaying) "Pause" else "Play")
                                    }

                                    TextButton(
                                        onClick = { onLoadIntoEditor(take) },
                                        modifier = Modifier.testTag("history_regen_${take.id}")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Re-edit")
                                    }
                                }

                                Row {
                                    IconButton(
                                        onClick = {
                                            renamingTake = take
                                            renameInput = take.label
                                        },
                                        modifier = Modifier.testTag("history_rename_${take.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Rename take")
                                    }
                                    IconButton(
                                        onClick = { onExportTake(take) },
                                        modifier = Modifier.testTag("history_export_${take.id}")
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = "Export take")
                                    }
                                    IconButton(
                                        onClick = { deletingTake = take },
                                        modifier = Modifier.testTag("history_delete_${take.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete take",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingTake?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingTake = null },
            title = { Text("Rename Generation") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Clip title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameTake(target.id, renameInput)
                    renamingTake = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingTake = null }) { Text("Cancel") }
            }
        )
    }

    deletingTake?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingTake = null },
            title = { Text("Delete Audio Take?") },
            text = { Text("Remove \"${target.label}\" and its local WAV file from this device?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteTake(target)
                    deletingTake = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTake = null }) { Text("Cancel") }
            }
        )
    }
}
