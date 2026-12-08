package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val APP_CHECK_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val APP_CHECK_META_PREFS = "truck_hisab_appcheck_meta"
private const val KEY_HAS_INJECTED_DEBUG_TOKEN = "has_injected_debug_token"
private const val KEY_INSTALLED_PROVIDER_MODE = "installed_provider_mode"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private const val MODE_DEBUG_INJECTED = "debug_injected"
private const val MODE_DEBUG_FALLBACK = "debug_fallback"
private const val MODE_RECAPTCHA = "recaptcha"

data class AppCheckDiagnosticResult(
    val ok: Boolean,
    val providerMode: String,
    val buildType: String,
    val errorDetail: String = ""
)

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val siteKey = resolveRecaptchaSiteKey(context)
        val metaPrefs = context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // MUST use synchronous commit() so DebugAppCheckProviderFactory reads it immediately.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(KEY_HAS_INJECTED_DEBUG_TOKEN, true)
                    .putString(KEY_INSTALLED_PROVIDER_MODE, MODE_DEBUG_INJECTED)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from launch intent.")

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            } else if (metaPrefs.getBoolean(KEY_HAS_INJECTED_DEBUG_TOKEN, false)) {
                // Warm relaunch inside emulator/harness where a valid debug token was already injected.
                metaPrefs.edit().putString(KEY_INSTALLED_PROVIDER_MODE, MODE_DEBUG_INJECTED).commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed (persisted debug secret).")
            } else if (siteKey.isNotBlank()) {
                clearStaleAppCheckTokenIfSwitchingProvider(context, metaPrefs, MODE_RECAPTCHA)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for physical device debug APK.")
            } else {
                metaPrefs.edit().putString(KEY_INSTALLED_PROVIDER_MODE, MODE_DEBUG_FALLBACK).commit()
                Log.w(TAG, "No debug token in Intent extra and no recaptcha_site_key found; falling back to Debug provider.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            }
        } else {
            if (siteKey.isNotBlank()) {
                clearStaleAppCheckTokenIfSwitchingProvider(context, metaPrefs, MODE_RECAPTCHA)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed (release build).")
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found or blank in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Verifies that Firebase App Check can obtain a real attestation token before calling Gemini.
 * If the reCAPTCHA Enterprise client failed once during cold start (and cached a failed Task),
 * reinstalling a fresh RecaptchaAppCheckProviderFactory clears the stuck task and retries once.
 * Also surfaces the REAL client-side App Check exception instead of letting Firebase SDK mask it
 * behind a dummy token ("Firebase App Check token is invalid.").
 */
suspend fun ensureAppCheckReadyForAi(
    context: Context,
    forceRefresh: Boolean = false
): AppCheckDiagnosticResult {
    val buildType = if (BuildConfig.DEBUG) "debug" else "release"
    val metaPrefs = context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)
    val mode = metaPrefs.getString(KEY_INSTALLED_PROVIDER_MODE, if (BuildConfig.DEBUG) MODE_DEBUG_FALLBACK else MODE_RECAPTCHA)
        ?: MODE_RECAPTCHA
    val siteKey = resolveRecaptchaSiteKey(context)

    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val token = FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).awaitTask()
        if (token.token.isNotBlank()) {
            AppCheckDiagnosticResult(ok = true, providerMode = mode, buildType = buildType)
        } else {
            AppCheckDiagnosticResult(
                ok = false,
                providerMode = mode,
                buildType = buildType,
                errorDetail = "Empty App Check token returned."
            )
        }
    } catch (firstErr: Exception) {
        Log.w(TAG, "Initial App Check token fetch failed ($mode/$buildType): ${firstErr.message}", firstErr)

        // If we're using reCAPTCHA Enterprise (not emulator-injected debug token),
        // reinstall a fresh RecaptchaAppCheckProviderFactory so any cold-start failed
        // Recaptcha.fetchTaskClient() Task is discarded, then retry once.
        val canReinstallRecaptcha = mode != MODE_DEBUG_INJECTED && siteKey.isNotBlank()
        if (canReinstallRecaptcha) {
            try {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                delay(200L)
                val retryToken = FirebaseAppCheck.getInstance().getAppCheckToken(true).awaitTask()
                if (retryToken.token.isNotBlank()) {
                    Log.d(TAG, "App Check token obtained on fresh reCAPTCHA retry.")
                    return AppCheckDiagnosticResult(
                        ok = true,
                        providerMode = "${mode}_retry",
                        buildType = buildType
                    )
                }
            } catch (retryErr: Exception) {
                Log.e(TAG, "App Check reCAPTCHA retry failed ($buildType): ${retryErr.message}", retryErr)
                return AppCheckDiagnosticResult(
                    ok = false,
                    providerMode = mode,
                    buildType = buildType,
                    errorDetail = extractDeepErrorDetail(retryErr)
                )
            }
        }

        AppCheckDiagnosticResult(
            ok = false,
            providerMode = mode,
            buildType = buildType,
            errorDetail = extractDeepErrorDetail(firstErr)
        )
    }
}

private fun clearStaleAppCheckTokenIfSwitchingProvider(
    context: Context,
    metaPrefs: android.content.SharedPreferences,
    targetMode: String
) {
    val previousMode = metaPrefs.getString(KEY_INSTALLED_PROVIDER_MODE, null)
    if (previousMode != targetMode) {
        runCatching {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            context.getSharedPreferences("$APP_CHECK_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
        }
        metaPrefs.edit()
            .putString(KEY_INSTALLED_PROVIDER_MODE, targetMode)
            .commit()
        Log.d(TAG, "Cleared stale App Check cache when switching provider from $previousMode to $targetMode.")
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String {
    val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
    if (resId == 0) return ""
    return runCatching { context.getString(resId).trim() }.getOrDefault("")
}

private fun extractDeepErrorDetail(error: Throwable): String {
    val parts = mutableListOf<String>()
    var cur: Throwable? = error
    var depth = 0
    while (cur != null && depth < 3) {
        val simpleName = cur::class.java.simpleName
        val msg = cur.message?.trim().orEmpty()
        if (msg.isNotBlank()) {
            parts += "$simpleName: $msg"
        } else {
            parts += simpleName
        }
        cur = cur.cause
        depth++
    }
    return parts.distinct().joinToString(" -> ").take(260)
}

private suspend fun Task<AppCheckToken>.awaitTask(): AppCheckToken =
    suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
