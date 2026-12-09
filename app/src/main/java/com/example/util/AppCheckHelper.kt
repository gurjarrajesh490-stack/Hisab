package com.example.util

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.recaptcha.Recaptcha
import com.google.android.recaptcha.RecaptchaAction
import com.google.android.recaptcha.RecaptchaException
import com.google.android.recaptcha.RecaptchaTasksClient
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.appcheck.AppCheckProvider
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.Executors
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

private const val RECAPTCHA_TIMEOUT_MS = 25_000L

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
 *
 * Firebase's built-in RecaptchaAppCheckProvider caches its Recaptcha.fetchTaskClient() Task
 * permanently inside ProviderMultiResourceComponent. If cold-start initialization fails once
 * (for example with RecaptchaException: Network Error), every subsequent call stays stuck on
 * that failed Task. When that happens, this helper installs ResilientRecaptchaAppCheckProviderFactory,
 * which bypasses the stuck cache, uses Recaptcha.getTasksClient() with a 25s timeout, and retries
 * cleanly. If network attestation still fails, it runs a fast HTTPS probe to diagnose why.
 */
suspend fun ensureAppCheckReadyForAi(
    context: Context,
    forceRefresh: Boolean = false
): AppCheckDiagnosticResult {
    val buildType = if (BuildConfig.DEBUG) "debug" else "release"
    val metaPrefs = context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)
    val mode = metaPrefs.getString(
        KEY_INSTALLED_PROVIDER_MODE,
        if (BuildConfig.DEBUG) MODE_DEBUG_FALLBACK else MODE_RECAPTCHA
    ) ?: MODE_RECAPTCHA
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

        val canUseResilientRecaptcha = mode != MODE_DEBUG_INJECTED && siteKey.isNotBlank()
        if (canUseResilientRecaptcha) {
            try {
                // Bypass ProviderMultiResourceComponent's permanently failed fetchTaskClient cache
                // by installing our resilient provider using Recaptcha.getTasksClient(..., 25s).
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    ResilientRecaptchaAppCheckProviderFactory(siteKey)
                )
                val retryToken = FirebaseAppCheck.getInstance().getAppCheckToken(true).awaitTask()
                if (retryToken.token.isNotBlank()) {
                    Log.d(TAG, "App Check token obtained via ResilientRecaptchaAppCheckProviderFactory.")
                    return AppCheckDiagnosticResult(
                        ok = true,
                        providerMode = "${mode}_resilient",
                        buildType = buildType
                    )
                }
            } catch (retryErr: Exception) {
                Log.e(TAG, "Resilient reCAPTCHA App Check retry failed ($buildType): ${retryErr.message}", retryErr)
                val probeSummary = probeRecaptchaEndpoints()
                val detail = buildUserActionableDetail(retryErr, probeSummary)
                return AppCheckDiagnosticResult(
                    ok = false,
                    providerMode = mode,
                    buildType = buildType,
                    errorDetail = detail
                )
            }
        }

        val probeSummary = if (firstErr is RecaptchaException) probeRecaptchaEndpoints() else ""
        AppCheckDiagnosticResult(
            ok = false,
            providerMode = mode,
            buildType = buildType,
            errorDetail = buildUserActionableDetail(firstErr, probeSummary)
        )
    }
}

private class ResilientRecaptchaAppCheckProviderFactory(
    private val siteKey: String
) : AppCheckProviderFactory {
    override fun create(firebaseApp: FirebaseApp): AppCheckProvider {
        return ResilientRecaptchaAppCheckProvider(firebaseApp, siteKey)
    }
}

/**
 * Resilient App Check provider backed by reCAPTCHA Enterprise Android SDK.
 * Unlike Firebase's default RecaptchaAppCheckProvider, this never permanently caches a failed
 * RecaptchaTasksClient task and uses an explicit 25-second timeout via Recaptcha.getTasksClient().
 */
private class ResilientRecaptchaAppCheckProvider(
    private val firebaseApp: FirebaseApp,
    private val siteKey: String
) : AppCheckProvider {

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val action = RecaptchaAction.custom("fire_app_check")

    @Volatile
    private var cachedClient: RecaptchaTasksClient? = null

    override fun getToken(): Task<AppCheckToken> = fetchAppCheckToken(isLimitedUse = false)

    override fun getLimitedUseToken(): Task<AppCheckToken> = fetchAppCheckToken(isLimitedUse = true)

    private fun fetchAppCheckToken(isLimitedUse: Boolean): Task<AppCheckToken> {
        val app = firebaseApp.applicationContext as? Application
            ?: return Tasks.forException(
                FirebaseException("Application context unavailable for reCAPTCHA.")
            )

        val clientTask: Task<RecaptchaTasksClient> = cachedClient?.let { Tasks.forResult(it) }
            ?: Recaptcha.getTasksClient(app, siteKey, RECAPTCHA_TIMEOUT_MS)
                .continueWithTask(ioExecutor) { task ->
                    if (task.isSuccessful) {
                        val client = task.result
                        cachedClient = client
                        Tasks.forResult(client)
                    } else {
                        // Do NOT cache failure; allow clean retry on next attempt.
                        cachedClient = null
                        // Fallback once to fetchTaskClient if getTasksClient failed
                        Recaptcha.fetchTaskClient(app, siteKey).continueWithTask(ioExecutor) { fetchTask ->
                            if (fetchTask.isSuccessful) {
                                cachedClient = fetchTask.result
                                Tasks.forResult(fetchTask.result)
                            } else {
                                Tasks.forException(
                                    fetchTask.exception
                                        ?: task.exception
                                        ?: FirebaseException("Recaptcha client initialization failed.")
                                )
                            }
                        }
                    }
                }

        return clientTask
            .onSuccessTask(ioExecutor) { client ->
                client.executeTask(action, RECAPTCHA_TIMEOUT_MS)
            }
            .onSuccessTask(ioExecutor) { recaptchaToken ->
                Tasks.call(ioExecutor) {
                    exchangeRecaptchaEnterpriseToken(
                        firebaseApp = firebaseApp,
                        recaptchaToken = recaptchaToken,
                        isLimitedUse = isLimitedUse
                    )
                }
            }
    }

    private fun exchangeRecaptchaEnterpriseToken(
        firebaseApp: FirebaseApp,
        recaptchaToken: String,
        isLimitedUse: Boolean
    ): AppCheckToken {
        val options = firebaseApp.options
        val projectId = options.projectId
            ?: throw FirebaseException("Firebase projectId is missing.")
        val appId = options.applicationId
        val apiKey = options.apiKey
        val context = firebaseApp.applicationContext

        val endpoint =
            "https://firebaseappcheck.googleapis.com/v1/projects/$projectId/apps/$appId:exchangeRecaptchaEnterpriseToken?key=$apiKey"
        val url = URL(endpoint)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("X-Android-Package", context.packageName)
            computeSigningCertSha1Hex(context)?.let { certSha1 ->
                setRequestProperty("X-Android-Cert", certSha1)
            }
        }

        val payloadJson = JSONObject().apply {
            put("recaptchaEnterpriseToken", recaptchaToken)
            if (isLimitedUse) {
                put("limited_use", true)
            }
        }.toString()
        val payloadBytes = payloadJson.toByteArray(StandardCharsets.UTF_8)
        conn.setFixedLengthStreamingMode(payloadBytes.size)

        try {
            conn.outputStream.use { out ->
                out.write(payloadBytes)
            }

            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).readText()
            }.orEmpty()

            if (status !in 200..299) {
                throw FirebaseException("AppCheck exchange HTTP $status: ${body.take(180)}")
            }

            val json = JSONObject(body)
            val jwt = json.optString("token", "").trim()
            if (jwt.isBlank()) {
                throw FirebaseException("AppCheck exchange returned empty token.")
            }
            val ttlSeconds = parseTtlSeconds(json.optString("ttl", "3600s"))
            val expireAtMillis = System.currentTimeMillis() + (ttlSeconds * 1000L)
            return SimpleAppCheckToken(jwt, expireAtMillis)
        } finally {
            conn.disconnect()
        }
    }
}

private class SimpleAppCheckToken(
    private val jwtToken: String,
    private val expireTime: Long
) : AppCheckToken() {
    override fun getToken(): String = jwtToken
    override fun getExpireTimeMillis(): Long = expireTime
}

private fun parseTtlSeconds(rawTtl: String): Long {
    val cleaned = rawTtl.trim().removeSuffix("s")
    return cleaned.toDoubleOrNull()?.toLong()?.coerceAtLeast(60L) ?: 3600L
}

@Suppress("DEPRECATION")
private fun computeSigningCertSha1Hex(context: Context): String? {
    return runCatching {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures
        }
        val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString("") { "%02X".format(it) }
    }.getOrNull()
}

private suspend fun probeRecaptchaEndpoints(): String = withContext(Dispatchers.IO) {
    val checks = listOf(
        "recaptcha" to "https://www.recaptcha.net/recaptcha/api3/ac",
        "gstatic" to "https://www.gstatic.com/recaptcha/releases/",
        "appcheck" to "https://firebaseappcheck.googleapis.com/"
    )
    checks.joinToString(", ") { (label, urlStr) ->
        val status = runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 4_000
                readTimeout = 4_000
                instanceFollowRedirects = false
            }
            try {
                "HTTP ${conn.responseCode}"
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            err::class.java.simpleName
        }
        "$label=$status"
    }
}

private fun buildUserActionableDetail(error: Throwable, probeSummary: String): String {
    val core = extractDeepErrorDetail(error)
    val recaptchaCode = (error as? RecaptchaException)?.errorCode?.name
    val isRecaptchaNetwork = recaptchaCode == "NETWORK_ERROR" ||
        core.contains("Network Error", ignoreCase = true)
    val isAttestationRejected = core.contains("App attestation failed", ignoreCase = true) ||
        core.contains("HTTP 403", ignoreCase = true) ||
        core.contains("PERMISSION_DENIED", ignoreCase = true)

    return buildString {
        when {
            isAttestationRejected -> {
                append(
                    "Google App Check सुरक्षा जाँच ने सीधे (sideloaded) APK पर AI ऑटो-रीडर को रोका है (HTTP 403)। " +
                        "यह Google Play Store या AI Studio Preview पर चलता है। " +
                        "अभी इसी स्क्रीन में 'सीधे पुराना बिल लिखें' टैब से फोटो के साथ पूरा पुराना हिसाब और सामान सेव करें!"
                )
            }
            isRecaptchaNetwork -> {
                append("Google reCAPTCHA verify connect nahi ho paya (")
                append(recaptchaCode ?: "NETWORK_ERROR")
                append("). 10 sec Airplane Mode ON/OFF karein ya Wi-Fi try karein.")
            }
            else -> {
                append(core)
                if (probeSummary.isNotBlank()) {
                    append(" [")
                    append(probeSummary)
                    append("]")
                }
            }
        }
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
        val extra = if (cur is RecaptchaException) " (${cur.errorCode.name})" else ""
        val msg = cur.message?.trim().orEmpty()
        if (msg.isNotBlank()) {
            parts += "$simpleName$extra: $msg"
        } else {
            parts += "$simpleName$extra"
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
