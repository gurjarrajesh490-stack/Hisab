package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Expense
import com.example.model.ExpenseCategory
import com.example.model.Fleet
import com.example.model.PartnerKeys
import com.example.model.PaymentStatuses
import com.example.model.Trip
import com.example.model.UserProfile
import com.example.model.Vehicle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class TruckHisabRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google first.")
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            append("TRK")
            repeat(5) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    /**
     * Ensures the signed-in partner has a UserProfile and an active shared Fleet workspace
     * (with 1 default truck so Dashboard is immediately usable on first launch).
     */
    suspend fun ensureUserAndActiveFleet(
        displayName: String,
        email: String
    ): Result<String> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Partner 1" }.take(60)
            val cleanEmail = email.trim().take(120)

            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path
            val userSnap = userRef.get().await()
            val existingProfile = userSnap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            if (existingProfile != null && existingProfile.activeFleetId.isNotBlank()) {
                // Verify fleet still exists and user is a member
                val fleetRef = db.collection("fleets").document(existingProfile.activeFleetId)
                currentPath = fleetRef.path
                val fleetSnap = try {
                    fleetRef.get().await()
                } catch (_: Exception) {
                    null
                }
                if (fleetSnap != null && fleetSnap.exists()) {
                    return Result.success(existingProfile.activeFleetId)
                }
            }

            // Check if user already belongs to any fleet
            currentPath = "fleets"
            val existingFleets = db.collection("fleets")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .toObjects(Fleet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            if (existingFleets.isNotEmpty()) {
                val fleetId = existingFleets.first().id
                upsertUserProfile(uid, cleanName, cleanEmail, fleetId, existingProfile != null)
                return Result.success(fleetId)
            }

            // First-time user: create Fleet + Invite Code + Default 1 Truck + UserProfile atomically
            val fleetRef = db.collection("fleets").document()
            val fleetId = fleetRef.id
            val inviteCode = generateInviteCode()
            val inviteRef = db.collection("fleet_invites").document(inviteCode)
            val defaultTruckRef = fleetRef.collection("vehicles").document()

            val batch = db.batch()
            val fleetPayload = mapOf(
                "ownerId" to uid,
                "fleetName" to "$cleanName Transport",
                "inviteCode" to inviteCode,
                "partner1Name" to cleanName,
                "partner2Name" to PartnerKeys.PARTNER_2,
                "partner3Name" to PartnerKeys.PARTNER_3,
                "partner1Uid" to uid,
                "partner2Uid" to "",
                "partner3Uid" to "",
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(fleetRef, fleetPayload)

            val invitePayload = mapOf(
                "fleetId" to fleetId,
                "fleetName" to "$cleanName Transport",
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.set(inviteRef, invitePayload)

            val defaultVehiclePayload = mapOf(
                "fleetId" to fleetId,
                "vehicleNumber" to "RJ-14-GA-0001",
                "modelName" to "12-Tyre Truck",
                "driverName" to "",
                "memberUids" to listOf(uid),
                "addedBy" to cleanName,
                "addedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(defaultTruckRef, defaultVehiclePayload)

            if (existingProfile == null) {
                val userPayload = mapOf(
                    "userId" to uid,
                    "partnerName" to cleanName,
                    "email" to cleanEmail.ifBlank { null },
                    "activeFleetId" to fleetId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(userRef, userPayload)
            } else {
                batch.update(
                    userRef,
                    mapOf(
                        "activeFleetId" to fleetId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            currentPath = fleetRef.path
            batch.commit().await()
            Result.success(fleetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    private suspend fun upsertUserProfile(
        uid: String,
        partnerName: String,
        email: String,
        activeFleetId: String,
        exists: Boolean
    ) {
        val userRef = db.collection("users").document(uid)
        if (exists) {
            userRef.update(
                mapOf(
                    "activeFleetId" to activeFleetId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val payload = mapOf(
                "userId" to uid,
                "partnerName" to partnerName,
                "email" to email.ifBlank { null },
                "activeFleetId" to activeFleetId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userRef.set(payload).await()
        }
    }

    /**
     * Partner 2 or Partner 3 joins an existing shared 3-partner fleet via invite code.
     */
    suspend fun joinFleetByInviteCode(
        rawCode: String,
        partnerDisplayName: String,
        email: String
    ): Result<String> {
        var currentPath = "fleet_invites"
        return try {
            val uid = requireUserId()
            val code = rawCode.trim().uppercase()
            require(code.length in 4..20 && code.matches(Regex("^[A-Z0-9_\\-]+$"))) {
                "Invalid invite code format"
            }

            val inviteRef = db.collection("fleet_invites").document(code)
            currentPath = inviteRef.path
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Ye Invite Code nahi mila. Dobara check karein."))
            }

            val fleetId = inviteSnap.getString("fleetId")
                ?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Invite code invalid hai."))

            val fleetRef = db.collection("fleets").document(fleetId)
            currentPath = fleetRef.path

            // Try adding self to memberUids (Action 2 in firestore.rules)
            try {
                fleetRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: FirebaseFirestoreException) {
                // If already a member, reading fleet below will succeed; otherwise fail cleanly
                val checkSnap = try {
                    fleetRef.get().await()
                } catch (_: Exception) {
                    null
                }
                if (checkSnap == null || !checkSnap.exists()) {
                    throw IllegalStateException("Fleet full hai (max 3 partners) ya access nahi mila.")
                }
            }

            // Now we are in memberUids -> read fleet & claim open Partner 2 or Partner 3 slot
            val fleet = fleetRef.get().await()
                .toObject(Fleet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (fleet != null && uid !in listOf(fleet.partner1Uid, fleet.partner2Uid, fleet.partner3Uid)) {
                val cleanName = partnerDisplayName.trim().ifBlank { "Partner" }.take(60)
                val slotUpdates = when {
                    fleet.partner2Uid.isBlank() -> mapOf(
                        "partner2Uid" to uid,
                        "partner2Name" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    fleet.partner3Uid.isBlank() -> mapOf(
                        "partner3Uid" to uid,
                        "partner3Name" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    else -> null
                }
                if (slotUpdates != null) {
                    fleetRef.update(slotUpdates).await()
                }
            }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            upsertUserProfile(
                uid = uid,
                partnerName = partnerDisplayName.trim().ifBlank { "Partner" }.take(60),
                email = email.trim().take(120),
                activeFleetId = fleetId,
                exists = userSnap.exists()
            )
            Result.success(fleetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    /**
     * When a new partner joins a fleet, existing partners automatically propagate the updated
     * memberUids list to existing vehicles, trips, and expenses so everyone has full live visibility.
     */
    suspend fun syncMemberUidsAcrossFleet(
        fleetId: String,
        targetMemberUids: List<String>,
        vehicles: List<Vehicle>,
        trips: List<Trip>,
        expenses: List<Expense>
    ): Result<Unit> {
        if (fleetId.isBlank() || targetMemberUids.isEmpty()) return Result.success(Unit)
        val path = "fleets/$fleetId"
        return try {
            requireUserId()
            val targetSet = targetMemberUids.toSet()
            val fleetRef = db.collection("fleets").document(fleetId)
            val updates = mutableListOf<com.google.firebase.firestore.DocumentReference>()

            vehicles.filter { it.memberUids.toSet() != targetSet }.forEach {
                updates.add(fleetRef.collection("vehicles").document(it.id))
            }
            trips.filter { it.memberUids.toSet() != targetSet }.forEach {
                updates.add(fleetRef.collection("trips").document(it.id))
            }
            expenses.filter { it.memberUids.toSet() != targetSet }.forEach {
                updates.add(fleetRef.collection("expenses").document(it.id))
            }

            if (updates.isEmpty()) return Result.success(Unit)

            // Commit in safe chunks of 400
            updates.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref ->
                    batch.update(
                        ref,
                        mapOf(
                            "memberUids" to targetMemberUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REALTIME SNAPSHOT OBSERVERS ---

    fun observeFleet(fleetId: String): Flow<Fleet?> = flow {
        val uid = requireUserId()
        val path = "fleets/$fleetId"
        emitAll(
            db.collection("fleets").document(fleetId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(Fleet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeVehicles(fleetId: String): Flow<List<Vehicle>> = flow {
        val uid = requireUserId()
        val path = "fleets/$fleetId/vehicles"
        emitAll(
            db.collection("fleets").document(fleetId).collection("vehicles")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Vehicle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTrips(fleetId: String): Flow<List<Trip>> = flow {
        val uid = requireUserId()
        val path = "fleets/$fleetId/trips"
        emitAll(
            db.collection("fleets").document(fleetId).collection("trips")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Trip> { it.dateIso }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: it.dateMillis }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeExpenses(fleetId: String): Flow<List<Expense>> = flow {
        val uid = requireUserId()
        val path = "fleets/$fleetId/expenses"
        emitAll(
            db.collection("fleets").document(fleetId).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Expense> { it.dateIso }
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

    // --- FLEET SETTINGS MUTATION ---

    suspend fun updateFleetSettings(
        fleetId: String,
        fleetName: String,
        partner1Name: String,
        partner2Name: String,
        partner3Name: String
    ): Result<Unit> {
        val path = "fleets/$fleetId"
        return try {
            requireUserId()
            val cleanFleet = fleetName.trim().take(80)
            val p1 = partner1Name.trim().take(60)
            val p2 = partner2Name.trim().take(60)
            val p3 = partner3Name.trim().take(60)
            require(cleanFleet.isNotBlank()) { "Fleet name zaroori hai" }
            require(p1.isNotBlank() && p2.isNotBlank() && p3.isNotBlank()) { "Teeno partner ke naam zaroori hain" }

            db.collection("fleets").document(fleetId).update(
                mapOf(
                    "fleetName" to cleanFleet,
                    "partner1Name" to p1,
                    "partner2Name" to p2,
                    "partner3Name" to p3,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- VEHICLE CRUD ---

    suspend fun addVehicle(
        fleet: Fleet,
        vehicleNumber: String,
        modelName: String,
        driverName: String,
        addedBy: String
    ): Result<String> {
        val path = "fleets/${fleet.id}/vehicles"
        return try {
            val uid = requireUserId()
            val cleanNumber = vehicleNumber.trim().uppercase().take(30)
            require(cleanNumber.length >= 3) { "Valid truck number daalein (e.g. RJ-14-GT-4521)" }

            val docRef = db.collection("fleets").document(fleet.id).collection("vehicles").document()
            val members = fleet.memberUids.ifEmpty { listOf(uid) }.distinct().take(3)
            val payload = mapOf(
                "fleetId" to fleet.id,
                "vehicleNumber" to cleanNumber,
                "modelName" to modelName.trim().take(60),
                "driverName" to driverName.trim().take(60),
                "memberUids" to members,
                "addedBy" to addedBy.trim().ifBlank { "Partner" }.take(60),
                "addedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVehicle(
        fleetId: String,
        vehicleId: String,
        vehicleNumber: String,
        modelName: String,
        driverName: String
    ): Result<Unit> {
        val path = "fleets/$fleetId/vehicles/$vehicleId"
        return try {
            requireUserId()
            val cleanNumber = vehicleNumber.trim().uppercase().take(30)
            require(cleanNumber.length >= 3) { "Valid truck number daalein" }
            db.collection("fleets").document(fleetId)
                .collection("vehicles").document(vehicleId)
                .update(
                    mapOf(
                        "vehicleNumber" to cleanNumber,
                        "modelName" to modelName.trim().take(60),
                        "driverName" to driverName.trim().take(60),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- TRIP CRUD ---

    suspend fun saveTrip(
        fleet: Fleet,
        existingTripId: String?,
        vehicle: Vehicle,
        dateIso: String,
        dateMillis: Long,
        partyName: String,
        fromLocation: String,
        toLocation: String,
        weightTons: Double,
        ratePerTon: Double,
        totalBhada: Double,
        advanceReceived: Double,
        balancePending: Double,
        paymentStatus: String,
        receivedBy: String,
        notes: String,
        addedBy: String
    ): Result<Unit> {
        var path = "fleets/${fleet.id}/trips"
        return try {
            val uid = requireUserId()
            val cleanParty = partyName.trim().take(100)
            val cleanFrom = fromLocation.trim().take(100)
            val cleanTo = toLocation.trim().take(100)
            val cleanNotes = notes.trim().take(500)
            val cleanAddedBy = addedBy.trim().ifBlank { "Partner" }.take(60)

            require(cleanParty.isNotBlank()) { "Party Name zaroori hai" }
            require(cleanFrom.isNotBlank() && cleanTo.isNotBlank()) { "From aur To location zaroori hai" }
            require(dateIso.length == 10 && dateMillis > 0L) { "Valid date select karein" }
            require(weightTons in 0.0..10000.0) { "Weight 0 se 10,000 tons ke beech hona chahiye" }
            require(ratePerTon in 0.0..1000000.0) { "Rate per ton invalid hai" }
            require(totalBhada in 0.0..100000000.0) { "Total Bhada invalid hai" }
            require(advanceReceived in 0.0..100000000.0) { "Advance amount invalid hai" }
            require(balancePending in 0.0..100000000.0) { "Balance pending invalid hai" }
            require(paymentStatus in PaymentStatuses.ALL) { "Invalid payment status" }
            require(receivedBy in PartnerKeys.RECEIVED_BY_OPTIONS) { "Invalid received by option" }

            val tripsCol = db.collection("fleets").document(fleet.id).collection("trips")
            if (existingTripId.isNullOrBlank()) {
                val docRef = tripsCol.document()
                path = docRef.path
                val members = fleet.memberUids.ifEmpty { listOf(uid) }.distinct().take(3)
                val payload = mapOf(
                    "fleetId" to fleet.id,
                    "vehicleId" to vehicle.id,
                    "vehicleNumber" to vehicle.vehicleNumber.take(30),
                    "dateMillis" to dateMillis,
                    "dateIso" to dateIso,
                    "partyName" to cleanParty,
                    "fromLocation" to cleanFrom,
                    "toLocation" to cleanTo,
                    "weightTons" to weightTons,
                    "ratePerTon" to ratePerTon,
                    "totalBhada" to totalBhada,
                    "advanceReceived" to advanceReceived,
                    "balancePending" to balancePending,
                    "paymentStatus" to paymentStatus,
                    "receivedBy" to receivedBy,
                    "notes" to cleanNotes,
                    "memberUids" to members,
                    "addedBy" to cleanAddedBy,
                    "addedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = tripsCol.document(existingTripId)
                path = docRef.path
                val updates = mapOf(
                    "vehicleId" to vehicle.id,
                    "vehicleNumber" to vehicle.vehicleNumber.take(30),
                    "dateMillis" to dateMillis,
                    "dateIso" to dateIso,
                    "partyName" to cleanParty,
                    "fromLocation" to cleanFrom,
                    "toLocation" to cleanTo,
                    "weightTons" to weightTons,
                    "ratePerTon" to ratePerTon,
                    "totalBhada" to totalBhada,
                    "advanceReceived" to advanceReceived,
                    "balancePending" to balancePending,
                    "paymentStatus" to paymentStatus,
                    "receivedBy" to receivedBy,
                    "notes" to cleanNotes,
                    "addedBy" to cleanAddedBy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingTripId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(fleetId: String, tripId: String): Result<Unit> {
        val path = "fleets/$fleetId/trips/$tripId"
        return try {
            requireUserId()
            require(tripId.isNotBlank()) { "Invalid trip ID" }
            db.collection("fleets").document(fleetId).collection("trips").document(tripId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- EXPENSE CRUD ---

    suspend fun saveExpense(
        fleet: Fleet,
        existingExpenseId: String?,
        vehicle: Vehicle,
        dateIso: String,
        dateMillis: Long,
        category: ExpenseCategory,
        amount: Double,
        litres: Double?,
        paidBy: String,
        notes: String,
        addedBy: String
    ): Result<Unit> {
        var path = "fleets/${fleet.id}/expenses"
        return try {
            val uid = requireUserId()
            val cleanNotes = notes.trim().take(500)
            val cleanAddedBy = addedBy.trim().ifBlank { "Partner" }.take(60)
            val effectiveLitres = if (category == ExpenseCategory.DIESEL_FUEL && litres != null && litres >= 0.0) {
                litres
            } else {
                null
            }

            require(dateIso.length == 10 && dateMillis > 0L) { "Valid date select karein" }
            require(amount > 0.0 && amount <= 100000000.0) { "Amount ₹0 se zyada hona chahiye" }
            require(effectiveLitres == null || effectiveLitres in 0.0..100000.0) { "Litres invalid hai" }
            require(paidBy in PartnerKeys.PAID_BY_OPTIONS) { "Invalid paid by option" }

            val expCol = db.collection("fleets").document(fleet.id).collection("expenses")
            if (existingExpenseId.isNullOrBlank()) {
                val docRef = expCol.document()
                path = docRef.path
                val members = fleet.memberUids.ifEmpty { listOf(uid) }.distinct().take(3)
                val payload = mapOf(
                    "fleetId" to fleet.id,
                    "vehicleId" to vehicle.id,
                    "vehicleNumber" to vehicle.vehicleNumber.take(30),
                    "dateMillis" to dateMillis,
                    "dateIso" to dateIso,
                    "category" to category.label,
                    "amount" to amount,
                    "litres" to effectiveLitres,
                    "paidBy" to paidBy,
                    "notes" to cleanNotes,
                    "memberUids" to members,
                    "addedBy" to cleanAddedBy,
                    "addedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = expCol.document(existingExpenseId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "vehicleId" to vehicle.id,
                    "vehicleNumber" to vehicle.vehicleNumber.take(30),
                    "dateMillis" to dateMillis,
                    "dateIso" to dateIso,
                    "category" to category.label,
                    "amount" to amount,
                    "paidBy" to paidBy,
                    "notes" to cleanNotes,
                    "addedBy" to cleanAddedBy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (effectiveLitres != null) {
                    updates["litres"] = effectiveLitres
                } else {
                    updates["litres"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingExpenseId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(fleetId: String, expenseId: String): Result<Unit> {
        val path = "fleets/$fleetId/expenses/$expenseId"
        return try {
            requireUserId()
            require(expenseId.isNotBlank()) { "Invalid expense ID" }
            db.collection("fleets").document(fleetId).collection("expenses").document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
