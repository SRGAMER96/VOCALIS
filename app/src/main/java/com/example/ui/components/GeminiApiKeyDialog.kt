package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.TtsModelOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiApiKeyDialog(
    currentApiKey: String,
    isCustomKeyEnabled: Boolean,
    preferredModelId: String,
    onDismiss: () -> Unit,
    onSaveAndActivate: (apiKey: String, modelId: String) -> Unit,
    onClearAndUseBuiltIn: () -> Unit
) {
    var apiKeyDraft by remember(currentApiKey) { mutableStateOf(currentApiKey) }
    var selectedModelId by remember(preferredModelId, isCustomKeyEnabled) {
        mutableStateOf(
            if (isCustomKeyEnabled && preferredModelId.isNotBlank()) {
                preferredModelId
            } else {
                TtsModelOption.GEMINI_2_5_FLASH_TTS.modelId
            }
        )
    }
    var showKey by remember { mutableStateOf(false) }
    val trimmedDraft = apiKeyDraft.trim()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Gemini API Key",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                Text(
                    text = "Paste your Google AI Studio Gemini API key below. It stays strictly on this device and bypasses Built-in AI restrictions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text("Gemini API Key") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showKey) "Hide API key" else "Show API key"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_api_key_input")
                )

                Text(
                    text = "Voice Model",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TtsModelOption.entries.forEach { option ->
                        FilterChip(
                            selected = selectedModelId == option.modelId,
                            onClick = { selectedModelId = option.modelId },
                            label = { Text(option.displayName) },
                            modifier = Modifier.testTag("dialog_model_${option.name.lowercase()}")
                        )
                    }
                }

                Button(
                    onClick = { onSaveAndActivate(trimmedDraft, selectedModelId) },
                    enabled = trimmedDraft.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_save_api_key_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save & Use API Key")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCustomKeyEnabled || currentApiKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = onClearAndUseBuiltIn,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("dialog_clear_api_key_button")
                        ) {
                            Text("Remove Key")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dialog_cancel_api_key_button")
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
