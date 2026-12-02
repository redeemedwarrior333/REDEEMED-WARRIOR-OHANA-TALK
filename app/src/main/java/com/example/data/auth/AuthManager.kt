package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Google Sign-In using the standard account-picker flow (GetGoogleIdOption with
 * filterByAuthorizedAccounts=false). More reliable than GetSignInWithGoogleOption,
 * which requires the official Google-branded button and offers no account picker.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(clientId)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val activityContext = context as? Activity
                ?: throw IllegalStateException("Google Sign-In requires an Activity context.")
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Google sign-in failed")
        }
    }
}

/**
 * Email + password sign in for an existing account.
 */
fun onEmailSignInClicked(
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    if (email.isBlank() || password.isBlank()) {
        onAuthError("Please enter your email and password.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(email.trim(), password).await()
            onAuthSuccess()
        } catch (e: FirebaseAuthInvalidUserException) {
            onAuthError("No account found with that email. Try creating one.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            onAuthError("Incorrect email or password.")
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed", e)
            onAuthError(friendlyAuthMessage(e))
        }
    }
}

/**
 * Email + password account creation.
 */
fun onEmailSignUpClicked(
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    if (email.isBlank() || password.isBlank()) {
        onAuthError("Please enter your email and a password.")
        return
    }
    if (password.length < 6) {
        onAuthError("Password must be at least 6 characters.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.createUserWithEmailAndPassword(email.trim(), password).await()
            onAuthSuccess()
        } catch (e: FirebaseAuthWeakPasswordException) {
            onAuthError("Password is too weak. Use at least 6 characters.")
        } catch (e: FirebaseAuthUserCollisionException) {
            onAuthError("An account already exists with that email. Sign in instead.")
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-up failed", e)
            onAuthError(friendlyAuthMessage(e))
        }
    }
}

/**
 * Send a password reset email.
 */
fun onForgotPasswordClicked(
    email: String,
    onSent: () -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    if (email.isBlank()) {
        onError("Enter your email first, then tap Forgot Password.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(email.trim()).await()
            onSent()
        } catch (e: Exception) {
            Log.e(TAG, "Password reset failed", e)
            onError(friendlyAuthMessage(e))
        }
    }
}

/**
 * Guest access via anonymous auth (enable Anonymous sign-in in Firebase console).
 */
fun onGuestSignInClicked(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        try {
            Firebase.auth.signInAnonymously().await()
            onAuthSuccess()
        } catch (e: Exception) {
            Log.e(TAG, "Guest sign-in failed", e)
            onAuthError("Guest access unavailable: ${e.localizedMessage ?: "try another method"}")
        }
    }
}

private fun friendlyAuthMessage(e: Exception): String {
    return when {
        e is FirebaseAuthException && e.errorCode == "ERROR_NETWORK_REQUEST_FAILED" -> "Network error. Check your connection and try again."
        e.message?.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) == true ->
            "This sign-in method is not enabled in Firebase. Enable it in the Firebase console under Authentication > Sign-in method."
        e.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true ->
            "This sign-in method is disabled. Enable it in Firebase Authentication settings."
        else -> e.localizedMessage ?: "Authentication failed. Please try again."
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
