package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptLineEntity
import com.example.data.local.TakeEntity
import com.example.data.prefs.UserSettings
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File

private const val TAG = "CloudSyncRepository"

class CloudSyncRepository(appContext: Context) {
    private val context = appContext.applicationContext
    private val db: FirebaseFirestore by lazy {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        FirebaseFirestore.getInstance(
            context.getString(R.string.firestore_database_id)
        )
    }

    private val audioDir: File
        get() = File(context.filesDir, "audio").apply { mkdirs() }

    private fun userDoc(uid: String): DocumentReference =
        db.collection("users").document(uid)

    private fun projectsCol(uid: String) =
        userDoc(uid).collection("projects")

    private fun linesCol(uid: String, projectId: String) =
        projectsCol(uid).document(projectId).collection("lines")

    private fun takesCol(uid: String) =
        userDoc(uid).collection("takes")

    private fun prefsDoc(uid: String): DocumentReference =
        userDoc(uid).collection("preferences").document("settings")

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val resolvedDisplayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@").orEmpty()
            val payload = hashMapOf<String, Any>(
                "uid" to user.uid,
                "displayName" to resolvedDisplayName.take(120),
                "email" to (user.email?.take(180) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDoc(user.uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProjects(uid: String): Flow<List<ProjectEntity>> {
        val path = "users/$uid/projects"
        return callbackFlow {
            val reg = projectsCol(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents
                        ?.mapNotNull { CloudMapper.toProjectEntity(it) }
                        ?: emptyList()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeProject(uid: String, projectId: String): Flow<ProjectEntity?> {
        val path = "users/$uid/projects/$projectId"
        return callbackFlow {
            val reg = projectsCol(uid).document(projectId)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.GET, path)
                        return@addSnapshotListener
                    }
                    val project = snapshot?.takeIf { it.exists() }?.let { CloudMapper.toProjectEntity(it) }
                    trySend(project)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeLinesForProject(uid: String, projectId: String): Flow<List<ScriptLineEntity>> {
        val path = "users/$uid/projects/$projectId/lines"
        return callbackFlow {
            val reg = linesCol(uid, projectId)
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents
                        ?.mapNotNull { CloudMapper.toScriptLineEntity(it) }
                        ?: emptyList()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeLine(uid: String, projectId: String, lineId: String): Flow<ScriptLineEntity?> {
        val path = "users/$uid/projects/$projectId/lines/$lineId"
        return callbackFlow {
            val reg = linesCol(uid, projectId).document(lineId)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.GET, path)
                        return@addSnapshotListener
                    }
                    val line = snapshot?.takeIf { it.exists() }?.let { CloudMapper.toScriptLineEntity(it) }
                    trySend(line)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeTakes(uid: String): Flow<List<TakeEntity>> {
        val path = "users/$uid/takes"
        return callbackFlow {
            val reg = takesCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents
                        ?.mapNotNull { CloudMapper.toTakeEntity(it, audioDir) }
                        ?: emptyList()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeTakesForLine(uid: String, lineId: String): Flow<List<TakeEntity>> {
        val path = "users/$uid/takes"
        return callbackFlow {
            val reg = takesCol(uid)
                .whereEqualTo("lineId", lineId)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents
                        ?.mapNotNull { CloudMapper.toTakeEntity(it, audioDir) }
                        ?.sortedByDescending { it.createdAt }
                        ?: emptyList()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    fun observePreferences(uid: String): Flow<DocumentSnapshot?> {
        val path = "users/$uid/preferences/settings"
        return callbackFlow {
            val reg = prefsDoc(uid).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(error, OperationType.GET, path)
                    return@addSnapshotListener
                }
                trySend(snapshot)
            }
            awaitClose { reg.remove() }
        }
    }

    suspend fun createProject(uid: String, projectId: String, name: String, description: String): Result<Unit> {
        val path = "users/$uid/projects/$projectId"
        return executeWrite(OperationType.CREATE, path) {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "name" to name.trim().take(120),
                "description" to description.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            projectsCol(uid).document(projectId).set(payload).await()
        }
    }

    suspend fun touchProject(uid: String, projectId: String): Result<Unit> {
        val path = "users/$uid/projects/$projectId"
        return executeWrite(OperationType.UPDATE, path) {
            projectsCol(uid).document(projectId).update(
                mapOf("updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
    }

    suspend fun deleteProject(uid: String, projectId: String): Result<Unit> {
        val path = "users/$uid/projects/$projectId"
        return executeWrite(OperationType.DELETE, path) {
            // Delete child lines first so no orphaned subcollection docs remain
            val linesSnap = linesCol(uid, projectId).get().await()
            if (!linesSnap.isEmpty) {
                val batch = db.batch()
                linesSnap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            projectsCol(uid).document(projectId).delete().await()
        }
    }

    suspend fun createLine(
        uid: String,
        line: ScriptLineEntity
    ): Result<Unit> {
        val path = "users/$uid/projects/${line.projectId}/lines/${line.id}"
        return executeWrite(OperationType.CREATE, path) {
            val payload = hashMapOf<String, Any?>(
                "userId" to uid,
                "projectId" to line.projectId,
                "orderIndex" to line.orderIndex.coerceIn(0, 10000),
                "title" to line.title.trim().take(160),
                "scriptText" to line.scriptText.take(10000),
                "multiSpeaker" to line.isMultiSpeaker,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!line.selectedTakeId.isNullOrBlank()) {
                payload["selectedTakeId"] = line.selectedTakeId
            }
            linesCol(uid, line.projectId).document(line.id).set(payload).await()
            touchProject(uid, line.projectId)
        }
    }

    suspend fun updateLineScript(uid: String, line: ScriptLineEntity): Result<Unit> {
        val path = "users/$uid/projects/${line.projectId}/lines/${line.id}"
        return executeWrite(OperationType.UPDATE, path) {
            val updates = hashMapOf<String, Any?>(
                "orderIndex" to line.orderIndex.coerceIn(0, 10000),
                "title" to line.title.trim().take(160),
                "scriptText" to line.scriptText.take(10000),
                "multiSpeaker" to line.isMultiSpeaker,
                "selectedTakeId" to line.selectedTakeId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            linesCol(uid, line.projectId).document(line.id).update(updates).await()
            touchProject(uid, line.projectId)
        }
    }

    suspend fun setSelectedTake(uid: String, projectId: String, lineId: String, takeId: String?): Result<Unit> {
        val path = "users/$uid/projects/$projectId/lines/$lineId"
        return executeWrite(OperationType.UPDATE, path) {
            linesCol(uid, projectId).document(lineId).update(
                mapOf(
                    "selectedTakeId" to takeId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deleteLine(uid: String, projectId: String, lineId: String): Result<Unit> {
        val path = "users/$uid/projects/$projectId/lines/$lineId"
        return executeWrite(OperationType.DELETE, path) {
            linesCol(uid, projectId).document(lineId).delete().await()
        }
    }

    suspend fun saveTake(
        uid: String,
        take: TakeEntity,
        projectId: String?,
        peaks: List<Float>
    ): Result<Unit> {
        val path = "users/$uid/takes/${take.id}"
        return executeWrite(OperationType.CREATE, path) {
            val fileName = take.audioFilePath.takeIf { it.isNotBlank() }?.let { File(it).name } ?: ""
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "label" to take.label.trim().take(160).ifBlank { "Untitled Take" },
                "scriptSnapshot" to take.scriptSnapshot.take(10000).ifBlank { " " },
                "voicePrimary" to take.voicePrimary.take(64),
                "multiSpeaker" to take.isMultiSpeaker,
                "styleDirection" to take.styleDirection.take(500),
                "languageCode" to take.languageCode.take(32),
                "modelId" to take.modelId.take(80),
                "localFileName" to fileName.take(260),
                "durationMs" to take.durationMs.coerceIn(0L, 3600000L),
                "waveformPeaks" to peaks.take(128).map { it.toDouble() },
                "favorite" to take.isFavorite,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!take.lineId.isNullOrBlank()) {
                payload["lineId"] = take.lineId
            }
            if (!projectId.isNullOrBlank()) {
                payload["projectId"] = projectId
            }
            if (!take.voiceSecondary.isNullOrBlank()) {
                payload["voiceSecondary"] = take.voiceSecondary.take(64)
            }
            takesCol(uid).document(take.id).set(payload).await()
        }
    }

    suspend fun renameTake(uid: String, takeId: String, newName: String): Result<Unit> {
        val path = "users/$uid/takes/$takeId"
        return executeWrite(OperationType.UPDATE, path) {
            takesCol(uid).document(takeId).update(
                mapOf(
                    "label" to newName.trim().take(160).ifBlank { "Untitled Take" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun setTakeFavorite(uid: String, takeId: String, favorite: Boolean): Result<Unit> {
        val path = "users/$uid/takes/$takeId"
        return executeWrite(OperationType.UPDATE, path) {
            takesCol(uid).document(takeId).update(
                mapOf(
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deleteTake(uid: String, takeId: String): Result<Unit> {
        val path = "users/$uid/takes/$takeId"
        return executeWrite(OperationType.DELETE, path) {
            takesCol(uid).document(takeId).delete().await()
        }
    }

    suspend fun savePreferences(uid: String, settings: UserSettings): Result<Unit> {
        val path = "users/$uid/preferences/settings"
        return executeWrite(OperationType.WRITE, path) {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "preferredModelId" to settings.preferredModelId.take(80),
                "defaultVoiceId" to settings.defaultVoiceId.take(64),
                "defaultStylePreset" to settings.defaultStylePreset.name.take(40),
                "defaultLanguageCode" to settings.defaultLanguageCode.take(32),
                "defaultExportQuality" to settings.defaultExportQuality.name.take(40),
                "themeMode" to settings.themeMode.name.take(20),
                "favoriteVoiceIds" to settings.favoriteVoiceIds.toList().take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            prefsDoc(uid).set(payload).await()
        }
    }

    private suspend inline fun executeWrite(
        operationType: OperationType,
        path: String,
        crossinline block: suspend () -> Unit
    ): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED
            ) {
                FirestoreErrorHandler.handleFirestoreError(e, operationType, path)
            } else {
                Log.w(TAG, "Firestore write warning ($operationType $path): ${e.code}", e)
            }
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Firestore operation failed ($operationType $path)", e)
            Result.failure(e)
        }
    }
}
