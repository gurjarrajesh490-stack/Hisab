package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccessStatus
import com.example.model.ApprovalStatus
import com.example.model.BhadaBillingModes
import com.example.model.BhadaEntry
import com.example.model.CashHandover
import com.example.model.CollectionTypes
import com.example.model.DefaultExpenseItems
import com.example.model.FleetWorkspace
import com.example.model.HandoverModes
import com.example.model.OwnerWithdrawal
import com.example.model.PartnerRecord
import com.example.model.SalaryTypes
import com.example.model.SessionResolution
import com.example.model.StaffAccess
import com.example.model.StaffDesignations
import com.example.model.SupplierAccess
import com.example.model.SupplierCategories
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.SupplierEntryTypes
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.model.UserRoles
import com.example.model.WithdrawalCategories
import com.example.model.WithdrawalModes
import com.example.util.OfflineBackupManager
import com.example.util.awaitOfflineSafe
import com.example.util.getOfflineFirst
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

data class InitialStaffDraft(
    val email: String,
    val name: String,
    val designation: String,
    val autoApprove: Boolean = true,
    val salaryType: String = SalaryTypes.MONTHLY,
    val baseSalaryAmount: Double = 0.0,
    val commissionPercent: Double = 0.0,
    val defaultRouteKharcha: Double = 0.0,
    val salaryNote: String = ""
)

data class InitialPartnerDraft(
    val name: String,
    val sharePercent: Double,
    val investmentAmount: Double,
    val linkedTruckNumber: String
)

class TruckHisabRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = OfflineBackupManager.getConfiguredFirestore(context.applicationContext),
        auth = Firebase.auth,
        appContext = context.applicationContext
    )

    private val pendingWriteSources = MutableStateFlow<Set<String>>(emptySet())
    private val _hasPendingBackupWrites = MutableStateFlow(false)
    val hasPendingBackupWrites: StateFlow<Boolean> = _hasPendingBackupWrites.asStateFlow()

    private fun trackPendingWrites(sourceKey: String, hasPending: Boolean) {
        val current = pendingWriteSources.value
        val updated = if (hasPending) current + sourceKey else current - sourceKey
        if (updated != current) {
            val wasPending = current.isNotEmpty()
            pendingWriteSources.value = updated
            val nowPending = updated.isNotEmpty()
            _hasPendingBackupWrites.value = nowPending
            if (wasPending && !nowPending && OfflineBackupManager.isDeviceOnline.value) {
                appContext?.let { OfflineBackupManager.recordSuccessfulBackup(it) }
            }
        }
    }

    fun clearOfflineSessionCache() {
        appContext?.let { OfflineBackupManager.clearCachedSession(it) }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please login with Google first.")
    }

    private fun requireVerifiedEmail(): String {
        return auth.currentUser?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Verified email ID required.")
    }

    // --- ROLE & SESSION RESOLUTION ---

    suspend fun resolveUserSession(preferredRole: String? = null): Result<SessionResolution> {
        var currentPath = "fleets"
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cachedSession = appContext?.let { OfflineBackupManager.getCachedSession(it, uid) }
        val online = appContext?.let { OfflineBackupManager.checkCurrentConnectivity(it) }
            ?: OfflineBackupManager.isDeviceOnline.value

        // If phone has no internet and we already have a cached session, launch straight into
        // the offline workspace with zero network blocking.
        if (preferredRole == null && cachedSession != null && !online) {
            return Result.success(cachedSession)
        }

        return try {
            val email = auth.currentUser?.email?.trim()?.lowercase().orEmpty()

            if (preferredRole == UserRoles.STAFF) {
                return resolveStaffOnly(uid, email).also { res ->
                    res.getOrNull()?.let { s -> appContext?.let { OfflineBackupManager.saveCachedSession(it, uid, s) } }
                }
            }
            if (preferredRole == UserRoles.SUPPLIER) {
                return resolveSupplierOnly(uid, email).also { res ->
                    res.getOrNull()?.let { s -> appContext?.let { OfflineBackupManager.saveCachedSession(it, uid, s) } }
                }
            }

            // 1. Check if this user is already an Owner (offline-first with cache fallback)
            val fleetRef = db.collection("fleets").document(uid)
            currentPath = fleetRef.path
            val fleetSnap = fleetRef.getOfflineFirst(isOnline = online)
            if (fleetSnap.exists()) {
                val workspace = fleetSnap.toObject(
                    FleetWorkspace::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                return if (workspace != null && workspace.setupCompleted) {
                    val ready = SessionResolution.OwnerReady(uid)
                    appContext?.let { OfflineBackupManager.saveCachedSession(it, uid, ready) }
                    Result.success(ready)
                } else {
                    Result.success(SessionResolution.OwnerOnboarding)
                }
            }

            if (preferredRole == UserRoles.OWNER) {
                return Result.success(SessionResolution.OwnerOnboarding)
            }

            // 2. Check if this email has been registered as Staff by any Truck Owner
            if (email.isNotBlank()) {
                currentPath = "staff_access"
                val staffDocs = db.collection("staff_access")
                    .whereEqualTo("email", email)
                    .getOfflineFirst(isOnline = online)
                    .toObjects(StaffAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

                val preferred = staffDocs.firstOrNull { it.status == AccessStatus.APPROVED }
                    ?: staffDocs.firstOrNull { it.status == AccessStatus.PENDING }
                    ?: staffDocs.firstOrNull()

                if (preferred != null) {
                    return resolveStaffRecord(uid, preferred).also { res ->
                        res.getOrNull()?.let { s -> appContext?.let { OfflineBackupManager.saveCachedSession(it, uid, s) } }
                    }
                }

                // 3. Check if this email has been registered as Supplier by any Truck Owner
                currentPath = "supplier_access"
                val supplierDocs = db.collection("supplier_access")
                    .whereEqualTo("email", email)
                    .getOfflineFirst(isOnline = online)
                    .toObjects(SupplierAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

                val preferredSup = supplierDocs.firstOrNull { it.status == AccessStatus.APPROVED }
                    ?: supplierDocs.firstOrNull { it.status == AccessStatus.PENDING }
                    ?: supplierDocs.firstOrNull()

                if (preferredSup != null) {
                    return resolveSupplierRecord(uid, preferredSup).also { res ->
                        res.getOrNull()?.let { s -> appContext?.let { OfflineBackupManager.saveCachedSession(it, uid, s) } }
                    }
                }
            }

            // 4. First-time login email (not added by any Owner as Staff/Supplier) automatically becomes Owner
            Result.success(SessionResolution.OwnerOnboarding)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cachedSession != null) {
                return Result.success(cachedSession)
            }
            handleFirestoreError(e, OperationType.GET, currentPath)
            Result.failure(e)
        }
    }

    private suspend fun resolveStaffOnly(uid: String, email: String): Result<SessionResolution> {
        val path = "staff_access"
        return try {
            if (email.isBlank()) {
                return Result.success(SessionResolution.StaffNotAdded(""))
            }
            val staffDocs = db.collection("staff_access")
                .whereEqualTo("email", email)
                .getOfflineFirst()
                .toObjects(StaffAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val preferred = staffDocs.firstOrNull { it.status == AccessStatus.APPROVED }
                ?: staffDocs.firstOrNull { it.status == AccessStatus.PENDING }
                ?: staffDocs.firstOrNull()
                ?: return Result.success(SessionResolution.StaffNotAdded(email))

            resolveStaffRecord(uid, preferred)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private suspend fun resolveSupplierOnly(uid: String, email: String): Result<SessionResolution> {
        val path = "supplier_access"
        return try {
            if (email.isBlank()) {
                return Result.success(SessionResolution.SupplierNotAdded(""))
            }
            val supplierDocs = db.collection("supplier_access")
                .whereEqualTo("email", email)
                .getOfflineFirst()
                .toObjects(SupplierAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val preferred = supplierDocs.firstOrNull { it.status == AccessStatus.APPROVED }
                ?: supplierDocs.firstOrNull { it.status == AccessStatus.PENDING }
                ?: supplierDocs.firstOrNull()
                ?: return Result.success(SessionResolution.SupplierNotAdded(email))

            resolveSupplierRecord(uid, preferred)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private suspend fun resolveStaffRecord(uid: String, record: StaffAccess): Result<SessionResolution> {
        return when (record.status) {
            AccessStatus.APPROVED -> {
                if (record.staffUid != uid && record.id.isNotBlank()) {
                    try {
                        db.collection("staff_access").document(record.id).update(
                            mapOf(
                                "staffUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitOfflineSafe()
                    } catch (_: Exception) {
                        // Non-blocking bind attempt
                    }
                }
                Result.success(SessionResolution.StaffApproved(record.copy(staffUid = uid)))
            }
            AccessStatus.PENDING -> Result.success(SessionResolution.StaffPending(record))
            else -> Result.success(SessionResolution.StaffDenied(record))
        }
    }

    private suspend fun resolveSupplierRecord(uid: String, record: SupplierAccess): Result<SessionResolution> {
        return when (record.status) {
            AccessStatus.APPROVED -> {
                if (record.supplierUid != uid && record.id.isNotBlank()) {
                    try {
                        db.collection("supplier_access").document(record.id).update(
                            mapOf(
                                "supplierUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitOfflineSafe()
                    } catch (_: Exception) {
                        // Non-blocking bind attempt
                    }
                }
                Result.success(SessionResolution.SupplierApproved(record.copy(supplierUid = uid)))
            }
            AccessStatus.PENDING -> Result.success(SessionResolution.SupplierPending(record))
            else -> Result.success(SessionResolution.SupplierDenied(record))
        }
    }

    // --- ONE-TIME OWNER SETUP ---

    suspend fun completeOwnerSetup(
        ownerName: String,
        ownerEmail: String,
        firmName: String,
        truckNumbers: List<String>,
        expenseItems: List<String>,
        initialStaff: List<InitialStaffDraft>,
        initialPartners: List<InitialPartnerDraft>
    ): Result<Unit> {
        var path = "fleets"
        return try {
            val uid = requireUserId()
            val cleanFirm = firmName.trim().take(80)
            val cleanOwnerName = ownerName.trim().ifBlank { "Owner" }.take(60)
            val cleanOwnerEmail = ownerEmail.trim().lowercase().take(120)
            require(cleanFirm.isNotBlank()) { "Transport / Firm Name zaroori hai" }

            val cleanTrucks = truckNumbers
                .map { it.trim().uppercase().take(30) }
                .filter { it.length >= 3 }
                .distinct()
            require(cleanTrucks.isNotEmpty()) { "Kam se kam 1 Truck Number (e.g. RJ32GE9192) daalein" }

            val cleanItems = expenseItems
                .map { it.trim().take(60) }
                .filter { it.isNotBlank() }
                .distinct()
                .ifEmpty { DefaultExpenseItems.INITIAL }
                .take(40)

            val cleanStaff = initialStaff
                .map {
                    it.copy(
                        email = it.email.trim().lowercase().take(120),
                        name = it.name.trim().ifBlank { it.email.substringBefore("@") }.take(60)
                    )
                }
                .filter { it.email.contains("@") && it.email.length >= 5 }
                .distinctBy { it.email }
                .take(25)

            val approvedEmails = cleanStaff
                .filter { it.autoApprove }
                .map { it.email }
                .take(30)

            val fleetRef = db.collection("fleets").document(uid)
            path = fleetRef.path
            val batch = db.batch()

            batch.set(
                fleetRef,
                mapOf(
                    "ownerId" to uid,
                    "ownerEmail" to cleanOwnerEmail,
                    "ownerName" to cleanOwnerName,
                    "firmName" to cleanFirm,
                    "expenseItems" to cleanItems,
                    "approvedStaffEmails" to approvedEmails,
                    "approvedSupplierEmails" to emptyList<String>(),
                    "supplierRoutes" to emptyList<Map<String, Any>>(),
                    "setupCompleted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val truckNumberToId = mutableMapOf<String, String>()
            cleanTrucks.forEach { number ->
                val truckRef = fleetRef.collection("trucks").document()
                truckNumberToId[number] = truckRef.id
                batch.set(
                    truckRef,
                    mapOf(
                        "ownerId" to uid,
                        "truckNumber" to number,
                        "modelName" to "",
                        "driverName" to "",
                        "approvedStaffEmails" to approvedEmails,
                        "approvedSupplierEmails" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            cleanStaff.forEach { st ->
                val staffRef = db.collection("staff_access").document()
                batch.set(
                    staffRef,
                    mapOf(
                        "ownerId" to uid,
                        "firmName" to cleanFirm,
                        "email" to st.email,
                        "staffName" to st.name,
                        "designation" to (st.designation.takeIf { it in StaffDesignations.ALL } ?: StaffDesignations.DRIVER),
                        "salaryType" to (st.salaryType.takeIf { it in SalaryTypes.ALL } ?: SalaryTypes.MONTHLY),
                        "baseSalaryAmount" to st.baseSalaryAmount.coerceIn(0.0, 1000000000.0),
                        "commissionPercent" to st.commissionPercent.coerceIn(0.0, 100.0),
                        "defaultRouteKharcha" to st.defaultRouteKharcha.coerceIn(0.0, 100000000.0),
                        "salaryNote" to st.salaryNote.trim().take(240),
                        "status" to if (st.autoApprove) AccessStatus.APPROVED else AccessStatus.PENDING,
                        "statusNote" to "",
                        "staffUid" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            initialPartners.filter { it.name.isNotBlank() }.take(15).forEach { p ->
                val partnerRef = fleetRef.collection("partners").document()
                val linkedId = truckNumberToId[p.linkedTruckNumber] ?: ""
                val linkedLabel = if (linkedId.isNotBlank()) p.linkedTruckNumber else "Overall Fleet"
                batch.set(
                    partnerRef,
                    mapOf(
                        "ownerId" to uid,
                        "partnerName" to p.name.trim().take(60),
                        "contactInfo" to "",
                        "linkedTruckId" to linkedId,
                        "linkedTruckNumber" to linkedLabel,
                        "sharePercent" to p.sharePercent.coerceIn(0.0, 100.0),
                        "investmentAmount" to p.investmentAmount.coerceAtLeast(0.0),
                        "notes" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- REALTIME OBSERVERS (OWNER & APPROVED STAFF) ---

    fun observeFleet(ownerId: String): Flow<FleetWorkspace?> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId"
        emitAll(
            db.collection("fleets").document(ownerId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("fleet", snap.metadata.hasPendingWrites())
                    snap.toObject(FleetWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeTrucks(ownerId: String, role: String, userEmail: String): Flow<List<Truck>> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId/trucks"
        val base = db.collection("fleets").document(ownerId).collection("trucks")
        val query = when (role) {
            UserRoles.OWNER -> base
            UserRoles.SUPPLIER -> base.whereArrayContains("approvedSupplierEmails", userEmail.lowercase())
            else -> base.whereArrayContains("approvedStaffEmails", userEmail.lowercase())
        }
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("trucks", snap.metadata.hasPendingWrites())
                    snap.toObjects(Truck::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeOwnerSupplierList(ownerId: String): Flow<List<SupplierAccess>> = flow {
        val uid = requireUserId()
        val path = "supplier_access"
        emitAll(
            db.collection("supplier_access")
                .whereEqualTo("ownerId", ownerId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("supplier_access", snap.metadata.hasPendingWrites())
                    snap.toObjects(SupplierAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSupplierEntries(ownerId: String, isOwner: Boolean, supplierEmail: String): Flow<List<SupplierEntry>> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId/supplier_entries"
        val base = db.collection("fleets").document(ownerId).collection("supplier_entries")
        val query = if (isOwner) base else base.whereEqualTo("supplierEmail", supplierEmail.lowercase())
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("supplier_entries", snap.metadata.hasPendingWrites())
                    snap.toObjects(SupplierEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<SupplierEntry> { it.dateIso }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: it.dateMillis }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeExpenses(ownerId: String, isOwner: Boolean, staffEmail: String): Flow<List<TruckExpense>> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId/expenses"
        val base = db.collection("fleets").document(ownerId).collection("expenses")
        val query = if (isOwner) base else base.whereArrayContains("approvedStaffEmails", staffEmail.lowercase())
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("expenses", snap.metadata.hasPendingWrites())
                    snap.toObjects(TruckExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<TruckExpense> { it.dateIso }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: it.dateMillis }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeBhadaEntries(ownerId: String, isOwner: Boolean, staffEmail: String): Flow<List<BhadaEntry>> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId/bhada_entries"
        val base = db.collection("fleets").document(ownerId).collection("bhada_entries")
        val query = if (isOwner) base else base.whereArrayContains("approvedStaffEmails", staffEmail.lowercase())
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("bhada_entries", snap.metadata.hasPendingWrites())
                    snap.toObjects(BhadaEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<BhadaEntry> { it.dateIso }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: it.dateMillis }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSupplierBhadaEntries(ownerId: String, supplierEmail: String): Flow<List<BhadaEntry>> = flow {
        val uid = requireUserId()
        val cleanEmail = supplierEmail.trim().lowercase()
        if (cleanEmail.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "fleets/$ownerId/bhada_entries"
        val query = db.collection("fleets")
            .document(ownerId)
            .collection("bhada_entries")
            .whereEqualTo("supplierEmail", cleanEmail)
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("supplier_bhada", snap.metadata.hasPendingWrites())
                    snap.toObjects(BhadaEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<BhadaEntry> { it.dateIso }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: it.dateMillis }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCashHandovers(ownerId: String, isOwner: Boolean, staffEmail: String): Flow<List<CashHandover>> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId/cash_handovers"
        val base = db.collection("fleets").document(ownerId).collection("cash_handovers")
        val query = if (isOwner) base else base.whereArrayContains("approvedStaffEmails", staffEmail.lowercase())
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("cash_handovers", snap.metadata.hasPendingWrites())
                    snap.toObjects(CashHandover::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<CashHandover> { it.dateIso }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: it.dateMillis }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeOwnerStaffList(ownerId: String): Flow<List<StaffAccess>> = flow {
        val uid = requireUserId()
        val path = "staff_access"
        emitAll(
            db.collection("staff_access")
                .whereEqualTo("ownerId", ownerId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("staff_access", snap.metadata.hasPendingWrites())
                    snap.toObjects(StaffAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeStaffAccessDoc(staffDocId: String): Flow<StaffAccess?> = flow {
        val uid = requireUserId()
        if (staffDocId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "staff_access/$staffDocId"
        emitAll(
            db.collection("staff_access").document(staffDocId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    snap.toObject(StaffAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observePartners(ownerId: String): Flow<List<PartnerRecord>> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId/partners"
        emitAll(
            db.collection("fleets").document(ownerId).collection("partners")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("partners", snap.metadata.hasPendingWrites())
                    snap.toObjects(PartnerRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeOwnerWithdrawals(ownerId: String): Flow<List<OwnerWithdrawal>> = flow {
        val uid = requireUserId()
        val path = "fleets/$ownerId/owner_withdrawals"
        emitAll(
            db.collection("fleets").document(ownerId).collection("owner_withdrawals")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    trackPendingWrites("owner_withdrawals", snap.metadata.hasPendingWrites())
                    snap.toObjects(OwnerWithdrawal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<OwnerWithdrawal> { it.dateIso }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: it.dateMillis }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- OWNER: STAFF EMAIL APPROVAL MANAGEMENT ---

    suspend fun addStaffMember(
        workspace: FleetWorkspace,
        email: String,
        staffName: String,
        designation: String,
        salaryType: String = SalaryTypes.MONTHLY,
        baseSalaryAmount: Double = 0.0,
        commissionPercent: Double = 0.0,
        fixedTripCommission: Double = 0.0,
        dailyFoodAllowance: Double = 0.0,
        defaultRouteKharcha: Double = 0.0,
        salaryNote: String = "",
        initialStatus: String,
        trucks: List<Truck>,
        expenses: List<TruckExpense>,
        bhadaEntries: List<BhadaEntry>,
        handovers: List<CashHandover>
    ): Result<Unit> {
        val path = "staff_access"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can add staff" }
            val cleanEmail = email.trim().lowercase().take(120)
            val cleanName = staffName.trim().take(60)
            if (cleanEmail.isNotBlank()) {
                require(cleanEmail.contains("@") && cleanEmail.length >= 5) { "सही Gmail ID डालें या खाली छोड़ दें" }
            }
            require(cleanName.isNotBlank()) { "स्टाफ / ड्राइवर का नाम डालें" }
            val cleanSalaryType = salaryType.takeIf { it in SalaryTypes.ALL } ?: SalaryTypes.MONTHLY
            val cleanBaseSalary = baseSalaryAmount.coerceIn(0.0, 1000000000.0)
            val cleanCommission = commissionPercent.coerceIn(0.0, 100.0)
            val cleanFixedTripCommission = fixedTripCommission.coerceIn(0.0, 100000000.0)
            val cleanDailyFoodAllowance = dailyFoodAllowance.coerceIn(0.0, 100000000.0)
            val cleanRouteKharcha = defaultRouteKharcha.coerceIn(0.0, 100000000.0)
            val effectiveStatus = if (cleanEmail.isBlank()) AccessStatus.APPROVED else initialStatus

            val docRef = db.collection("staff_access").document()
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "firmName" to workspace.firmName.ifBlank { "My Transport" },
                    "email" to cleanEmail,
                    "staffName" to cleanName,
                    "designation" to (designation.takeIf { it in StaffDesignations.ALL } ?: StaffDesignations.DRIVER),
                    "salaryType" to cleanSalaryType,
                    "baseSalaryAmount" to cleanBaseSalary,
                    "commissionPercent" to cleanCommission,
                    "fixedTripCommission" to cleanFixedTripCommission,
                    "dailyFoodAllowance" to cleanDailyFoodAllowance,
                    "defaultRouteKharcha" to cleanRouteKharcha,
                    "salaryNote" to salaryNote.trim().take(240),
                    "status" to effectiveStatus,
                    "statusNote" to "",
                    "staffUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            if (cleanEmail.isNotBlank() && effectiveStatus == AccessStatus.APPROVED) {
                val nextApproved = (workspace.approvedStaffEmails + cleanEmail)
                    .map { it.trim().lowercase() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(30)
                syncApprovedStaffEmailsAcrossFleet(uid, nextApproved, trucks, expenses, bhadaEntries, handovers)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStaffSalaryAndProfile(
        workspace: FleetWorkspace,
        staff: StaffAccess,
        staffName: String,
        designation: String,
        salaryType: String,
        baseSalaryAmount: Double,
        commissionPercent: Double,
        fixedTripCommission: Double = 0.0,
        dailyFoodAllowance: Double = 0.0,
        defaultRouteKharcha: Double = 0.0,
        salaryNote: String
    ): Result<Unit> {
        val path = "staff_access/${staff.id}"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can edit staff salary" }
            val cleanName = staffName.trim().take(60)
            require(cleanName.isNotBlank()) { "स्टाफ / ड्राइवर का नाम ज़रूरी है" }
            val cleanSalaryType = salaryType.takeIf { it in SalaryTypes.ALL } ?: SalaryTypes.MONTHLY
            val cleanBaseSalary = baseSalaryAmount.coerceIn(0.0, 1000000000.0)
            val cleanCommission = commissionPercent.coerceIn(0.0, 100.0)
            val cleanFixedTripCommission = fixedTripCommission.coerceIn(0.0, 100000000.0)
            val cleanDailyFoodAllowance = dailyFoodAllowance.coerceIn(0.0, 100000000.0)
            val cleanRouteKharcha = defaultRouteKharcha.coerceIn(0.0, 100000000.0)

            db.collection("staff_access").document(staff.id).update(
                mapOf(
                    "staffName" to cleanName,
                    "designation" to (designation.takeIf { it in StaffDesignations.ALL } ?: StaffDesignations.DRIVER),
                    "salaryType" to cleanSalaryType,
                    "baseSalaryAmount" to cleanBaseSalary,
                    "commissionPercent" to cleanCommission,
                    "fixedTripCommission" to cleanFixedTripCommission,
                    "dailyFoodAllowance" to cleanDailyFoodAllowance,
                    "defaultRouteKharcha" to cleanRouteKharcha,
                    "salaryNote" to salaryNote.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStaffAccessStatus(
        workspace: FleetWorkspace,
        staff: StaffAccess,
        newStatus: String,
        statusNote: String,
        allStaff: List<StaffAccess>,
        trucks: List<Truck>,
        expenses: List<TruckExpense>,
        bhadaEntries: List<BhadaEntry>,
        handovers: List<CashHandover>
    ): Result<Unit> {
        val path = "staff_access/${staff.id}"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can update staff access" }

            db.collection("staff_access").document(staff.id).update(
                mapOf(
                    "status" to newStatus,
                    "statusNote" to statusNote.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            val nextApproved = allStaff
                .map { if (it.id == staff.id) it.copy(status = newStatus) else it }
                .filter { it.status == AccessStatus.APPROVED && it.email.isNotBlank() }
                .map { it.email.trim().lowercase() }
                .distinct()
                .take(30)

            syncApprovedStaffEmailsAcrossFleet(uid, nextApproved, trucks, expenses, bhadaEntries, handovers)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncApprovedStaffEmailsAcrossFleet(
        ownerId: String,
        approvedEmails: List<String>,
        trucks: List<Truck>,
        expenses: List<TruckExpense>,
        bhadaEntries: List<BhadaEntry>,
        handovers: List<CashHandover>
    ) {
        val fleetRef = db.collection("fleets").document(ownerId)
        fleetRef.update(
            mapOf(
                "approvedStaffEmails" to approvedEmails,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).awaitOfflineSafe()

        val targetSet = approvedEmails.toSet()
        val refsToUpdate = mutableListOf<DocumentReference>()
        trucks.filter { it.approvedStaffEmails.toSet() != targetSet }.forEach {
            refsToUpdate.add(fleetRef.collection("trucks").document(it.id))
        }
        expenses.filter { it.approvedStaffEmails.toSet() != targetSet }.forEach {
            refsToUpdate.add(fleetRef.collection("expenses").document(it.id))
        }
        bhadaEntries.filter { it.approvedStaffEmails.toSet() != targetSet }.forEach {
            refsToUpdate.add(fleetRef.collection("bhada_entries").document(it.id))
        }
        handovers.filter { it.approvedStaffEmails.toSet() != targetSet }.forEach {
            refsToUpdate.add(fleetRef.collection("cash_handovers").document(it.id))
        }

        refsToUpdate.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref ->
                batch.update(
                    ref,
                    mapOf(
                        "approvedStaffEmails" to approvedEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitOfflineSafe()
        }
    }

    // --- OWNER: FLEET, TRUCKS & PERMANENT EXPENSE ITEMS ---

    suspend fun upgradeLegacyExpenseItemsIfNeeded(workspace: FleetWorkspace): Result<Unit> {
        val path = "fleets/${workspace.ownerId}"
        return try {
            val uid = requireUserId()
            if (uid != workspace.ownerId) return Result.success(Unit)
            if (!DefaultExpenseItems.needsLegacyUpgrade(workspace.expenseItems)) {
                return Result.success(Unit)
            }
            val upgraded = DefaultExpenseItems.upgradeLegacyItems(workspace.expenseItems)
            db.collection("fleets").document(uid).update(
                mapOf(
                    "expenseItems" to upgraded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCustomExpenseItem(workspace: FleetWorkspace, newItemName: String): Result<Unit> {
        val path = "fleets/${workspace.ownerId}"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can add permanent expense names" }
            val clean = newItemName.trim().take(60)
            require(clean.isNotBlank()) { "Expense name khali nahi ho sakta" }
            val baseItems = DefaultExpenseItems.upgradeLegacyItems(workspace.expenseItems)
            if (baseItems.any { it.equals(clean, ignoreCase = true) }) {
                return Result.failure(IllegalArgumentException("\"$clean\" pehle se list mein hai"))
            }
            val updated = (baseItems + clean).take(40)
            db.collection("fleets").document(uid).update(
                mapOf(
                    "expenseItems" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTruck(
        workspace: FleetWorkspace,
        truckNumber: String,
        modelName: String,
        driverName: String,
        openingCapital: Double = 0.0
    ): Result<Unit> {
        val path = "fleets/${workspace.ownerId}/trucks"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can add trucks" }
            val cleanNumber = truckNumber.trim().uppercase().take(30)
            require(cleanNumber.length >= 3) { "Valid Truck Number daalein (e.g. RJ32GE9192)" }
            val safeCapital = openingCapital.coerceAtLeast(0.0).coerceAtMost(1000000000.0)

            db.collection("fleets").document(uid).collection("trucks").document().set(
                mapOf(
                    "ownerId" to uid,
                    "truckNumber" to cleanNumber,
                    "modelName" to modelName.trim().take(60),
                    "driverName" to driverName.trim().take(60),
                    "openingCapital" to safeCapital,
                    "approvedStaffEmails" to workspace.approvedStaffEmails,
                    "approvedSupplierEmails" to workspace.approvedSupplierEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTruck(
        ownerId: String,
        truckId: String,
        truckNumber: String,
        modelName: String,
        driverName: String,
        openingCapital: Double = 0.0
    ): Result<Unit> {
        val path = "fleets/$ownerId/trucks/$truckId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can edit trucks" }
            val cleanNumber = truckNumber.trim().uppercase().take(30)
            require(cleanNumber.length >= 3) { "Valid Truck Number daalein" }
            val safeCapital = openingCapital.coerceAtLeast(0.0).coerceAtMost(1000000000.0)

            db.collection("fleets").document(ownerId).collection("trucks").document(truckId).update(
                mapOf(
                    "truckNumber" to cleanNumber,
                    "modelName" to modelName.trim().take(60),
                    "driverName" to driverName.trim().take(60),
                    "openingCapital" to safeCapital,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EXPENSES: SUBMIT (OWNER / STAFF), APPROVE / REJECT (OWNER), RESUBMIT (STAFF) ---

    suspend fun submitExpense(
        workspace: FleetWorkspace,
        truck: Truck,
        expenseName: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        note: String,
        parchiPhotoBase64: String,
        isOwner: Boolean,
        submitterName: String,
        meterPhotoBase64: String = "",
        odometerKm: Double = 0.0,
        dieselLiters: Double = 0.0,
        liveCameraCapture: Boolean = false,
        captureTimeText: String = "",
        captureLocation: String = ""
    ): Result<Unit> {
        val path = "fleets/${workspace.ownerId}/expenses"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val cleanExpenseName = expenseName.trim().take(60)
            require(cleanExpenseName.isNotBlank()) { "Expense name zaroori hai" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            require(dateIso.length == 10 && dateMillis > 0L) { "Valid date select karein" }
            require(parchiPhotoBase64.length <= 200000) { "Parchi photo size limit se zyada hai" }
            require(meterPhotoBase64.length <= 200000) { "Meter photo size limit se zyada hai" }

            val status = if (isOwner) ApprovalStatus.APPROVED else ApprovalStatus.PENDING
            val role = if (isOwner) UserRoles.OWNER else UserRoles.STAFF
            val approvedList = if (isOwner) {
                workspace.approvedStaffEmails
            } else {
                (workspace.approvedStaffEmails + email).distinct().take(30)
            }

            db.collection("fleets").document(workspace.ownerId).collection("expenses").document().set(
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "truckId" to truck.id,
                    "truckNumber" to truck.truckNumber.trim().let { if (it.length < 3) it.padEnd(3, '-') else it }.take(30),
                    "expenseName" to cleanExpenseName,
                    "amount" to amount,
                    "approvedAmount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "note" to note.trim().take(500),
                    "parchiPhotoBase64" to parchiPhotoBase64,
                    "meterPhotoBase64" to meterPhotoBase64,
                    "odometerKm" to odometerKm.coerceIn(0.0, 100000000.0),
                    "dieselLiters" to dieselLiters.coerceIn(0.0, 1000000.0),
                    "liveCameraCapture" to liveCameraCapture,
                    "captureTimeText" to captureTimeText.trim().take(80),
                    "captureLocation" to captureLocation.trim().take(220),
                    "submittedByUid" to uid,
                    "submittedByEmail" to email,
                    "submittedByName" to submitterName.trim().ifBlank { "User" }.take(60),
                    "submittedByRole" to role,
                    "status" to status,
                    "rejectionReason" to "",
                    "reviewedByName" to if (isOwner) submitterName.trim().take(60) else "",
                    "reviewedAtMillis" to if (isOwner) System.currentTimeMillis() else 0L,
                    "approvedStaffEmails" to approvedList,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveExpense(
        ownerId: String,
        expenseId: String,
        approvedAmount: Double,
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can approve expenses" }
            require(approvedAmount > 0.0 && approvedAmount <= 100000000.0) { "Approved amount valid hona chahiye" }

            db.collection("fleets").document(ownerId).collection("expenses").document(expenseId).update(
                mapOf(
                    "status" to ApprovalStatus.APPROVED,
                    "approvedAmount" to approvedAmount,
                    "rejectionReason" to "",
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectExpense(
        ownerId: String,
        expenseId: String,
        reason: String,
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can reject expenses" }
            val cleanReason = reason.trim().ifBlank { "Amount ya detail check karke dobara bhejein" }.take(300)

            db.collection("fleets").document(ownerId).collection("expenses").document(expenseId).update(
                mapOf(
                    "status" to ApprovalStatus.REJECTED,
                    "rejectionReason" to cleanReason,
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resubmitRejectedExpense(
        ownerId: String,
        expenseId: String,
        truck: Truck,
        expenseName: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        note: String,
        parchiPhotoBase64: String,
        meterPhotoBase64: String = "",
        odometerKm: Double = 0.0,
        dieselLiters: Double = 0.0,
        liveCameraCapture: Boolean = false,
        captureTimeText: String = "",
        captureLocation: String = ""
    ): Result<Unit> {
        val path = "fleets/$ownerId/expenses/$expenseId"
        return try {
            requireUserId()
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            require(parchiPhotoBase64.length <= 200000) { "Parchi photo size limit se zyada hai" }
            require(meterPhotoBase64.length <= 200000) { "Meter photo size limit se zyada hai" }

            db.collection("fleets").document(ownerId).collection("expenses").document(expenseId).update(
                mapOf(
                    "truckId" to truck.id,
                    "truckNumber" to truck.truckNumber.take(30),
                    "expenseName" to expenseName.trim().take(60),
                    "amount" to amount,
                    "approvedAmount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "note" to note.trim().take(500),
                    "parchiPhotoBase64" to parchiPhotoBase64,
                    "meterPhotoBase64" to meterPhotoBase64,
                    "odometerKm" to odometerKm.coerceIn(0.0, 100000000.0),
                    "dieselLiters" to dieselLiters.coerceIn(0.0, 1000000.0),
                    "liveCameraCapture" to liveCameraCapture,
                    "captureTimeText" to captureTimeText.trim().take(80),
                    "captureLocation" to captureLocation.trim().take(220),
                    "status" to ApprovalStatus.PENDING,
                    "rejectionReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        ownerId: String,
        expenseId: String,
        truck: Truck,
        expenseName: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        note: String,
        parchiPhotoBase64: String,
        meterPhotoBase64: String = "",
        odometerKm: Double = 0.0,
        dieselLiters: Double = 0.0,
        liveCameraCapture: Boolean = false,
        captureTimeText: String = "",
        captureLocation: String = "",
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can edit expenses" }
            val cleanExpenseName = expenseName.trim().take(60)
            require(cleanExpenseName.isNotBlank()) { "Expense name zaroori hai" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            require(dateIso.length == 10 && dateMillis > 0L) { "Valid date select karein" }
            require(parchiPhotoBase64.length <= 200000) { "Parchi photo size limit se zyada hai" }
            require(meterPhotoBase64.length <= 200000) { "Meter photo size limit se zyada hai" }
            val safeTruckNumber = truck.truckNumber.trim().let { if (it.length < 3) it.padEnd(3, '-') else it }.take(30)

            db.collection("fleets").document(ownerId).collection("expenses").document(expenseId).update(
                mapOf(
                    "truckId" to truck.id,
                    "truckNumber" to safeTruckNumber,
                    "expenseName" to cleanExpenseName,
                    "amount" to amount,
                    "approvedAmount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "note" to note.trim().take(500),
                    "parchiPhotoBase64" to parchiPhotoBase64,
                    "meterPhotoBase64" to meterPhotoBase64,
                    "odometerKm" to odometerKm.coerceIn(0.0, 100000000.0),
                    "dieselLiters" to dieselLiters.coerceIn(0.0, 1000000.0),
                    "liveCameraCapture" to liveCameraCapture,
                    "captureTimeText" to captureTimeText.trim().take(80),
                    "captureLocation" to captureLocation.trim().take(220),
                    "status" to ApprovalStatus.APPROVED,
                    "rejectionReason" to "",
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(ownerId: String, expenseId: String): Result<Unit> {
        val path = "fleets/$ownerId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can delete entries" }
            db.collection("fleets").document(ownerId).collection("expenses").document(expenseId).delete().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- NAGAD BHADA LIYA / FREIGHT BILLING ---

    suspend fun addBhadaEntry(
        workspace: FleetWorkspace,
        truck: Truck,
        partyName: String,
        routeNote: String,
        amount: Double,
        collectionType: String,
        dateIso: String,
        dateMillis: Long,
        isOwner: Boolean,
        collectorName: String,
        supplierId: String = "",
        supplierName: String = "",
        supplierEmail: String = "",
        driverEmail: String = "",
        driverKharchaAmount: Double = 0.0,
        billingMode: String = BhadaBillingModes.FIXED,
        weightTons: Double = 0.0,
        ratePerTon: Double = 0.0,
        materialType: String = ""
    ): Result<Unit> {
        val path = "fleets/${workspace.ownerId}/bhada_entries"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val cleanParty = partyName.trim().take(100)
            val cleanMaterial = materialType.trim().take(60)
            require(cleanParty.isNotBlank()) { "Party / Trip Name zaroori hai" }
            require(amount > 0.0 && amount <= 100000000.0) { "Bhada amount ₹0 se zyada hona chahiye" }
            val effectiveType = if (isOwner && collectionType == CollectionTypes.BANK_CREDIT) {
                CollectionTypes.BANK_CREDIT
            } else {
                CollectionTypes.NAGAD_CASH
            }
            val approvedList = if (isOwner) {
                workspace.approvedStaffEmails
            } else {
                (workspace.approvedStaffEmails + email).distinct().take(30)
            }
            val cleanSupplierEmail = supplierEmail.trim().lowercase().take(120)
            val cleanDriverEmail = driverEmail.trim().lowercase().take(120)
                .ifBlank { if (!isOwner) email else "" }
            val cleanDriverKharcha = driverKharchaAmount.coerceIn(0.0, 100000000.0)
            val cleanBillingMode = if (billingMode == BhadaBillingModes.PER_TON) {
                BhadaBillingModes.PER_TON
            } else {
                BhadaBillingModes.FIXED
            }
            val cleanWeightTons = weightTons.coerceIn(0.0, 1000000.0)
            val cleanRatePerTon = ratePerTon.coerceIn(0.0, 100000000.0)

            db.collection("fleets").document(workspace.ownerId).collection("bhada_entries").document().set(
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "truckId" to truck.id,
                    "truckNumber" to truck.truckNumber.take(30),
                    "partyName" to cleanParty,
                    "materialType" to cleanMaterial,
                    "routeNote" to routeNote.trim().take(300),
                    "supplierId" to supplierId.trim().take(128),
                    "supplierName" to supplierName.trim().take(100),
                    "supplierEmail" to cleanSupplierEmail,
                    "driverEmail" to cleanDriverEmail,
                    "driverKharchaAmount" to cleanDriverKharcha,
                    "billingMode" to cleanBillingMode,
                    "weightTons" to cleanWeightTons,
                    "ratePerTon" to cleanRatePerTon,
                    "amount" to amount,
                    "collectionType" to effectiveType,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "collectedByUid" to uid,
                    "collectedByEmail" to email,
                    "collectedByName" to collectorName.trim().ifBlank { "User" }.take(60),
                    "collectedByRole" to if (isOwner) UserRoles.OWNER else UserRoles.STAFF,
                    "approvedStaffEmails" to approvedList,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBhadaEntry(
        ownerId: String,
        entryId: String,
        truck: Truck?,
        partyName: String,
        materialType: String,
        routeNote: String,
        billingMode: String,
        weightTons: Double,
        ratePerTon: Double,
        amount: Double,
        collectionType: String,
        dateIso: String,
        dateMillis: Long,
        supplierName: String = "",
        supplierEmail: String = ""
    ): Result<Unit> {
        val path = "fleets/$ownerId/bhada_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can edit bhada entries" }
            val cleanParty = partyName.trim().take(100)
            require(cleanParty.isNotBlank()) { "Party Name zaroori hai" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            val cleanBillingMode = if (billingMode == BhadaBillingModes.PER_TON) {
                BhadaBillingModes.PER_TON
            } else {
                BhadaBillingModes.FIXED
            }
            val cleanCollectionType = if (collectionType == CollectionTypes.NAGAD_CASH) {
                CollectionTypes.NAGAD_CASH
            } else {
                CollectionTypes.BANK_CREDIT
            }
            val updateMap = mutableMapOf<String, Any>(
                "partyName" to cleanParty,
                "materialType" to materialType.trim().take(60),
                "routeNote" to routeNote.trim().take(300),
                "billingMode" to cleanBillingMode,
                "weightTons" to weightTons.coerceIn(0.0, 1000000.0),
                "ratePerTon" to ratePerTon.coerceIn(0.0, 100000000.0),
                "amount" to amount,
                "collectionType" to cleanCollectionType,
                "dateIso" to dateIso,
                "dateMillis" to dateMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (truck != null) {
                updateMap["truckId"] = truck.id
                updateMap["truckNumber"] = truck.truckNumber.take(30)
            }
            if (supplierName.isNotBlank()) {
                updateMap["supplierName"] = supplierName.trim().take(100)
            }
            if (supplierEmail.isNotBlank()) {
                updateMap["supplierEmail"] = supplierEmail.trim().lowercase().take(120)
            }
            db.collection("fleets").document(ownerId).collection("bhada_entries").document(entryId)
                .update(updateMap)
                .awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBhadaEntry(ownerId: String, entryId: String): Result<Unit> {
        val path = "fleets/$ownerId/bhada_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can delete entries" }
            db.collection("fleets").document(ownerId).collection("bhada_entries").document(entryId).delete().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun renamePartyRecords(
        ownerId: String,
        newPartyName: String,
        bhadaIds: List<String>,
        supplierEntryIds: List<String>,
        linkedSupplierId: String = ""
    ): Result<Int> {
        val path = "fleets/$ownerId/rename_party"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can rename a party" }
            val cleanName = newPartyName.trim().take(60)
            require(cleanName.isNotBlank()) { "कृपया सही पार्टी का नाम लिखें" }

            val fleetRef = db.collection("fleets").document(ownerId)
            val ops = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

            if (linkedSupplierId.isNotBlank()) {
                ops += db.collection("supplier_access").document(linkedSupplierId) to mapOf(
                    "supplierName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            bhadaIds.distinct().forEach { id ->
                ops += fleetRef.collection("bhada_entries").document(id) to mapOf(
                    "partyName" to cleanName,
                    "supplierName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            supplierEntryIds.distinct().forEach { id ->
                ops += fleetRef.collection("supplier_entries").document(id) to mapOf(
                    "supplierName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            ops.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, fields) -> batch.update(ref, fields) }
                batch.commit().awaitOfflineSafe()
            }
            Result.success(ops.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CASH HANDOVER TO OWNER (APPROVE / REJECT / RESUBMIT) ---

    suspend fun submitCashHandover(
        workspace: FleetWorkspace,
        truck: Truck?,
        amount: Double,
        mode: String,
        dateIso: String,
        dateMillis: Long,
        note: String,
        staffName: String
    ): Result<Unit> {
        val path = "fleets/${workspace.ownerId}/cash_handovers"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            require(amount > 0.0 && amount <= 100000000.0) { "Handover amount ₹0 se zyada hona chahiye" }
            val cleanMode = mode.takeIf { it in HandoverModes.ALL } ?: HandoverModes.CASH
            val approvedList = (workspace.approvedStaffEmails + email).distinct().take(30)

            db.collection("fleets").document(workspace.ownerId).collection("cash_handovers").document().set(
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "truckId" to (truck?.id ?: ""),
                    "truckNumber" to (truck?.truckNumber?.take(30) ?: "Overall Fleet"),
                    "amount" to amount,
                    "mode" to cleanMode,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "note" to note.trim().take(300),
                    "staffUid" to uid,
                    "staffEmail" to email,
                    "staffName" to staffName.trim().ifBlank { "Staff" }.take(60),
                    "status" to ApprovalStatus.PENDING,
                    "rejectionReason" to "",
                    "reviewedByName" to "",
                    "reviewedAtMillis" to 0L,
                    "approvedStaffEmails" to approvedList,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveCashHandover(
        ownerId: String,
        handoverId: String,
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/cash_handovers/$handoverId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can verify cash handovers" }
            db.collection("fleets").document(ownerId).collection("cash_handovers").document(handoverId).update(
                mapOf(
                    "status" to ApprovalStatus.APPROVED,
                    "rejectionReason" to "",
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectCashHandover(
        ownerId: String,
        handoverId: String,
        reason: String,
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/cash_handovers/$handoverId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can reject cash handovers" }
            val cleanReason = reason.trim().ifBlank { "Paisa nahi mila / galat amount" }.take(300)
            db.collection("fleets").document(ownerId).collection("cash_handovers").document(handoverId).update(
                mapOf(
                    "status" to ApprovalStatus.REJECTED,
                    "rejectionReason" to cleanReason,
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resubmitRejectedHandover(
        ownerId: String,
        handoverId: String,
        truck: Truck?,
        amount: Double,
        mode: String,
        dateIso: String,
        dateMillis: Long,
        note: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/cash_handovers/$handoverId"
        return try {
            requireUserId()
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            db.collection("fleets").document(ownerId).collection("cash_handovers").document(handoverId).update(
                mapOf(
                    "truckId" to (truck?.id ?: ""),
                    "truckNumber" to (truck?.truckNumber?.take(30) ?: "Overall Fleet"),
                    "amount" to amount,
                    "mode" to (mode.takeIf { it in HandoverModes.ALL } ?: HandoverModes.CASH),
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "note" to note.trim().take(300),
                    "status" to ApprovalStatus.PENDING,
                    "rejectionReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- OWNER: PARTNERS & OWNER SALARY / PERSONAL NIKASI ---

    suspend fun addPartner(
        ownerId: String,
        partnerName: String,
        contactInfo: String,
        linkedTruck: Truck?,
        sharePercent: Double,
        investmentAmount: Double,
        notes: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/partners"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can manage partners" }
            val cleanName = partnerName.trim().take(60)
            require(cleanName.isNotBlank()) { "Partner Name zaroori hai" }

            db.collection("fleets").document(ownerId).collection("partners").document().set(
                mapOf(
                    "ownerId" to ownerId,
                    "partnerName" to cleanName,
                    "contactInfo" to contactInfo.trim().take(120),
                    "linkedTruckId" to (linkedTruck?.id ?: ""),
                    "linkedTruckNumber" to (linkedTruck?.truckNumber?.take(40) ?: "Overall Fleet"),
                    "sharePercent" to sharePercent.coerceIn(0.0, 100.0),
                    "investmentAmount" to investmentAmount.coerceAtLeast(0.0),
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePartner(ownerId: String, partnerId: String): Result<Unit> {
        val path = "fleets/$ownerId/partners/$partnerId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can delete partners" }
            db.collection("fleets").document(ownerId).collection("partners").document(partnerId).delete().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addOwnerWithdrawal(
        ownerId: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        mode: String,
        category: String,
        note: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/owner_withdrawals"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can log Owner Nikasi" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }

            db.collection("fleets").document(ownerId).collection("owner_withdrawals").document().set(
                mapOf(
                    "ownerId" to ownerId,
                    "amount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "mode" to (mode.takeIf { it in WithdrawalModes.ALL } ?: WithdrawalModes.CASH),
                    "category" to (category.takeIf { it in WithdrawalCategories.ALL } ?: WithdrawalCategories.OWNER_SALARY),
                    "note" to note.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnerWithdrawal(
        ownerId: String,
        withdrawalId: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        mode: String,
        category: String,
        note: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/owner_withdrawals/$withdrawalId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can edit Owner Nikasi" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }

            db.collection("fleets").document(ownerId).collection("owner_withdrawals").document(withdrawalId).update(
                mapOf(
                    "amount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "mode" to (mode.takeIf { it in WithdrawalModes.ALL } ?: WithdrawalModes.CASH),
                    "category" to (category.takeIf { it in WithdrawalCategories.ALL } ?: WithdrawalCategories.OWNER_SALARY),
                    "note" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnerWithdrawal(ownerId: String, withdrawalId: String): Result<Unit> {
        val path = "fleets/$ownerId/owner_withdrawals/$withdrawalId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can delete Owner Nikasi" }
            db.collection("fleets").document(ownerId).collection("owner_withdrawals").document(withdrawalId).delete().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- OWNER: SUPPLIER EMAIL ACCESS MANAGEMENT ---

    suspend fun addSupplierMember(
        workspace: FleetWorkspace,
        email: String,
        supplierName: String,
        category: String,
        routeLocation: String = "",
        distanceKm: Double = 0.0,
        tripDriverKharcha: Double = 0.0,
        salaryDriverKharcha: Double = 0.0,
        ratePerTon: Double = 0.0,
        initialStatus: String,
        allSuppliers: List<SupplierAccess>,
        trucks: List<Truck>
    ): Result<Unit> {
        val path = "supplier_access"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can add suppliers" }
            val rawEmail = email.trim().lowercase().take(120)
            val cleanName = supplierName.trim().take(60)
            val cleanCategory = category.takeIf { it in SupplierCategories.ALL } ?: SupplierCategories.LOADING_PARTY
            val cleanLocation = routeLocation.trim().take(100)
            val cleanDistance = distanceKm.coerceIn(0.0, 50000.0)
            val cleanTripKharcha = tripDriverKharcha.coerceIn(0.0, 100000000.0)
            val cleanSalaryKharcha = salaryDriverKharcha.coerceIn(0.0, 100000000.0)
            val cleanRatePerTon = ratePerTon.coerceIn(0.0, 100000000.0)
            require(cleanName.isNotBlank()) { "पार्टी / सप्लायर का नाम डालें" }
            val cleanEmail = if (rawEmail.isBlank()) {
                val slug = cleanName.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "")
                    .ifBlank { "party${kotlin.math.abs(cleanName.hashCode()) % 100000}" }
                    .take(28)
                "$slug@party.truckhisab.app"
            } else {
                require(rawEmail.contains("@") && rawEmail.length >= 5) { "सही Gmail ID डालें या खाली छोड़ दें" }
                rawEmail
            }
            val isLoginEmail = !cleanEmail.endsWith("@party.truckhisab.app")

            val docRef = db.collection("supplier_access").document()
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "firmName" to workspace.firmName.ifBlank { "My Transport" },
                    "email" to cleanEmail,
                    "supplierName" to cleanName,
                    "category" to cleanCategory,
                    "routeLocation" to cleanLocation,
                    "distanceKm" to cleanDistance,
                    "tripDriverKharcha" to cleanTripKharcha,
                    "salaryDriverKharcha" to cleanSalaryKharcha,
                    "ratePerTon" to cleanRatePerTon,
                    "status" to initialStatus,
                    "statusNote" to "",
                    "supplierUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            val createdRecord = SupplierAccess(
                id = docRef.id,
                ownerId = uid,
                firmName = workspace.firmName,
                email = cleanEmail,
                supplierName = cleanName,
                category = cleanCategory,
                routeLocation = cleanLocation,
                distanceKm = cleanDistance,
                tripDriverKharcha = cleanTripKharcha,
                salaryDriverKharcha = cleanSalaryKharcha,
                ratePerTon = cleanRatePerTon,
                status = initialStatus
            )
            val updatedSuppliers = allSuppliers + createdRecord
            val nextApproved = if (initialStatus == AccessStatus.APPROVED && isLoginEmail) {
                (workspace.approvedSupplierEmails + cleanEmail).distinct().take(30)
            } else {
                workspace.approvedSupplierEmails
            }
            syncApprovedSuppliersAndRoutes(uid, nextApproved, updatedSuppliers, trucks)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSupplierDetails(
        workspace: FleetWorkspace,
        supplier: SupplierAccess,
        supplierName: String,
        category: String,
        routeLocation: String,
        distanceKm: Double,
        tripDriverKharcha: Double,
        salaryDriverKharcha: Double,
        ratePerTon: Double = 0.0,
        allSuppliers: List<SupplierAccess>,
        trucks: List<Truck>
    ): Result<Unit> {
        val path = "supplier_access/${supplier.id}"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can edit suppliers" }
            val cleanName = supplierName.trim().take(60)
            require(cleanName.isNotBlank()) { "Supplier Name zaroori hai" }
            val cleanCategory = category.takeIf { it in SupplierCategories.ALL } ?: SupplierCategories.LOADING_PARTY
            val cleanLocation = routeLocation.trim().take(100)
            val cleanDistance = distanceKm.coerceIn(0.0, 50000.0)
            val cleanTripKharcha = tripDriverKharcha.coerceIn(0.0, 100000000.0)
            val cleanSalaryKharcha = salaryDriverKharcha.coerceIn(0.0, 100000000.0)
            val cleanRatePerTon = ratePerTon.coerceIn(0.0, 100000000.0)

            db.collection("supplier_access").document(supplier.id).update(
                mapOf(
                    "supplierName" to cleanName,
                    "category" to cleanCategory,
                    "routeLocation" to cleanLocation,
                    "distanceKm" to cleanDistance,
                    "tripDriverKharcha" to cleanTripKharcha,
                    "salaryDriverKharcha" to cleanSalaryKharcha,
                    "ratePerTon" to cleanRatePerTon,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            val updatedSuppliers = allSuppliers.map {
                if (it.id == supplier.id) {
                    it.copy(
                        supplierName = cleanName,
                        category = cleanCategory,
                        routeLocation = cleanLocation,
                        distanceKm = cleanDistance,
                        tripDriverKharcha = cleanTripKharcha,
                        salaryDriverKharcha = cleanSalaryKharcha,
                        ratePerTon = cleanRatePerTon
                    )
                } else it
            }
            syncApprovedSuppliersAndRoutes(uid, workspace.approvedSupplierEmails, updatedSuppliers, trucks)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSupplierAccessStatus(
        workspace: FleetWorkspace,
        supplier: SupplierAccess,
        newStatus: String,
        statusNote: String,
        allSuppliers: List<SupplierAccess>,
        trucks: List<Truck>
    ): Result<Unit> {
        val path = "supplier_access/${supplier.id}"
        return try {
            val uid = requireUserId()
            require(uid == workspace.ownerId) { "Only Owner can update supplier access" }

            db.collection("supplier_access").document(supplier.id).update(
                mapOf(
                    "status" to newStatus,
                    "statusNote" to statusNote.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()

            val updatedSuppliers = allSuppliers.map {
                if (it.id == supplier.id) it.copy(status = newStatus) else it
            }
            val nextApproved = updatedSuppliers
                .filter { it.status == AccessStatus.APPROVED }
                .map { it.email.lowercase() }
                .distinct()
                .take(30)

            syncApprovedSuppliersAndRoutes(uid, nextApproved, updatedSuppliers, trucks)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncApprovedSuppliersAndRoutes(
        ownerId: String,
        approvedEmails: List<String>,
        allSuppliers: List<SupplierAccess>,
        trucks: List<Truck>
    ) {
        val routeMaps = allSuppliers
            .filter { it.status == AccessStatus.APPROVED }
            .take(40)
            .map { sup ->
                mapOf(
                    "supplierId" to sup.id,
                    "supplierName" to sup.supplierName.take(60),
                    "supplierEmail" to sup.email.trim().lowercase().take(120),
                    "routeLocation" to sup.routeLocation.take(100),
                    "distanceKm" to sup.distanceKm.coerceIn(0.0, 50000.0),
                    "tripDriverKharcha" to sup.tripDriverKharcha.coerceIn(0.0, 100000000.0),
                    "salaryDriverKharcha" to sup.salaryDriverKharcha.coerceIn(0.0, 100000000.0),
                    "ratePerTon" to sup.ratePerTon.coerceIn(0.0, 100000000.0)
                )
            }

        val fleetRef = db.collection("fleets").document(ownerId)
        fleetRef.update(
            mapOf(
                "approvedSupplierEmails" to approvedEmails,
                "supplierRoutes" to routeMaps,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).awaitOfflineSafe()

        val targetSet = approvedEmails.toSet()
        val refs = trucks
            .filter { it.approvedSupplierEmails.toSet() != targetSet }
            .map { fleetRef.collection("trucks").document(it.id) }

        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref ->
                batch.update(
                    ref,
                    mapOf(
                        "approvedSupplierEmails" to approvedEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitOfflineSafe()
        }
    }

    /**
     * Backfills supplierEmail on existing bhada_entries so approved Suppliers automatically see
     * all historical trips linked by supplierId or matching party/supplier name.
     */
    suspend fun backfillSupplierEmailOnBhadaEntries(
        ownerId: String,
        suppliers: List<SupplierAccess>,
        bhadaEntries: List<BhadaEntry>
    ): Result<Int> {
        val path = "fleets/$ownerId/bhada_entries"
        return try {
            val uid = requireUserId()
            if (uid != ownerId) return Result.success(0)
            val approvedSuppliers = suppliers.filter {
                it.status == AccessStatus.APPROVED && it.email.isNotBlank()
            }
            if (approvedSuppliers.isEmpty() || bhadaEntries.isEmpty()) return Result.success(0)

            val updates = mutableListOf<Pair<String, String>>()
            bhadaEntries.forEach { b ->
                if (b.id.isBlank()) return@forEach
                val matched = approvedSuppliers.firstOrNull { sup ->
                    (b.supplierId.isNotBlank() && b.supplierId.equals(sup.id, ignoreCase = true)) ||
                        (sup.supplierName.trim().length >= 2 && (
                            b.supplierName.trim().equals(sup.supplierName.trim(), ignoreCase = true) ||
                                b.partyName.trim().equals(sup.supplierName.trim(), ignoreCase = true)
                            ))
                }
                val targetEmail = matched?.email?.trim()?.lowercase().orEmpty()
                if (targetEmail.isNotBlank() && !b.supplierEmail.equals(targetEmail, ignoreCase = true)) {
                    updates += b.id to targetEmail
                }
            }
            if (updates.isEmpty()) return Result.success(0)

            val bhadaCol = db.collection("fleets").document(ownerId).collection("bhada_entries")
            updates.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (docId, email) ->
                    batch.update(
                        bhadaCol.document(docId),
                        mapOf(
                            "supplierEmail" to email,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().awaitOfflineSafe()
            }
            Result.success(updates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SUPPLIER HISAB ENTRIES (Submit -> Owner Approve / Reject / Edit) ---

    suspend fun submitSupplierEntry(
        ownerId: String,
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        billNumber: String,
        note: String,
        parchiPhotoBase64: String,
        supplierName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/supplier_entries"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val cleanTitle = itemTitle.trim().take(80)
            require(cleanTitle.isNotBlank()) { "Hisab / Item detail zaroori hai" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            require(parchiPhotoBase64.length <= 200000) { "Bill photo size limit se zyada hai" }

            db.collection("fleets").document(ownerId).collection("supplier_entries").document().set(
                mapOf(
                    "ownerId" to ownerId,
                    "truckId" to (truck?.id ?: ""),
                    "truckNumber" to (truck?.truckNumber?.take(30) ?: "Overall Fleet"),
                    "itemTitle" to cleanTitle,
                    "entryType" to (entryType.takeIf { it in SupplierEntryTypes.ALL } ?: SupplierEntryTypes.BILL),
                    "amount" to amount,
                    "originalAmount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "billNumber" to billNumber.trim().take(50),
                    "note" to note.trim().take(500),
                    "parchiPhotoBase64" to parchiPhotoBase64,
                    "supplierUid" to uid,
                    "supplierEmail" to email,
                    "supplierName" to supplierName.trim().ifBlank { "Supplier" }.take(60),
                    "status" to SupplierEntryStatus.PENDING,
                    "ownerEdited" to false,
                    "ownerEditNote" to "",
                    "rejectionReason" to "",
                    "reviewedByName" to "",
                    "reviewedAtMillis" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addOwnerSupplierEntry(
        ownerId: String,
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        billNumber: String,
        note: String,
        parchiPhotoBase64: String,
        supplierEmail: String,
        supplierName: String,
        ownerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/supplier_entries"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can add direct party ledger entries" }
            val cleanTitle = itemTitle.trim().ifBlank { "Party Hisab" }.take(80)
            val cleanTruckNum = (truck?.truckNumber?.trim()?.take(30) ?: "").ifBlank { "Overall Fleet" }
            val cleanPartyEmail = supplierEmail.trim().lowercase().take(120)
            val cleanPartyName = supplierName.trim().ifBlank { "Party" }.take(60)
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            require(dateIso.length == 10 && dateMillis > 0L) { "Valid date select karein" }
            require(parchiPhotoBase64.length <= 200000) { "Bill photo size limit se zyada hai" }

            db.collection("fleets").document(ownerId).collection("supplier_entries").document().set(
                mapOf(
                    "ownerId" to ownerId,
                    "truckId" to (truck?.id ?: ""),
                    "truckNumber" to cleanTruckNum,
                    "itemTitle" to cleanTitle,
                    "entryType" to (entryType.takeIf { it in SupplierEntryTypes.ALL } ?: SupplierEntryTypes.PAYMENT),
                    "amount" to amount,
                    "originalAmount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "billNumber" to billNumber.trim().take(50),
                    "note" to note.trim().take(500),
                    "parchiPhotoBase64" to parchiPhotoBase64,
                    "supplierUid" to uid,
                    "supplierEmail" to cleanPartyEmail,
                    "supplierName" to cleanPartyName,
                    "status" to SupplierEntryStatus.APPROVED,
                    "ownerEdited" to false,
                    "ownerEditNote" to "",
                    "rejectionReason" to "",
                    "reviewedByName" to ownerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveSupplierEntry(
        ownerId: String,
        entryId: String,
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/supplier_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can approve supplier hisab" }
            db.collection("fleets").document(ownerId).collection("supplier_entries").document(entryId).update(
                mapOf(
                    "status" to SupplierEntryStatus.APPROVED,
                    "rejectionReason" to "",
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectSupplierEntry(
        ownerId: String,
        entryId: String,
        reason: String,
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/supplier_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can reject supplier hisab" }
            val cleanReason = reason.trim().ifBlank { "Hisab check karke dobara bhejein" }.take(300)
            db.collection("fleets").document(ownerId).collection("supplier_entries").document(entryId).update(
                mapOf(
                    "status" to SupplierEntryStatus.REJECTED,
                    "rejectionReason" to cleanReason,
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun editSupplierEntryByOwner(
        ownerId: String,
        entryId: String,
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        newAmount: Double,
        dateIso: String,
        dateMillis: Long,
        billNumber: String,
        note: String,
        editNote: String,
        markApproved: Boolean,
        reviewerName: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/supplier_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can edit supplier hisab" }
            val cleanTitle = itemTitle.trim().take(80)
            require(cleanTitle.isNotBlank()) { "Item title zaroori hai" }
            require(newAmount > 0.0 && newAmount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }

            val targetStatus = if (markApproved) SupplierEntryStatus.APPROVED else SupplierEntryStatus.EDITED
            db.collection("fleets").document(ownerId).collection("supplier_entries").document(entryId).update(
                mapOf(
                    "truckId" to (truck?.id ?: ""),
                    "truckNumber" to (truck?.truckNumber?.take(30) ?: "Overall Fleet"),
                    "itemTitle" to cleanTitle,
                    "entryType" to (entryType.takeIf { it in SupplierEntryTypes.ALL } ?: SupplierEntryTypes.BILL),
                    "amount" to newAmount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "billNumber" to billNumber.trim().take(50),
                    "note" to note.trim().take(500),
                    "status" to targetStatus,
                    "ownerEdited" to true,
                    "ownerEditNote" to editNote.trim().take(300),
                    "rejectionReason" to "",
                    "reviewedByName" to reviewerName.trim().ifBlank { "Owner" }.take(60),
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resubmitRejectedSupplierEntry(
        ownerId: String,
        entryId: String,
        truck: Truck?,
        itemTitle: String,
        entryType: String,
        amount: Double,
        dateIso: String,
        dateMillis: Long,
        billNumber: String,
        note: String,
        parchiPhotoBase64: String
    ): Result<Unit> {
        val path = "fleets/$ownerId/supplier_entries/$entryId"
        return try {
            requireUserId()
            val cleanTitle = itemTitle.trim().take(80)
            require(cleanTitle.isNotBlank()) { "Hisab detail zaroori hai" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            require(parchiPhotoBase64.length <= 200000) { "Bill photo size limit se zyada hai" }

            db.collection("fleets").document(ownerId).collection("supplier_entries").document(entryId).update(
                mapOf(
                    "truckId" to (truck?.id ?: ""),
                    "truckNumber" to (truck?.truckNumber?.take(30) ?: "Overall Fleet"),
                    "itemTitle" to cleanTitle,
                    "entryType" to (entryType.takeIf { it in SupplierEntryTypes.ALL } ?: SupplierEntryTypes.BILL),
                    "amount" to amount,
                    "originalAmount" to amount,
                    "dateIso" to dateIso,
                    "dateMillis" to dateMillis,
                    "billNumber" to billNumber.trim().take(50),
                    "note" to note.trim().take(500),
                    "parchiPhotoBase64" to parchiPhotoBase64,
                    "status" to SupplierEntryStatus.PENDING,
                    "ownerEdited" to false,
                    "rejectionReason" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplierEntry(ownerId: String, entryId: String): Result<Unit> {
        val path = "fleets/$ownerId/supplier_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Only Owner can delete supplier entries" }
            db.collection("fleets").document(ownerId).collection("supplier_entries").document(entryId).delete().awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- GOOGLE PLAY POLICY: IN-APP ACCOUNT & CLOUD DATA DELETION ---

    suspend fun deleteCurrentUserAccountAndData(deleteOwnerFleetData: Boolean): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("User logged in nahi hai."))
        val uid = user.uid
        if (appContext != null && !OfflineBackupManager.checkCurrentConnectivity(appContext)) {
            return Result.failure(IllegalStateException("अकाउंट डिलीट करने के लिए इंटरनेट चालू होना जरूरी है।"))
        }
        return try {
            try {
                db.enableNetwork().await()
            } catch (_: Exception) {
            }
            if (deleteOwnerFleetData) {
                val fleetRef = db.collection("fleets").document(uid)
                val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()

                val subCollections = listOf(
                    "trucks",
                    "expenses",
                    "bhada_entries",
                    "cash_handovers",
                    "supplier_entries",
                    "partners",
                    "owner_withdrawals"
                )
                subCollections.forEach { sub ->
                    val snap = fleetRef.collection(sub).get().await()
                    snap.documents.forEach { refsToDelete.add(it.reference) }
                }

                val staffSnap = db.collection("staff_access").whereEqualTo("ownerId", uid).get().await()
                staffSnap.documents.forEach { refsToDelete.add(it.reference) }

                val supplierSnap = db.collection("supplier_access").whereEqualTo("ownerId", uid).get().await()
                supplierSnap.documents.forEach { refsToDelete.add(it.reference) }

                refsToDelete.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it) }
                    batch.commit().await()
                }

                val fleetSnap = fleetRef.get().await()
                if (fleetSnap.exists()) {
                    fleetRef.delete().await()
                }
            }

            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("सुरक्षा के लिए कृपया एक बार Sign Out करके दोबारा Google से Login करें, फिर Delete Account दबाएँ।")
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "fleets/$uid")
            Result.failure(e)
        }
    }
}
