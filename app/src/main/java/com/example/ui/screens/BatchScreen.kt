package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioExportFormat
import com.example.data.model.ExportQuality
import com.example.data.model.VoiceCatalog
import com.example.ui.viewmodel.BatchClipItem
import com.example.ui.viewmodel.BatchItemStatus
import com.example.ui.viewmodel.BatchUiState

@Composable
fun BatchScreen(
    uiState: BatchUiState,
    defaultQuality: ExportQuality,
    onRawTextChange: (String) -> Unit,
    onLoadSampleBatch: () -> Unit,
    onVoiceChange: (String) -> Unit,
    onStartBatch: () -> Unit,
    onCancelBatch: () -> Unit,
    onRetryItem: (String) -> Unit,
    onPlayItem: (BatchClipItem) -> Unit,
    onRequestExportZip: (AudioExportFormat, ExportQuality) -> Unit,
    modifier: Modifier = Modifier
) {
    var voiceDropdownOpen by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf(false) }
    var zipFormat by remember { mutableStateOf(AudioExportFormat.WAV) }
    var zipQuality by remember { mutableStateOf(defaultQuality) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Batch Mode", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Generate each line as its own audio clip & download all as ZIP",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onLoadSampleBatch, modifier = Modifier.testTag("batch_load_sample")) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sample")
            }
        }

        // Batch Voice Selector & Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { voiceDropdownOpen = true }
                    .testTag("batch_voice_selector")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Voice: ${uiState.voiceId}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(
                    expanded = voiceDropdownOpen,
                    onDismissRequest = { voiceDropdownOpen = false },
                    modifier = Modifier.height(320.dp)
                ) {
                    VoiceCatalog.allVoices.forEach { voice ->
                        DropdownMenuItem(
                            text = { Text("${voice.name} • ${voice.primaryTone} (${voice.gender.label})") },
                            onClick = {
                                onVoiceChange(voice.id)
                                voiceDropdownOpen = false
                            }
                        )
                    }
                }
            }

            if (uiState.isRunning) {
                OutlinedButton(
                    onClick = onCancelBatch,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("batch_cancel_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop")
                }
            } else {
                Button(
                    onClick = onStartBatch,
                    enabled = uiState.items.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("batch_generate_button")
                ) {
                    Text("Generate (${uiState.totalCount})")
                }
            }
        }

        OutlinedTextField(
            value = uiState.rawLinesText,
            onValueChange = onRawTextChange,
            label = { Text("Paste lines (one clip per line)") },
            placeholder = { Text("Line 1: Welcome to...\nLine 2: Next chapter...") },
            minLines = 4,
            maxLines = 7,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("batch_lines_input")
        )

        if (uiState.totalCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.completedCount} / ${uiState.totalCount} clips generated",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedButton(
                    onClick = { showZipDialog = true },
                    enabled = uiState.completedCount > 0 && !uiState.isRunning,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("batch_download_zip_button")
                ) {
                    Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download ZIP")
                }
            }

            LinearProgressIndicator(
                progress = {
                    if (uiState.totalCount == 0) 0f
                    else uiState.completedCount.toFloat() / uiState.totalCount.toFloat()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.secondary
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(uiState.items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Clip #${item.index}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.status is BatchItemStatus.Failed) {
                                Text(
                                    text = item.status.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        when (item.status) {
                            BatchItemStatus.Queued -> {
                                Text(
                                    text = "Queued",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BatchItemStatus.Generating -> {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                            is BatchItemStatus.Done -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "Generated",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    IconButton(onClick = { onPlayItem(item) }) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play batch clip")
                                    }
                                }
                            }
                            is BatchItemStatus.Failed -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.ErrorOutline,
                                        contentDescription = "Failed",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    IconButton(onClick = { onRetryItem(item.id) }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Retry clip")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showZipDialog) {
        AlertDialog(
            onDismissRequest = { showZipDialog = false },
            title = { Text("Export Batch ZIP") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Choose audio format inside the ZIP archive:", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioExportFormat.entries.forEach { option ->
                            FilterChip(
                                selected = zipFormat == option,
                                onClick = { zipFormat = option },
                                label = { Text(option.name) }
                            )
                        }
                    }
                    Text("Quality:", style = MaterialTheme.typography.labelLarge)
                    ExportQuality.entries.forEach { q ->
                        FilterChip(
                            selected = zipQuality == q,
                            onClick = { zipQuality = q },
                            label = { Text(q.label) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showZipDialog = false
                    onRequestExportZip(zipFormat, zipQuality)
                }) {
                    Text("Save ZIP")
                }
            },
            dismissButton = {
                TextButton(onClick = { showZipDialog = false }) { Text("Cancel") }
            }
        )
    }
}
