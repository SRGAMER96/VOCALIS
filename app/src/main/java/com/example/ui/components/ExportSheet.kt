package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import com.example.data.local.TakeEntity
import com.example.data.model.AudioExportFormat
import com.example.data.model.ExportQuality

@Composable
fun ExportClipDialog(
    take: TakeEntity,
    defaultQuality: ExportQuality,
    onDismiss: () -> Unit,
    onSaveToDevice: (fileName: String, format: AudioExportFormat, quality: ExportQuality) -> Unit,
    onShareAudio: (fileName: String, format: AudioExportFormat, quality: ExportQuality) -> Unit
) {
    val suggestedBase = remember(take.id) {
        take.label.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .trim('_')
            .take(28)
            .ifBlank { "vocalis_take" }
    }
    var fileName by remember { mutableStateOf(suggestedBase) }
    var format by remember { mutableStateOf(AudioExportFormat.WAV) }
    var quality by remember { mutableStateOf(defaultQuality) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Voiceover", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File name") },
                    suffix = { Text(".${format.extension}") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_filename_input")
                )

                Text("Format", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioExportFormat.entries.forEach { option ->
                        FilterChip(
                            selected = format == option,
                            onClick = { format = option },
                            label = { Text(option.name) },
                            modifier = Modifier.testTag("export_format_${option.name.lowercase()}")
                        )
                    }
                }

                Text("Audio Quality", style = MaterialTheme.typography.labelLarge)
                Column {
                    ExportQuality.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { quality = option }
                                .padding(vertical = 4.dp)
                                .testTag("export_quality_${option.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = quality == option, onClick = { quality = option })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(option.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onShareAudio(fileName.ifBlank { "vocalis_take" }, format, quality)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("export_share_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
                Button(
                    onClick = {
                        onSaveToDevice(fileName.ifBlank { "vocalis_take" }, format, quality)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("export_save_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
