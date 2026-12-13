package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    GET,
    LIST,
    WRITE
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String?
    ): Nothing? {
        if (error is CancellationException) throw error
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val providersJson = currentUser?.providerData
            ?.joinToString(prefix = "[", postfix = "]") { info ->
                """{"providerId":"${escapeJson(info.providerId)}","displayName":"${escapeJson(info.displayName.orEmpty())}","email":"${escapeJson(info.email.orEmpty())}"}"""
            } ?: "[]"

        val payload = buildString {
            append('{')
            append(""""error":"${escapeJson(error.message ?: error.javaClass.simpleName)}",""")
            append(""""operationType":"${operationType.name}",""")
            append(""""path":"${escapeJson(path ?: "")}",""")
            append(""""authInfo":{""")
            append(""""userId":"${escapeJson(currentUser?.uid ?: "")}",""")
            append(""""email":"${escapeJson(currentUser?.email ?: "")}",""")
            append(""""emailVerified":${currentUser?.isEmailVerified ?: false},""")
            append(""""providerInfo":$providersJson""")
            append('}')
            append('}')
        }
        Log.e(TAG, "Firestore Error: $payload", error)
        return null
    }

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }
}
