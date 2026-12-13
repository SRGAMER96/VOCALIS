package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "script_lines",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class ScriptLineEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val orderIndex: Int,
    val title: String,
    val scriptText: String,
    val isMultiSpeaker: Boolean = false,
    val selectedTakeId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "takes",
    foreignKeys = [
        ForeignKey(
            entity = ScriptLineEntity::class,
            parentColumns = ["id"],
            childColumns = ["lineId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("lineId"), Index("createdAt")]
)
data class TakeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val lineId: String? = null,
    val label: String,
    val scriptSnapshot: String,
    val voicePrimary: String,
    val voiceSecondary: String? = null,
    val isMultiSpeaker: Boolean = false,
    val styleDirection: String,
    val languageCode: String,
    val modelId: String,
    val audioFilePath: String,
    val durationMs: Long,
    val waveformPeaksCsv: String,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
