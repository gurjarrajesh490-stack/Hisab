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
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object GoogleAuthHelper {

    private const val TAG = "Auth"

    @Volatile
    private var interactiveSignInActive = false

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    /**
     * Silent auto sign-in on startup using GetGoogleIdOption (one option per request).
     */
    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        if (interactiveSignInActive) return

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
                val activityOrContext = context.findActivity() ?: context
                val result = withTimeoutOrNull(4000L) {
                    credentialManager.getCredential(activityOrContext, request)
                }
                val cred = result?.credential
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
     * Interactive Google Sign-In using GetSignInWithGoogleOption (one option per request).
     * Surfaces Play Services / SHA-1 configuration diagnostics clearly instead of silent bounce-back.
     */
    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
            return
        }

        val activity = context.findActivity()
        if (activity == null) {
            onAuthError("Unable to launch sign-in from current context.")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        interactiveSignInActive = true
        scope.launch {
            try {
                val result = credentialManager.getCredential(activity, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    try {
                        Firebase.auth.signInWithCredential(
                            GoogleAuthProvider.getCredential(token, null)
                        ).await()
                        onAuthSuccess()
                    } catch (firebaseErr: Exception) {
                        Log.e(TAG, "Firebase signInWithCredential failed", firebaseErr)
                        onAuthError(
                            "Firebase Auth एरर: ${firebaseErr.localizedMessage ?: "Firebase में Google Sign-In चालू नहीं है या नेटवर्क समस्या है।"}"
                        )
                    }
                } else {
                    onAuthError("Unexpected credential type received: ${cred.type}")
                }
            } catch (e: GetCredentialCancellationException) {
                val rawMsg = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
                Log.w(TAG, "Google Sign-In cancelled/interrupted: $rawMsg", e)
                val lower = rawMsg.lowercase()
                val looksLikeConfigError =
                    lower.contains("28444") ||
                        lower.contains("developer") ||
                        lower.contains("console") ||
                        lower.contains("sha") ||
                        lower.contains("10:") ||
                        lower.contains("16:")
                if (looksLikeConfigError) {
                    onAuthError(
                        "Google Login SHA-1 कॉन्फ़िगरेशन मैच नहीं हुआ ($rawMsg)। कृपया सही debug.keystore से बने नवीनतम APK को इंस्टॉल करें।"
                    )
                } else {
                    // Play Services sometimes returns CancellationException when SHA-1 mismatches OAuth client
                    onAuthError(
                        "लॉगिन पूरा नहीं हुआ। अगर आपने ईमेल चुना था फिर भी लॉगिन नहीं हुआ, तो इस APK की Signing Key (SHA-1) Firebase से मैच नहीं कर रही है। (${rawMsg.ifBlank { "Cancelled" }})"
                    )
                }
            } catch (e: NoCredentialException) {
                val rawMsg = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
                Log.e(TAG, "NoCredentialException during Google Sign-In: $rawMsg", e)
                onAuthError(
                    "इस डिवाइस पर Google अकाउंट उपलब्ध नहीं है या Google Play Services अपडेट चाहिए। ($rawMsg)"
                )
            } catch (e: GetCredentialException) {
                val rawMsg = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
                Log.e(TAG, "GetCredentialException: ${e.type} - $rawMsg", e)
                onAuthError("Google Login एरर: ${rawMsg.ifBlank { e.type }}")
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Login fail ho gaya. Dobara try karein.")
            } finally {
                interactiveSignInActive = false
            }
        }
    }

    /**
     * Safe sign-out wrapped in NonCancellable to clear Credential Manager state before signing out.
     */
    fun signOut(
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
}
