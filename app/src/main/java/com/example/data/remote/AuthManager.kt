package com.example.data.remote

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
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
private const val SYNTHETIC_DOMAIN = "users.vocalis.app"
private val USERNAME_REGEX = Regex("^[a-z0-9._-]{3,32}$")
private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

sealed interface AuthOutcome {
    data class Success(val user: FirebaseUser) : AuthOutcome
    data class Error(val message: String) : AuthOutcome
}

fun safeAuthStateFlow(appContext: Context): Flow<FirebaseUser?> = callbackFlow {
    val auth = try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        Firebase.auth
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to access FirebaseAuth", t)
        trySend(null)
        awaitClose { }
        return@callbackFlow
    }

    trySend(auth.currentUser)
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
}

class AuthManager(appContext: Context) {
    private val context = appContext.applicationContext

    // Detaches Firestore snapshot listeners slightly before Firebase.auth.signOut()
    // so in-flight listeners do not race into PERMISSION_DENIED during sign-out.
    private val _activeSyncUid = MutableStateFlow<String?>(
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth.currentUser?.uid else null
        }.getOrNull()
    )
    val activeSyncUid: StateFlow<String?> = _activeSyncUid.asStateFlow()

    val authState: Flow<FirebaseUser?> = safeAuthStateFlow(context)

    fun syncActiveUid(uid: String?) {
        _activeSyncUid.value = uid
    }

    suspend fun createAccountWithUsername(
        usernameInput: String,
        password: String
    ): AuthOutcome {
        val displayUsername = usernameInput.trim()
        val resolvedEmail = resolveAuthEmail(displayUsername)
            ?: return AuthOutcome.Error(
                "Username must be 3–32 characters using letters, numbers, '.', '_', or '-' (no spaces)."
            )
        if (password.length < 6) {
            return AuthOutcome.Error("Password must be at least 6 characters long.")
        }

        ensureFirebaseConfiguredError()?.let { return AuthOutcome.Error(it) }

        return try {
            val result = Firebase.auth
                .createUserWithEmailAndPassword(resolvedEmail, password)
                .await()
            val user = result.user
                ?: return AuthOutcome.Error("Account created but no user session was returned.")

            val profileName = displayUsername.substringBefore("@").ifBlank { displayUsername }
            runCatching {
                user.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(profileName)
                        .build()
                ).await()
            }.onFailure { err ->
                Log.w(TAG, "Failed to set displayName on new user profile", err)
            }

            _activeSyncUid.value = user.uid
            AuthOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Account creation failed: ${e.errorCode}", e)
            AuthOutcome.Error(mapFirebaseAuthError(e, isCreate = true))
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            Log.e(TAG, "Unexpected account creation failure", t)
            AuthOutcome.Error(t.localizedMessage ?: "Failed to create account. Please try again.")
        }
    }

    suspend fun signInWithUsername(
        usernameInput: String,
        password: String
    ): AuthOutcome {
        val displayUsername = usernameInput.trim()
        val resolvedEmail = resolveAuthEmail(displayUsername)
            ?: return AuthOutcome.Error("Please enter a valid username (at least 3 characters, no spaces).")
        if (password.isBlank()) {
            return AuthOutcome.Error("Please enter your password.")
        }

        ensureFirebaseConfiguredError()?.let { return AuthOutcome.Error(it) }

        return try {
            val result = Firebase.auth
                .signInWithEmailAndPassword(resolvedEmail, password)
                .await()
            val user = result.user
                ?: return AuthOutcome.Error("Login succeeded but no user session was returned.")
            _activeSyncUid.value = user.uid
            AuthOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Sign-in failed: ${e.errorCode}", e)
            AuthOutcome.Error(mapFirebaseAuthError(e, isCreate = false))
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            Log.e(TAG, "Unexpected sign-in failure", t)
            AuthOutcome.Error(t.localizedMessage ?: "Login failed. Please try again.")
        }
    }

    suspend fun signOut(activityContext: Context) {
        withContext(NonCancellable) {
            _activeSyncUid.value = null
            delay(80L)
            runCatching { Firebase.auth.signOut() }
        }
    }

    private fun ensureFirebaseConfiguredError(): String? {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val app = runCatching { FirebaseApp.initializeApp(context) }.getOrNull()
            if (app == null && FirebaseApp.getApps(context).isEmpty()) {
                return "Firebase config (google-services.json) is missing in this APK. Build from AI Studio or add GOOGLE_SERVICES_JSON in GitHub Secrets."
            }
        }
        return null
    }

    internal fun resolveAuthEmail(rawInput: String): String? {
        val normalized = rawInput.trim().lowercase()
        if (normalized.isEmpty()) return null
        return if (normalized.contains("@")) {
            if (EMAIL_REGEX.matches(normalized)) normalized else null
        } else {
            if (USERNAME_REGEX.matches(normalized)) "$normalized@$SYNTHETIC_DOMAIN" else null
        }
    }

    private fun mapFirebaseAuthError(e: FirebaseAuthException, isCreate: Boolean): String {
        return when (e.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email/Password sign-in is disabled in Firebase Console. Enable Authentication → Sign-in method → Email/Password."
            "ERROR_EMAIL_ALREADY_IN_USE" ->
                "This username is already taken. Switch to Sign In or choose a different username."
            "ERROR_WEAK_PASSWORD" ->
                "Password is too weak. Please choose at least 6 characters."
            "ERROR_USER_NOT_FOUND",
            "ERROR_WRONG_PASSWORD",
            "ERROR_INVALID_CREDENTIAL" ->
                "Incorrect username or password. Please check and try again."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many attempts. Please wait a moment and try again."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error. Check your internet connection and try again."
            else ->
                e.localizedMessage
                    ?: if (isCreate) "Could not create account." else "Could not sign in."
        }
    }
}
