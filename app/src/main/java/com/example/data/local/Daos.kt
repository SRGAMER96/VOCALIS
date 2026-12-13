package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun getAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeProject(id: String): Flow<ProjectEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)

    @Query("UPDATE projects SET updatedAt = :timestamp WHERE id = :id")
    suspend fun touchProject(id: String, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface ScriptLineDao {
    @Query("SELECT * FROM script_lines WHERE projectId = :projectId ORDER BY orderIndex ASC, updatedAt ASC")
    fun getLinesForProject(projectId: String): Flow<List<ScriptLineEntity>>

    @Query("SELECT * FROM script_lines WHERE id = :lineId")
    fun observeLine(lineId: String): Flow<ScriptLineEntity?>

    @Query("SELECT * FROM script_lines WHERE id = :lineId")
    suspend fun getLineById(lineId: String): ScriptLineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLine(line: ScriptLineEntity)

    @Update
    suspend fun updateLine(line: ScriptLineEntity)

    @Query("UPDATE script_lines SET selectedTakeId = :takeId, updatedAt = :timestamp WHERE id = :lineId")
    suspend fun setSelectedTake(lineId: String, takeId: String?, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM script_lines WHERE id = :lineId")
    suspend fun deleteLineById(lineId: String)
}

@Dao
interface TakeDao {
    @Query("SELECT * FROM takes ORDER BY createdAt DESC")
    fun getAllTakes(): Flow<List<TakeEntity>>

    @Query("SELECT * FROM takes WHERE lineId = :lineId ORDER BY createdAt DESC")
    fun getTakesForLine(lineId: String): Flow<List<TakeEntity>>

    @Query("SELECT * FROM takes WHERE id = :id")
    suspend fun getTakeById(id: String): TakeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTake(take: TakeEntity)

    @Query("UPDATE takes SET label = :newLabel WHERE id = :id")
    suspend fun renameTake(id: String, newLabel: String)

    @Query("UPDATE takes SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM takes WHERE id = :id")
    suspend fun deleteTakeById(id: String)
}
