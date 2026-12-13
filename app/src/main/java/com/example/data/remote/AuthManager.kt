package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthManager"

sealed interface AuthOutcome {
    data class Success(val user: FirebaseUser) : AuthOutcome
    data object Cancelled : AuthOutcome
    data object NoSavedCredential : AuthOutcome
    data class Error(val message: String) : AuthOutcome
}

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class AuthManager(appContext: Context) {
    private val context = appContext.applicationContext
    private val credentialManager = CredentialManager.create(context)

    // Detaches Firestore snapshot listeners slightly before Firebase.auth.signOut()
    // so in-flight listeners do not race into PERMISSION_DENIED during sign-out.
    private val _activeSyncUid = MutableStateFlow<String?>(Firebase.auth.currentUser?.uid)
    val activeSyncUid: StateFlow<String?> = _activeSyncUid.asStateFlow()

    val authState: Flow<FirebaseUser?> = Firebase.auth.authStateFlow()

    fun syncActiveUid(uid: String?) {
        _activeSyncUid.value = uid
    }

    suspend fun attemptAutoSignIn(activityContext: Context): AuthOutcome {
        val activity = activityContext.findActivity() ?: return AuthOutcome.NoSavedCredential
        val serverClientId = activity.getString(R.string.default_web_client_id)
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = credentialManager.getCredential(activity, request)
            handleGoogleCredentialResponse(response)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            AuthOutcome.NoSavedCredential
        } catch (_: GetCredentialCancellationException) {
            AuthOutcome.Cancelled
        } catch (e: GetCredentialException) {
            Log.d(TAG, "Silent auto sign-in skipped: ${e.type}")
            AuthOutcome.NoSavedCredential
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in error", e)
            AuthOutcome.NoSavedCredential
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): AuthOutcome {
        val activity = activityContext.findActivity()
            ?: return AuthOutcome.Error("Unable to resolve an active screen for Google Sign-In.")
        val serverClientId = activity.getString(R.string.default_web_client_id)
        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val response = credentialManager.getCredential(activity, request)
            handleGoogleCredentialResponse(response)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            AuthOutcome.Cancelled
        } catch (e: NoCredentialException) {
            AuthOutcome.Error("No Google account available on this device. Add one in Android Settings and try again.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google Sign-In failed: ${e.type}", e)
            AuthOutcome.Error(e.errorMessage?.toString() ?: "Google Sign-In failed. Please try again.")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Google Sign-In failure", e)
            AuthOutcome.Error(e.localizedMessage ?: "Sign-in failed. Please try again.")
        }
    }

    private suspend fun handleGoogleCredentialResponse(response: GetCredentialResponse): AuthOutcome {
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val result = Firebase.auth.signInWithCredential(firebaseCred).await()
            val user = result.user
                ?: return AuthOutcome.Error("Authentication succeeded but no Firebase user was returned.")
            _activeSyncUid.value = user.uid
            return AuthOutcome.Success(user)
        }
        return AuthOutcome.Error("Unsupported credential type returned by Credential Manager.")
    }

    suspend fun signOut(activityContext: Context) {
        withContext(NonCancellable) {
            _activeSyncUid.value = null
            delay(80L)
            runCatching { Firebase.auth.signOut() }
            runCatching {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}
