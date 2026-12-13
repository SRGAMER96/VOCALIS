package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptLineEntity
import com.example.data.local.TakeEntity
import com.example.ui.components.InteractiveWaveform
import com.example.ui.components.formatDurationMs

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    selectedProject: ProjectEntity?,
    projectLines: List<ScriptLineEntity>,
    allTakes: List<TakeEntity>,
    compareLine: ScriptLineEntity?,
    compareTakes: List<TakeEntity>,
    playingClipId: String?,
    isPlaying: Boolean,
    onOpenProject: (String?) -> Unit,
    onOpenCompareLine: (String?) -> Unit,
    onCreateProject: (name: String, description: String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onAddLine: (title: String, script: String, isMultiSpeaker: Boolean) -> Unit,
    onDeleteLine: (String) -> Unit,
    onRecordLineInStudio: (ScriptLineEntity) -> Unit,
    onPlayTake: (TakeEntity) -> Unit,
    onPromoteWinner: (lineId: String, takeId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Sub-level 2: Side-by-side Take Comparison
    if (compareLine != null) {
        BackHandler { onOpenCompareLine(null) }
        CompareTakesView(
            line = compareLine,
            takes = compareTakes,
            playingClipId = playingClipId,
            isPlaying = isPlaying,
            onBack = { onOpenCompareLine(null) },
            onRecordNewTake = { onRecordLineInStudio(compareLine) },
            onPlayTake = onPlayTake,
            onPromoteWinner = { takeId -> onPromoteWinner(compareLine.id, takeId) },
            modifier = modifier
        )
        return
    }

    // Sub-level 1: Project Detail (Lines & Takes)
    if (selectedProject != null) {
        BackHandler { onOpenProject(null) }
        ProjectDetailView(
            project = selectedProject,
            lines = projectLines,
            allTakes = allTakes,
            onBack = { onOpenProject(null) },
            onAddLine = onAddLine,
            onDeleteLine = onDeleteLine,
            onRecordLineInStudio = onRecordLineInStudio,
            onCompareLine = { onOpenCompareLine(it.id) },
            onPlayTake = onPlayTake,
            modifier = modifier
        )
        return
    }

    // Root: Project List
    var showCreateDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }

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
                Text("Projects", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Group script lines & compare multiple takes side-by-side",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("projects_create_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Project")
            }
        }

        if (projects.isEmpty()) {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(42.dp)
                    )
                    Text("No projects yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Create a project to organize multi-line scripts, generate multiple vocal takes per line, and audition takes side-by-side.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { showCreateDialog = true }) {
                        Text("Create First Project")
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(projects, key = { it.id }) { project ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenProject(project.id) }
                            .testTag("project_card_${project.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(project.name, style = MaterialTheme.typography.titleLarge)
                                if (project.description.isNotBlank()) {
                                    Text(
                                        text = project.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteProject(project.id) },
                                modifier = Modifier.testTag("project_delete_${project.id}")
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete project",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Voiceover Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Project name") },
                        placeholder = { Text("e.g. Q4 Brand Documentary") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("project_name_input")
                    )
                    OutlinedTextField(
                        value = newDesc,
                        onValueChange = { newDesc = it },
                        label = { Text("Notes (optional)") },
                        placeholder = { Text("Cast, tone, or client brief") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateProject(newName, newDesc)
                        newName = ""
                        newDesc = ""
                        showCreateDialog = false
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.testTag("project_confirm_create")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProjectDetailView(
    project: ProjectEntity,
    lines: List<ScriptLineEntity>,
    allTakes: List<TakeEntity>,
    onBack: () -> Unit,
    onAddLine: (title: String, script: String, isMultiSpeaker: Boolean) -> Unit,
    onDeleteLine: (String) -> Unit,
    onRecordLineInStudio: (ScriptLineEntity) -> Unit,
    onCompareLine: (ScriptLineEntity) -> Unit,
    onPlayTake: (TakeEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddLineDialog by remember { mutableStateOf(false) }
    var lineTitle by remember { mutableStateOf("") }
    var lineScript by remember { mutableStateOf("") }
    var lineMultiSpeaker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("project_detail_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to projects")
                }
                Column {
                    Text(project.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${lines.size} script line${if (lines.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Button(
                onClick = { showAddLineDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("project_add_line_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Line")
            }
        }

        if (lines.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("No script lines in this project", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Add script lines, record multiple takes in Studio, and compare them side-by-side.",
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
                items(lines, key = { it.id }) { line ->
                    val lineTakes = remember(allTakes, line.id) {
                        allTakes.filter { it.lineId == line.id }
                    }
                    val winningTake = lineTakes.firstOrNull { it.id == line.selectedTakeId } ?: lineTakes.firstOrNull()

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(line.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${lineTakes.size} take${if (lineTakes.size == 1) "" else "s"} recorded",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                IconButton(onClick = { onDeleteLine(line.id) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete line",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Text(
                                text = line.scriptText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onRecordLineInStudio(line) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Record Take")
                                }
                                OutlinedButton(
                                    onClick = { onCompareLine(line) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Compare (${lineTakes.size})")
                                }
                                if (winningTake != null) {
                                    IconButton(onClick = { onPlayTake(winningTake) }) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play selected take")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLineDialog) {
        AlertDialog(
            onDismissRequest = { showAddLineDialog = false },
            title = { Text("Add Script Line") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = lineTitle,
                        onValueChange = { lineTitle = it },
                        label = { Text("Line / Scene title") },
                        placeholder = { Text("e.g. Scene 1 - Opening Hook") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lineScript,
                        onValueChange = { lineScript = it },
                        label = { Text("Script text") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { lineMultiSpeaker = !lineMultiSpeaker }
                    ) {
                        Checkbox(checked = lineMultiSpeaker, onCheckedChange = { lineMultiSpeaker = it })
                        Text("Multi-speaker dialogue line", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddLine(lineTitle, lineScript, lineMultiSpeaker)
                        lineTitle = ""
                        lineScript = ""
                        lineMultiSpeaker = false
                        showAddLineDialog = false
                    },
                    enabled = lineTitle.isNotBlank() && lineScript.isNotBlank()
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLineDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CompareTakesView(
    line: ScriptLineEntity,
    takes: List<TakeEntity>,
    playingClipId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onRecordNewTake: () -> Unit,
    onPlayTake: (TakeEntity) -> Unit,
    onPromoteWinner: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var takeAId by remember(takes) { mutableStateOf(takes.getOrNull(0)?.id) }
    var takeBId by remember(takes) { mutableStateOf(takes.getOrNull(1)?.id ?: takes.getOrNull(0)?.id) }

    val takeA = takes.firstOrNull { it.id == takeAId }
    val takeB = takes.firstOrNull { it.id == takeBId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("compare_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to project")
                }
                Column {
                    Text("Compare Takes", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = line.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Button(onClick = onRecordNewTake, shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Take")
            }
        }

        if (takes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("No takes recorded for this line yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tap New Take to generate your first vocal performance in Studio, then come back to record and compare alternate takes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Take Slot Selectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TakeSlotColumn(
                    slotLabel = "Take A",
                    takes = takes,
                    selectedTake = takeA,
                    selectedWinnerId = line.selectedTakeId,
                    playingClipId = playingClipId,
                    isPlaying = isPlaying,
                    onSelectTake = { takeAId = it.id },
                    onPlayTake = onPlayTake,
                    onPromoteWinner = onPromoteWinner,
                    modifier = Modifier.weight(1f)
                )
                TakeSlotColumn(
                    slotLabel = "Take B",
                    takes = takes,
                    selectedTake = takeB,
                    selectedWinnerId = line.selectedTakeId,
                    playingClipId = playingClipId,
                    isPlaying = isPlaying,
                    onSelectTake = { takeBId = it.id },
                    onPlayTake = onPlayTake,
                    onPromoteWinner = onPromoteWinner,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TakeSlotColumn(
    slotLabel: String,
    takes: List<TakeEntity>,
    selectedTake: TakeEntity?,
    selectedWinnerId: String?,
    playingClipId: String?,
    isPlaying: Boolean,
    onSelectTake: (TakeEntity) -> Unit,
    onPlayTake: (TakeEntity) -> Unit,
    onPromoteWinner: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(
                width = if (selectedTake != null && selectedTake.id == selectedWinnerId) 1.5.dp else 1.dp,
                color = if (selectedTake != null && selectedTake.id == selectedWinnerId) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(slotLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                takes.take(4).forEachIndexed { idx, take ->
                    FilterChip(
                        selected = selectedTake?.id == take.id,
                        onClick = { onSelectTake(take) },
                        label = { Text("#${idx + 1}") }
                    )
                }
            }

            if (selectedTake != null) {
                val isWinner = selectedTake.id == selectedWinnerId
                val isThisPlaying = playingClipId == selectedTake.id && isPlaying
                val peaks = remember(selectedTake.waveformPeaksCsv) {
                    selectedTake.waveformPeaksCsv.split(",").mapNotNull { it.toFloatOrNull() }
                }

                Text(
                    text = selectedTake.voicePrimary,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = formatDurationMs(selectedTake.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = selectedTake.styleDirection.ifBlank { "Default style" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                InteractiveWaveform(
                    peaks = peaks,
                    progress = if (playingClipId == selectedTake.id) 0.5f else 0f,
                    onSeekFraction = { onPlayTake(selectedTake) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                )

                Button(
                    onClick = { onPlayTake(selectedTake) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (isThisPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isThisPlaying) "Pause" else "Audition")
                }

                OutlinedButton(
                    onClick = { onPromoteWinner(selectedTake.id) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (isWinner) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isWinner) "Final Pick" else "Pick Winner")
                }
            }
        }
    }
}
