package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.R
import com.example.model.AccessStatus
import com.example.model.SessionResolution
import com.example.model.StaffAccess
import com.example.model.SupplierAccess
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Manages Offline-First Firestore disk persistence, live network monitoring,
 * cached session recovery for cold offline launches, and 100% Automatic Cloud Backup
 * the instant internet becomes available (no manual backup button needed).
 */
object OfflineBackupManager {
    private const val TAG = "OfflineBackupManager"
    private const val PREFS_NAME = "truck_hisab_offline_backup_prefs"
    private const val KEY_OFFLINE_ONLY_MODE = "offline_only_mode"
    private const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"
    private const val KEY_SESSION_UID = "cached_session_uid"
    private const val KEY_SESSION_TYPE = "cached_session_type"
    private const val KEY_SESSION_OWNER_ID = "cached_session_owner_id"
    private const val KEY_SESSION_PAYLOAD = "cached_session_payload"

    private val autoSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var configuredDbId: String? = null

    @Volatile
    private var configuredDb: FirebaseFirestore? = null

    @Volatile
    private var appCtxRef: Context? = null

    @Volatile
    private var monitorInitialized: Boolean = false

    private val _isDeviceOnline = MutableStateFlow(true)
    val isDeviceOnline: StateFlow<Boolean> = _isDeviceOnline.asStateFlow()

    // Kept always false so Firestore always auto-syncs whenever internet turns on.
    private val _isOfflineOnlyMode = MutableStateFlow(false)
    val isOfflineOnlyMode: StateFlow<Boolean> = _isOfflineOnlyMode.asStateFlow()

    private val _isAutoSyncing = MutableStateFlow(false)
    val isAutoSyncing: StateFlow<Boolean> = _isAutoSyncing.asStateFlow()

    private val _lastBackupMillis = MutableStateFlow(0L)
    val lastBackupMillis: StateFlow<Long> = _lastBackupMillis.asStateFlow()

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appCtxRef = appCtx
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Always ensure auto-backup is active (clear any legacy manual offline-only lock)
        if (prefs.getBoolean(KEY_OFFLINE_ONLY_MODE, false)) {
            prefs.edit().putBoolean(KEY_OFFLINE_ONLY_MODE, false).apply()
        }
        _isOfflineOnlyMode.value = false
        _lastBackupMillis.value = prefs.getLong(KEY_LAST_BACKUP_MILLIS, 0L)
        _isDeviceOnline.value = checkCurrentConnectivity(appCtx)

        if (!monitorInitialized) {
            synchronized(this) {
                if (!monitorInitialized) {
                    registerNetworkMonitor(appCtx)
                    monitorInitialized = true
                }
            }
        }
    }

    /**
     * Returns the named FirebaseFirestore instance configured with unlimited persistent
     * local SQLite disk cache so all entries work offline and auto-backup when online.
     */
    fun getConfiguredFirestore(context: Context): FirebaseFirestore {
        val appCtx = context.applicationContext
        init(appCtx)
        val dbId = appCtx.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)

        if (configuredDbId != dbId) {
            synchronized(this) {
                if (configuredDbId != dbId) {
                    try {
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder()
                                    .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                                    .build()
                            )
                            .build()
                        db.firestoreSettings = settings
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "Firestore settings already initialized; continuing with existing cache.", e)
                    }
                    configuredDbId = dbId
                    configuredDb = db
                }
            }
            // Kick off an automatic silent sync if internet is already on
            triggerAutoBackupIfOnline()
        } else if (configuredDb == null) {
            configuredDb = db
        }
        return db
    }

    fun checkCurrentConnectivity(context: Context): Boolean {
        return try {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        } catch (_: Exception) {
            true
        }
    }

    private fun registerNetworkMonitor(appContext: Context) {
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        val wasOffline = !_isDeviceOnline.value
                        _isDeviceOnline.value = true
                        if (wasOffline || _lastBackupMillis.value == 0L) {
                            triggerAutoBackupIfOnline()
                        }
                    }

                    override fun onLost(network: Network) {
                        _isDeviceOnline.value = checkCurrentConnectivity(appContext)
                    }

                    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                        val onlineNow = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        val wasOffline = !_isDeviceOnline.value
                        _isDeviceOnline.value = onlineNow
                        if (onlineNow && wasOffline) {
                            triggerAutoBackupIfOnline()
                        }
                    }
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "NetworkCallback registration failed; falling back to on-demand check.", e)
        }
    }

    /**
     * Silently flushes all pending offline Firestore writes to the cloud whenever
     * internet is available — zero manual button press required.
     */
    fun triggerAutoBackupIfOnline() {
        val ctx = appCtxRef ?: return
        val db = configuredDb ?: return
        if (!checkCurrentConnectivity(ctx)) return
        if (_isAutoSyncing.value) return

        autoSyncScope.launch {
            if (_isAutoSyncing.value) return@launch
            _isAutoSyncing.value = true
            try {
                db.enableNetwork().await()
                withTimeout(25_000L) {
                    db.waitForPendingWrites().await()
                }
                recordSuccessfulBackup(ctx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto cloud backup will retry automatically when connection stabilizes.", e)
            } finally {
                _isAutoSyncing.value = false
            }
        }
    }

    fun recordSuccessfulBackup(context: Context, millis: Long = System.currentTimeMillis()) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKUP_MILLIS, millis)
            .apply()
        _lastBackupMillis.value = millis
    }

    fun formatBackupTime(millis: Long): String {
        if (millis <= 0L) return "ऑटो बैकअप तैयार"
        return try {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
        } catch (_: Exception) {
            "ऑटो बैकअप पूरा ✓"
        }
    }

    // --- OFFLINE SESSION CACHE (allows cold offline start without waiting for server) ---

    fun saveCachedSession(context: Context, uid: String, resolution: SessionResolution) {
        if (uid.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putString(KEY_SESSION_UID, uid)
        when (resolution) {
            is SessionResolution.OwnerReady -> {
                editor.putString(KEY_SESSION_TYPE, "OWNER_READY")
                    .putString(KEY_SESSION_OWNER_ID, resolution.ownerId)
                    .putString(KEY_SESSION_PAYLOAD, "")
            }
            is SessionResolution.StaffApproved -> {
                val s = resolution.access
                val json = JSONObject().apply {
                    put("id", s.id)
                    put("ownerId", s.ownerId)
                    put("firmName", s.firmName)
                    put("email", s.email)
                    put("staffName", s.staffName)
                    put("designation", s.designation)
                    put("status", s.status)
                    put("staffUid", s.staffUid)
                    put("salaryType", s.salaryType)
                    put("baseSalaryAmount", s.baseSalaryAmount)
                    put("commissionPercent", s.commissionPercent)
                    put("defaultRouteKharcha", s.defaultRouteKharcha)
                    put("salaryNote", s.salaryNote)
                }
                editor.putString(KEY_SESSION_TYPE, "STAFF_APPROVED")
                    .putString(KEY_SESSION_OWNER_ID, s.ownerId)
                    .putString(KEY_SESSION_PAYLOAD, json.toString())
            }
            is SessionResolution.SupplierApproved -> {
                val sup = resolution.access
                val json = JSONObject().apply {
                    put("id", sup.id)
                    put("ownerId", sup.ownerId)
                    put("firmName", sup.firmName)
                    put("email", sup.email)
                    put("supplierName", sup.supplierName)
                    put("category", sup.category)
                    put("routeLocation", sup.routeLocation)
                    put("distanceKm", sup.distanceKm)
                    put("tripDriverKharcha", sup.tripDriverKharcha)
                    put("salaryDriverKharcha", sup.salaryDriverKharcha)
                    put("ratePerTon", sup.ratePerTon)
                    put("status", sup.status)
                    put("supplierUid", sup.supplierUid)
                }
                editor.putString(KEY_SESSION_TYPE, "SUPPLIER_APPROVED")
                    .putString(KEY_SESSION_OWNER_ID, sup.ownerId)
                    .putString(KEY_SESSION_PAYLOAD, json.toString())
            }
            else -> return
        }
        editor.apply()
    }

    fun getCachedSession(context: Context, uid: String): SessionResolution? {
        if (uid.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedUid = prefs.getString(KEY_SESSION_UID, null) ?: return null
        if (savedUid != uid) return null
        val type = prefs.getString(KEY_SESSION_TYPE, null) ?: return null
        val ownerId = prefs.getString(KEY_SESSION_OWNER_ID, "").orEmpty()
        val payload = prefs.getString(KEY_SESSION_PAYLOAD, "").orEmpty()
        return try {
            when (type) {
                "OWNER_READY" -> if (ownerId.isNotBlank()) SessionResolution.OwnerReady(ownerId) else null
                "STAFF_APPROVED" -> {
                    if (payload.isBlank()) return null
                    val j = JSONObject(payload)
                    SessionResolution.StaffApproved(
                        StaffAccess(
                            id = j.optString("id"),
                            ownerId = j.optString("ownerId", ownerId),
                            firmName = j.optString("firmName"),
                            email = j.optString("email"),
                            staffName = j.optString("staffName"),
                            designation = j.optString("designation"),
                            status = j.optString("status", AccessStatus.APPROVED),
                            staffUid = j.optString("staffUid", uid),
                            salaryType = j.optString("salaryType"),
                            baseSalaryAmount = j.optDouble("baseSalaryAmount", 0.0),
                            commissionPercent = j.optDouble("commissionPercent", 0.0),
                            defaultRouteKharcha = j.optDouble("defaultRouteKharcha", 0.0),
                            salaryNote = j.optString("salaryNote")
                        )
                    )
                }
                "SUPPLIER_APPROVED" -> {
                    if (payload.isBlank()) return null
                    val j = JSONObject(payload)
                    SessionResolution.SupplierApproved(
                        SupplierAccess(
                            id = j.optString("id"),
                            ownerId = j.optString("ownerId", ownerId),
                            firmName = j.optString("firmName"),
                            email = j.optString("email"),
                            supplierName = j.optString("supplierName"),
                            category = j.optString("category"),
                            routeLocation = j.optString("routeLocation"),
                            distanceKm = j.optDouble("distanceKm", 0.0),
                            tripDriverKharcha = j.optDouble("tripDriverKharcha", 0.0),
                            salaryDriverKharcha = j.optDouble("salaryDriverKharcha", 0.0),
                            ratePerTon = j.optDouble("ratePerTon", 0.0),
                            status = j.optString("status", AccessStatus.APPROVED),
                            supplierUid = j.optString("supplierUid", uid)
                        )
                    )
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun clearCachedSession(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SESSION_UID)
            .remove(KEY_SESSION_TYPE)
            .remove(KEY_SESSION_OWNER_ID)
            .remove(KEY_SESSION_PAYLOAD)
            .apply()
    }
}

/**
 * Offline-safe Firestore write awaiter:
 * - When offline, Firestore immediately persists the write into its durable SQLite cache
 *   and fires all local snapshot listeners; when internet returns, Firestore + OfflineBackupManager
 *   automatically backs it up to the cloud without any button tap.
 * - When online, waits briefly (up to 2.5s) to catch immediate server/rule rejections.
 */
suspend fun Task<Void>.awaitOfflineSafe(
    isOnline: Boolean = OfflineBackupManager.isDeviceOnline.value
) {
    if (!isOnline) {
        delay(50)
        if (this.isComplete && !this.isSuccessful) {
            throw (this.exception ?: IllegalStateException("Local save failed"))
        }
        return
    }
    try {
        withTimeout(2_500L) {
            this@awaitOfflineSafe.await()
        }
    } catch (_: TimeoutCancellationException) {
        // Safely queued in Firestore persistent local disk cache for automatic cloud backup
    }
}

/**
 * Offline-first DocumentReference getter: prefers local cache when offline,
 * and falls back gracefully to local cache if server is slow or unreachable.
 */
suspend fun DocumentReference.getOfflineFirst(
    isOnline: Boolean = OfflineBackupManager.isDeviceOnline.value
): DocumentSnapshot {
    if (!isOnline) {
        return try {
            this.get(Source.CACHE).await()
        } catch (_: Exception) {
            this.get(Source.DEFAULT).await()
        }
    }
    return try {
        withTimeout(4_000L) {
            this@getOfflineFirst.get(Source.DEFAULT).await()
        }
    } catch (e: Exception) {
        if (e is CancellationException && e !is TimeoutCancellationException) throw e
        try {
            this.get(Source.CACHE).await()
        } catch (_: Exception) {
            throw e
        }
    }
}

/**
 * Offline-first Query getter: prefers local cache when offline,
 * and falls back gracefully to local cache if server is slow or unreachable.
 */
suspend fun Query.getOfflineFirst(
    isOnline: Boolean = OfflineBackupManager.isDeviceOnline.value
): QuerySnapshot {
    if (!isOnline) {
        return try {
            this.get(Source.CACHE).await()
        } catch (_: Exception) {
            this.get(Source.DEFAULT).await()
        }
    }
    return try {
        withTimeout(4_000L) {
            this@getOfflineFirst.get(Source.DEFAULT).await()
        }
    } catch (e: Exception) {
        if (e is CancellationException && e !is TimeoutCancellationException) throw e
        try {
            this.get(Source.CACHE).await()
        } catch (_: Exception) {
            throw e
        }
    }
}
