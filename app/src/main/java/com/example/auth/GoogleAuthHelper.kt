package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun Context?.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

suspend fun attemptAutoSignIn(
    context: Context,
    auth: FirebaseAuth = FirebaseAuth.getInstance(),
): FirebaseUser? {
    val activity = context.findActivity() ?: return null
    val clientId = context.getString(R.string.default_web_client_id)
    if (clientId.isBlank()) return null

    return try {
        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val tokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(tokenCredential.idToken, null)
            auth.signInWithCredential(firebaseCredential).await().user
        } else {
            null
        }
    } catch (e: NoCredentialException) {
        null
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Auto sign-in cancelled", e)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Auth", "Auto sign-in unavailable: ${e.message}")
        null
    }
}

sealed interface SignInResult {
    data class Success(val user: FirebaseUser) : SignInResult
    data object Cancelled : SignInResult
    data class Error(val message: String) : SignInResult
}

suspend fun signInWithGoogleInteractive(
    context: Context,
    auth: FirebaseAuth = FirebaseAuth.getInstance(),
): SignInResult {
    val activity = context.findActivity()
        ?: return SignInResult.Error("Unable to open Google Sign-In on this screen.")
    val clientId = context.getString(R.string.default_web_client_id)
    if (clientId.isBlank()) {
        return SignInResult.Error("Google Sign-In configuration is missing.")
    }

    return try {
        val credentialManager = CredentialManager.create(activity)
        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val tokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(tokenCredential.idToken, null)
            val user = auth.signInWithCredential(firebaseCredential).await().user
            if (user != null) {
                SignInResult.Success(user)
            } else {
                SignInResult.Error("Could not complete sign-in. Please try again.")
            }
        } else {
            SignInResult.Error("Unexpected credential type returned by Google.")
        }
    } catch (e: GetCredentialCancellationException) {
        val msg = e.message.orEmpty()
        Log.w("Auth", "Google Sign-In cancelled or rejected: $msg", e)
        if (msg.contains("developer console", ignoreCase = true) ||
            msg.contains("28444") ||
            msg.contains("reauth", ignoreCase = true) ||
            msg.contains("not set up", ignoreCase = true)
        ) {
            SignInResult.Error("Google Sign-In setup mismatch (SHA-1). Please check Firebase Android app fingerprint.")
        } else {
            SignInResult.Cancelled
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Google Sign-In failed", e)
        SignInResult.Error("Sign-in failed. Please check your connection and try again.")
    }
}

suspend fun signOutWithCleanup(
    context: Context,
    auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
    withContext(NonCancellable) {
        runCatching {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }.onFailure {
            Log.w("Auth", "Could not clear credential state: ${it.message}")
        }
        auth.signOut()
    }
}
