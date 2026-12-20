package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.ApprovalStatus
import com.example.model.AuditLedgerEntry
import com.example.model.BhadaEntry
import com.example.model.CashHandover
import com.example.model.CollectionTypes
import com.example.model.DateFilterMode
import com.example.model.FleetSummary
import com.example.model.OwnerWithdrawal
import com.example.model.PartnerProfitBreakdown
import com.example.model.PartnerRecord
import com.example.model.SalaryTypes
import com.example.model.StaffAccess
import com.example.model.StaffCashSummary
import com.example.model.StaffDesignations
import com.example.model.SupplierEntry
import com.example.model.SupplierEntryStatus
import com.example.model.Truck
import com.example.model.TruckExpense
import com.example.model.TruckStats
import com.example.model.UserRoles
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

object InrFormatter {
    fun format(amount: Double, includeSign: Boolean = false): String {
        val rounded = amount.roundToLong()
        val isNeg = rounded < 0L
        val absVal = abs(rounded)
        val formattedNumber = formatIndianLong(absVal)
        return when {
            isNeg -> "-₹$formattedNumber"
            includeSign && rounded > 0L -> "+₹$formattedNumber"
            else -> "₹$formattedNumber"
        }
    }

    fun formatIndianLong(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val sb = StringBuilder()
        var i = rest.length
        while (i > 0) {
            val start = max(0, i - 2)
            if (sb.isNotEmpty()) sb.insert(0, ",")
            sb.insert(0, rest.substring(start, i))
            i = start
        }
        return "$sb,$lastThree"
    }

    fun formatPercent(pct: Double): String {
        val df = DecimalFormat("#.##")
        return "${df.format(pct)}%"
    }

    fun formatCompact(value: Double): String {
        val df = DecimalFormat("#.##")
        return df.format(value)
    }

    /**
     * Compact Indian currency formatter matching executive dashboard KPI tiles:
     * e.g. 125000 -> "₹1.25L", 48490 -> "₹48.49K", 12000000 -> "₹1.20Cr", 850 -> "₹850"
     */
    fun formatShort(amount: Double, includeSign: Boolean = false): String {
        val isNeg = amount < 0.0
        val absVal = abs(amount)
        val sign = when {
            isNeg -> "-"
            includeSign && amount > 0.0 -> "+"
            else -> ""
        }
        val body = when {
            absVal >= 10_000_000.0 -> String.format(Locale.US, "%.2fCr", absVal / 10_000_000.0)
            absVal >= 100_000.0 -> String.format(Locale.US, "%.2fL", absVal / 100_000.0)
            absVal >= 1_000.0 -> String.format(Locale.US, "%.2fK", absVal / 1_000.0)
            else -> formatIndianLong(absVal.roundToLong())
        }
        return "${sign}₹$body"
    }
}

object DateUtils {
    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private val displayDateFormat: SimpleDateFormat
        get() = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private val displayDateTimeFormat: SimpleDateFormat
        get() = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)

    private val monthYearFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH)

    fun todayIso(): String = isoFormat.format(Date())

    fun todayMillis(): Long = isoToMillis(todayIso())

    fun millisToIso(millis: Long): String = isoFormat.format(Date(millis))

    fun isoToMillis(iso: String): Long {
        return try {
            isoFormat.parse(iso)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    fun formatDisplayDate(iso: String): String {
        if (iso.isBlank()) return "--"
        return try {
            val date = isoFormat.parse(iso) ?: return iso
            displayDateFormat.format(date)
        } catch (_: Exception) {
            iso
        }
    }

    fun formatTimestamp(timestamp: Timestamp?, fallbackMillis: Long = 0L): String {
        val millis = timestamp?.toDate()?.time ?: fallbackMillis
        if (millis <= 0L) return ""
        return displayDateTimeFormat.format(Date(millis))
    }

    fun formatMillis(millis: Long): String {
        if (millis <= 0L) return ""
        return displayDateTimeFormat.format(Date(millis))
    }

    /**
     * Returns (startIso, endIso) inclusive. Null pair means All Time.
     */
    fun resolveRange(
        mode: DateFilterMode,
        customStartIso: String,
        customEndIso: String
    ): Pair<String?, String?> {
        val cal = Calendar.getInstance()
        return when (mode) {
            DateFilterMode.ALL_TIME -> null to null
            DateFilterMode.CURRENT_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val start = isoFormat.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = isoFormat.format(cal.time)
                start to end
            }
            DateFilterMode.LAST_MONTH -> {
                cal.add(Calendar.MONTH, -1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val start = isoFormat.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = isoFormat.format(cal.time)
                start to end
            }
            DateFilterMode.CUSTOM_RANGE -> {
                val s = customStartIso.ifBlank { todayIso() }
                val e = customEndIso.ifBlank { todayIso() }
                if (s <= e) s to e else e to s
            }
        }
    }

    fun inRange(dateIso: String, range: Pair<String?, String?>): Boolean {
        val (start, end) = range
        if (start == null || end == null) return true
        if (dateIso.isBlank()) return false
        return dateIso >= start && dateIso <= end
    }

    fun periodLabel(mode: DateFilterMode, customStartIso: String, customEndIso: String): String {
        val cal = Calendar.getInstance()
        return when (mode) {
            DateFilterMode.ALL_TIME -> "All Time"
            DateFilterMode.CURRENT_MONTH -> monthYearFormat.format(cal.time)
            DateFilterMode.LAST_MONTH -> {
                cal.add(Calendar.MONTH, -1)
                monthYearFormat.format(cal.time)
            }
            DateFilterMode.CUSTOM_RANGE -> {
                val (s, e) = resolveRange(mode, customStartIso, customEndIso)
                "${formatDisplayDate(s.orEmpty())} - ${formatDisplayDate(e.orEmpty())}"
            }
        }
    }
}

object ParchiPhotoHelper {
    // Target ~30-60 KB JPEG (strictly in KB, never MB) while preserving crisp bill/parchi text legibility
    private const val TARGET_MAX_JPEG_BYTES = 60 * 1024 // 60 KB
    private const val HARD_MAX_JPEG_BYTES = 72 * 1024   // 72 KB hard cap (~96 KB Base64)
    private const val MAX_BASE64_CHARS = 98_000
    private const val MAX_DIMENSION_PX = 680
    private const val LIVE_STAMP_MAX_DIMENSION_PX = 760

    fun estimateDecodedBytes(base64: String): Int {
        val clean = base64.trim()
        if (clean.isEmpty()) return 0
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        return ((clean.length * 3L) / 4L - padding).coerceAtLeast(0L).toInt()
    }

    fun formatSizeKb(base64: String): String {
        val bytes = estimateDecodedBytes(base64)
        if (bytes <= 0) return ""
        val kb = ((bytes + 512) / 1024).coerceAtLeast(1)
        return "$kb KB"
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
        compressInternal(context, uri, titleTag = null, truckNumber = null, stamp = null)

    suspend fun compressUriWithLiveStampToBase64(
        context: Context,
        uri: Uri,
        titleTag: String,
        truckNumber: String,
        stamp: LivePhotoStampData
    ): Result<String> = compressInternal(context, uri, titleTag, truckNumber, stamp)

    private suspend fun compressInternal(
        context: Context,
        uri: Uri,
        titleTag: String?,
        truckNumber: String?,
        stamp: LivePhotoStampData?
    ): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val targetMaxDim = if (stamp != null) LIVE_STAMP_MAX_DIMENSION_PX else MAX_DIMENSION_PX
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: return@withContext Result.failure(IllegalStateException("Photo open nahi ho payi"))

                var sampleSize = 1
                val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                while (maxSide / sampleSize > targetMaxDim * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalStateException("Photo read nahi ho payi"))

                val oriented = LivePhotoStampHelper.applyExifOrientation(context, uri, decoded)
                val scaled = scaleDownIfNeeded(oriented, targetMaxDim)
                if (scaled !== oriented) oriented.recycle()

                val finalBitmap = if (stamp != null) {
                    val stamped = LivePhotoStampHelper.drawLiveProofWatermark(
                        source = scaled,
                        titleTag = titleTag.orEmpty(),
                        truckNumber = truckNumber.orEmpty(),
                        stamp = stamp
                    )
                    scaled.recycle()
                    stamped
                } else {
                    scaled
                }

                // Step 1: Try keeping full readable dimensions while landing <= 60 KB JPEG
                val qualities = listOf(66, 54, 44, 36, 28, 22)
                var bestBytes: ByteArray? = null
                for (q in qualities) {
                    val out = ByteArrayOutputStream()
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
                    val bytes = out.toByteArray()
                    bestBytes = bytes
                    if (bytes.size <= TARGET_MAX_JPEG_BYTES) {
                        break
                    }
                }

                // Step 2: If still > 60 KB, gently step down dimensions until strictly <= 60-72 KB
                if (bestBytes == null || bestBytes.size > TARGET_MAX_JPEG_BYTES) {
                    val fallbackDims = listOf(560, 480, 400)
                    val fallbackQualities = listOf(46, 36, 26, 20)
                    outer@ for (dim in fallbackDims) {
                        val smaller = scaleDownIfNeeded(finalBitmap, dim)
                        for (q in fallbackQualities) {
                            val out = ByteArrayOutputStream()
                            smaller.compress(Bitmap.CompressFormat.JPEG, q, out)
                            val bytes = out.toByteArray()
                            if (bestBytes == null || bytes.size < bestBytes.size) {
                                bestBytes = bytes
                            }
                            if (bytes.size <= TARGET_MAX_JPEG_BYTES) {
                                if (smaller !== finalBitmap) smaller.recycle()
                                break@outer
                            }
                        }
                        if (smaller !== finalBitmap) smaller.recycle()
                    }
                }
                finalBitmap.recycle()

                val finalBytes = bestBytes
                    ?: return@withContext Result.failure(IllegalStateException("Photo compress nahi ho payi"))
                val encoded = Base64.encodeToString(finalBytes, Base64.NO_WRAP)

                if (finalBytes.size > HARD_MAX_JPEG_BYTES || encoded.length > MAX_BASE64_CHARS) {
                    Result.failure(IllegalStateException("Photo bahut badi hai, dobara koshish karein"))
                } else {
                    Result.success(encoded)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim || longest <= 0) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

object FleetCalculator {

    fun computeFleetSummary(
        trucks: List<Truck>,
        expenses: List<TruckExpense>,
        bhadaEntries: List<BhadaEntry>,
        handovers: List<CashHandover>,
        staffList: List<StaffAccess>,
        partners: List<PartnerRecord>,
        withdrawals: List<OwnerWithdrawal>,
        supplierEntries: List<SupplierEntry> = emptyList(),
        dateRange: Pair<String?, String?> = null to null,
        selectedTruckId: String? = null
    ): FleetSummary {
        val scopedTrucks = if (selectedTruckId.isNullOrBlank()) {
            trucks
        } else {
            trucks.filter { it.id == selectedTruckId }
        }
        val scopedExpenses = if (selectedTruckId.isNullOrBlank()) {
            expenses
        } else {
            expenses.filter { it.truckId == selectedTruckId }
        }
        val scopedBhada = if (selectedTruckId.isNullOrBlank()) {
            bhadaEntries
        } else {
            bhadaEntries.filter { it.truckId == selectedTruckId }
        }
        val scopedHandovers = if (selectedTruckId.isNullOrBlank()) {
            handovers
        } else {
            handovers.filter { it.truckId == selectedTruckId }
        }
        val scopedSuppliers = if (selectedTruckId.isNullOrBlank()) {
            supplierEntries
        } else {
            supplierEntries.filter { it.truckId == selectedTruckId }
        }

        val periodExpenses = scopedExpenses.filter { DateUtils.inRange(it.dateIso, dateRange) }
        val periodBhada = scopedBhada.filter { DateUtils.inRange(it.dateIso, dateRange) }
        val periodHandovers = scopedHandovers.filter { DateUtils.inRange(it.dateIso, dateRange) }
        val periodWithdrawals = withdrawals.filter { DateUtils.inRange(it.dateIso, dateRange) }

        val truckStats = scopedTrucks.map { truck ->
            val tCapital = truck.openingCapital.coerceAtLeast(0.0)
            val tBhada = periodBhada.filter { it.truckId == truck.id }.sumOf { it.amount }
            val tExpList = periodExpenses.filter { it.truckId == truck.id }
            val tApproved = tExpList.filter { it.status == ApprovalStatus.APPROVED }
                .sumOf { it.effectiveApprovedAmount() }
            val tPendingList = tExpList.filter { it.status == ApprovalStatus.PENDING }
            val tPool = tCapital + tBhada
            val tRemaining = tPool - tApproved
            TruckStats(
                truck = truck,
                openingCapital = tCapital,
                totalBhada = tBhada,
                totalAvailablePool = tPool,
                totalApprovedExpenses = tApproved,
                remainingBalance = tRemaining,
                pendingExpenseCount = tPendingList.size,
                pendingExpenseAmount = tPendingList.sumOf { it.amount },
                netProfit = tRemaining - tCapital // == tBhada - tApproved
            )
        }

        val totalOpeningCapital = scopedTrucks.sumOf { it.openingCapital.coerceAtLeast(0.0) }
        val totalBhada = periodBhada.sumOf { it.amount }
        val totalAvailablePool = totalOpeningCapital + totalBhada
        val totalApprovedExpenses = periodExpenses
            .filter { it.status == ApprovalStatus.APPROVED }
            .sumOf { it.effectiveApprovedAmount() }
        val remainingBalance = totalAvailablePool - totalApprovedExpenses

        val pendingExpenseList = scopedExpenses.filter { it.status == ApprovalStatus.PENDING }
        val pendingHandoverList = scopedHandovers.filter { it.status == ApprovalStatus.PENDING }
        val pendingSupplierList = scopedSuppliers.filter { it.status == SupplierEntryStatus.PENDING }

        // Staff Cash-in-Hand is always lifetime / running balance across scoped records
        val staffSummaries = computeStaffCashSummaries(
            staffList = staffList,
            bhadaEntries = scopedBhada,
            expenses = scopedExpenses,
            handovers = scopedHandovers
        )

        val totalCashReceivedByOwner = periodHandovers
            .filter { it.status == ApprovalStatus.APPROVED }
            .sumOf { it.amount } +
            periodBhada
                .filter { it.collectedByRole == UserRoles.OWNER }
                .sumOf { it.amount }

        val totalStaffCashInHand = staffSummaries.sumOf { it.cashInHand }
        val totalOwnerNikasi = periodWithdrawals.sumOf { it.amount }

        val scopedPartners = if (selectedTruckId.isNullOrBlank()) {
            partners
        } else {
            partners.filter { it.linkedTruckId.isBlank() || it.linkedTruckId == selectedTruckId }
        }

        val partnerBreakdowns = scopedPartners.map { partner ->
            val isFleetWide = partner.linkedTruckId.isBlank()
            val scopeBhada = if (isFleetWide || !selectedTruckId.isNullOrBlank()) {
                totalBhada
            } else {
                periodBhada.filter { it.truckId == partner.linkedTruckId }.sumOf { it.amount }
            }
            val scopeApprovedExp = if (isFleetWide || !selectedTruckId.isNullOrBlank()) {
                totalApprovedExpenses
            } else {
                periodExpenses
                    .filter { it.truckId == partner.linkedTruckId && it.status == ApprovalStatus.APPROVED }
                    .sumOf { it.effectiveApprovedAmount() }
            }
            val scopeNet = scopeBhada - scopeApprovedExp
            PartnerProfitBreakdown(
                partner = partner,
                scopeBhada = scopeBhada,
                scopeApprovedExpenses = scopeApprovedExp,
                scopeNetProfit = scopeNet,
                partnerProfitShare = scopeNet * (partner.sharePercent / 100.0)
            )
        }

        return FleetSummary(
            totalOpeningCapital = totalOpeningCapital,
            totalBhada = totalBhada,
            totalAvailablePool = totalAvailablePool,
            totalApprovedExpenses = totalApprovedExpenses,
            remainingBalance = remainingBalance,
            pendingExpenseCount = pendingExpenseList.size,
            pendingExpenseAmount = pendingExpenseList.sumOf { it.amount },
            pendingHandoverCount = pendingHandoverList.size,
            pendingHandoverAmount = pendingHandoverList.sumOf { it.amount },
            pendingSupplierCount = pendingSupplierList.size,
            pendingSupplierAmount = pendingSupplierList.sumOf { it.amount },
            netOperatingProfit = remainingBalance - totalOpeningCapital,
            totalCashReceivedByOwner = totalCashReceivedByOwner,
            totalStaffCashInHand = totalStaffCashInHand,
            totalOwnerNikasi = totalOwnerNikasi,
            truckStats = truckStats,
            staffCashSummaries = staffSummaries,
            partnerBreakdowns = partnerBreakdowns
        )
    }

    fun computeStaffCashSummaries(
        staffList: List<StaffAccess>,
        bhadaEntries: List<BhadaEntry>,
        expenses: List<TruckExpense>,
        handovers: List<CashHandover>
    ): List<StaffCashSummary> {
        val knownStaff = linkedMapOf<String, StaffAccess>()
        staffList.forEach { st ->
            knownStaff[st.driverKey()] = st
        }
        // Include any staff email present in historical transactions even if removed
        bhadaEntries.filter { it.collectedByRole == UserRoles.STAFF && it.collectedByEmail.isNotBlank() }
            .forEach { b ->
                val e = b.collectedByEmail.trim().lowercase()
                if (!knownStaff.containsKey(e)) {
                    knownStaff[e] = StaffAccess(email = e, staffName = b.collectedByName, designation = StaffDesignations.DRIVER)
                }
            }
        expenses.filter { it.submittedByRole == UserRoles.STAFF && it.submittedByEmail.isNotBlank() }
            .forEach { ex ->
                val e = ex.submittedByEmail.trim().lowercase()
                if (!knownStaff.containsKey(e)) {
                    knownStaff[e] = StaffAccess(email = e, staffName = ex.submittedByName, designation = StaffDesignations.DRIVER)
                }
            }
        handovers.filter { it.staffEmail.isNotBlank() }
            .forEach { h ->
                val e = h.staffEmail.trim().lowercase()
                if (!knownStaff.containsKey(e)) {
                    knownStaff[e] = StaffAccess(email = e, staffName = h.staffName, designation = StaffDesignations.DRIVER)
                }
            }

        val salaryCandidateExpenses = expenses.filter { exp ->
            exp.status != ApprovalStatus.REJECTED &&
                StaffSalaryTagHelper.isSalaryOrBhattaExpense(exp.expenseName)
        }

        return knownStaff.values.map { staff ->
            val email = staff.email.trim().lowercase()
            val key = staff.driverKey()
            val hasEmail = email.isNotBlank()

            val staffTripEntries = bhadaEntries.filter { b ->
                val drv = b.driverEmail.trim().lowercase()
                when {
                    drv.isNotBlank() && drv == key -> true
                    hasEmail && drv == email -> true
                    hasEmail && drv.isBlank() && b.collectedByEmail.equals(email, ignoreCase = true) -> true
                    else -> false
                }
            }
            val tripCount = staffTripEntries.size
            // Distinct calendar dates: 2 trips on the same day count as 2 trips for commission,
            // but ONLY 1 day for daily Khana/Roti allowance!
            val workingDaysCount = staffTripEntries
                .map { it.dateIso.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .size
            val totalBhadaHandled = staffTripEntries.sumOf { it.amount }

            val nagadCollected = if (hasEmail) {
                bhadaEntries
                    .filter {
                        it.collectedByRole == UserRoles.STAFF &&
                            it.collectedByEmail.equals(email, ignoreCase = true) &&
                            it.collectionType == CollectionTypes.NAGAD_CASH
                    }
                    .sumOf { it.amount }
            } else 0.0

            val staffExpenses = if (hasEmail) {
                expenses.filter {
                    it.submittedByRole == UserRoles.STAFF &&
                        it.submittedByEmail.equals(email, ignoreCase = true)
                }
            } else emptyList()
            val approvedExpPaid = staffExpenses
                .filter { it.status == ApprovalStatus.APPROVED }
                .sumOf { it.effectiveApprovedAmount() }
            val pendingExpAmt = staffExpenses
                .filter { it.status == ApprovalStatus.PENDING }
                .sumOf { it.amount }

            val staffHandovers = if (hasEmail) {
                handovers.filter { it.staffEmail.equals(email, ignoreCase = true) }
            } else emptyList()
            val approvedHandover = staffHandovers
                .filter { it.status == ApprovalStatus.APPROVED }
                .sumOf { it.amount }
            val pendingHandover = staffHandovers
                .filter { it.status == ApprovalStatus.PENDING }
                .sumOf { it.amount }

            val pctCommission = totalBhadaHandled * (staff.commissionPercent.coerceIn(0.0, 100.0) / 100.0)
            val fixedTripRate = staff.fixedTripCommission.coerceAtLeast(0.0)
            val dailyFoodRate = staff.dailyFoodAllowance.coerceAtLeast(0.0)

            val fixedCommissionEarned: Double
            val dailyFoodEarned: Double
            val routeKharchaEarned: Double
            val estimatedSalary: Double

            if (staff.salaryType == SalaryTypes.PER_TRIP) {
                // Per-Trip rate is all-inclusive (roti + commission + trip wage all included)
                val perTripTotal = staffTripEntries.sumOf { trip ->
                    if (trip.driverKharchaAmount > 0.0) trip.driverKharchaAmount else staff.baseSalaryAmount
                }
                fixedCommissionEarned = 0.0
                dailyFoodEarned = 0.0
                routeKharchaEarned = perTripTotal
                estimatedSalary = perTripTotal + pctCommission
            } else {
                // Monthly or Commission driver:
                // - Fixed commission applies to EVERY trip (2 trips in 1 day = 2x commission)
                // - Daily Khana/Roti applies ONCE per unique working date (2 trips in 1 day = 1x khana)
                fixedCommissionEarned = tripCount * fixedTripRate
                dailyFoodEarned = workingDaysCount * dailyFoodRate
                val legacyRouteKharcha = if (fixedTripRate <= 0.0 && dailyFoodRate <= 0.0) {
                    staffTripEntries.sumOf { trip ->
                        if (trip.driverKharchaAmount > 0.0) trip.driverKharchaAmount else staff.defaultRouteKharcha
                    }
                } else 0.0
                routeKharchaEarned = legacyRouteKharcha
                estimatedSalary = staff.baseSalaryAmount +
                    fixedCommissionEarned +
                    dailyFoodEarned +
                    pctCommission +
                    legacyRouteKharcha
            }

            // Match all salary / bhatta payouts already given to this staff member
            val cleanStaffName = staff.staffName.trim()
            val matchedSalaryPayments = salaryCandidateExpenses.filter { exp ->
                val taggedId = StaffSalaryTagHelper.extractStaffId(exp.note)
                when {
                    taggedId.isNotBlank() -> staff.id.isNotBlank() && taggedId == staff.id
                    hasEmail && (exp.note.contains(email, ignoreCase = true) || exp.submittedByEmail.equals(email, ignoreCase = true)) -> true
                    cleanStaffName.length >= 2 && exp.note.contains(cleanStaffName, ignoreCase = true) -> true
                    else -> false
                }
            }.sortedByDescending { it.dateIso }

            val salaryPaidAmount = matchedSalaryPayments.sumOf { it.effectiveApprovedAmount() }
            val salaryRemainingDue = (estimatedSalary - salaryPaidAmount).coerceAtLeast(0.0)

            StaffCashSummary(
                staffId = staff.id,
                staffEmail = email,
                staffName = staff.staffName.ifBlank { email.substringBefore("@").ifBlank { "Staff" } },
                designation = staff.designation,
                status = staff.status,
                salaryType = staff.salaryType,
                baseSalaryAmount = staff.baseSalaryAmount,
                commissionPercent = staff.commissionPercent,
                fixedTripCommission = fixedTripRate,
                dailyFoodAllowance = dailyFoodRate,
                defaultRouteKharcha = staff.defaultRouteKharcha,
                salaryNote = staff.salaryNote,
                tripCount = tripCount,
                workingDaysCount = workingDaysCount,
                totalBhadaHandled = totalBhadaHandled,
                commissionEarned = pctCommission + fixedCommissionEarned,
                fixedCommissionEarned = fixedCommissionEarned,
                dailyFoodEarned = dailyFoodEarned,
                routeKharchaEarned = routeKharchaEarned,
                estimatedSalaryEarned = estimatedSalary,
                salaryPaidAmount = salaryPaidAmount,
                salaryPaidCount = matchedSalaryPayments.size,
                salaryRemainingDue = salaryRemainingDue,
                salaryPayments = matchedSalaryPayments,
                nagadBhadaCollected = nagadCollected,
                approvedExpensesPaid = approvedExpPaid,
                pendingExpensesAmount = pendingExpAmt,
                approvedHandoverGiven = approvedHandover,
                pendingHandoverAmount = pendingHandover,
                cashInHand = nagadCollected - approvedExpPaid - approvedHandover
            )
        }
    }

    fun computeSingleStaffCashSummary(
        staffAccess: StaffAccess,
        fallbackEmail: String,
        fallbackName: String,
        bhadaEntries: List<BhadaEntry>,
        expenses: List<TruckExpense>,
        handovers: List<CashHandover>
    ): StaffCashSummary {
        val normalizedEmail = staffAccess.email.ifBlank { fallbackEmail }.lowercase()
        val normalizedName = staffAccess.staffName.ifBlank { fallbackName }
        val resolvedStaff = staffAccess.copy(email = normalizedEmail, staffName = normalizedName)
        val list = computeStaffCashSummaries(
            staffList = listOf(resolvedStaff),
            bhadaEntries = bhadaEntries,
            expenses = expenses,
            handovers = handovers
        )
        return list.firstOrNull {
            (resolvedStaff.id.isNotBlank() && it.staffId == resolvedStaff.id) ||
                (normalizedEmail.isNotBlank() && it.staffEmail.equals(normalizedEmail, ignoreCase = true))
        }
            ?: StaffCashSummary(
                staffId = staffAccess.id,
                staffEmail = normalizedEmail,
                staffName = normalizedName,
                designation = staffAccess.designation,
                status = staffAccess.status,
                salaryType = staffAccess.salaryType,
                baseSalaryAmount = staffAccess.baseSalaryAmount,
                commissionPercent = staffAccess.commissionPercent,
                fixedTripCommission = staffAccess.fixedTripCommission,
                dailyFoodAllowance = staffAccess.dailyFoodAllowance,
                defaultRouteKharcha = staffAccess.defaultRouteKharcha,
                salaryNote = staffAccess.salaryNote,
                nagadBhadaCollected = 0.0,
                approvedExpensesPaid = 0.0,
                pendingExpensesAmount = 0.0,
                approvedHandoverGiven = 0.0,
                pendingHandoverAmount = 0.0,
                cashInHand = 0.0
            )
    }

    fun filterAuditLedger(
        expenses: List<TruckExpense>,
        bhadaEntries: List<BhadaEntry>,
        handovers: List<CashHandover>,
        supplierEntries: List<SupplierEntry> = emptyList(),
        selectedTruckId: String?,
        selectedStaffEmail: String?,
        selectedPartner: PartnerRecord?,
        selectedExpenseItem: String?,
        selectedStatus: String?, // null or "ALL", else PENDING/APPROVED/EDITED/REJECTED
        dateRange: Pair<String?, String?>
    ): List<AuditLedgerEntry> {
        val effectiveTruckId = when {
            !selectedTruckId.isNullOrBlank() -> selectedTruckId
            selectedPartner != null && selectedPartner.linkedTruckId.isNotBlank() -> selectedPartner.linkedTruckId
            else -> null
        }

        val items = mutableListOf<AuditLedgerEntry>()

        // Expenses
        expenses.forEach { exp ->
            if (!DateUtils.inRange(exp.dateIso, dateRange)) return@forEach
            if (effectiveTruckId != null && exp.truckId != effectiveTruckId) return@forEach
            if (!selectedStaffEmail.isNullOrBlank() &&
                !exp.submittedByEmail.equals(selectedStaffEmail, ignoreCase = true)
            ) return@forEach
            if (!selectedExpenseItem.isNullOrBlank() &&
                !exp.expenseName.equals(selectedExpenseItem, ignoreCase = true)
            ) return@forEach
            if (!selectedStatus.isNullOrBlank() && selectedStatus != "ALL" && exp.status != selectedStatus) {
                return@forEach
            }
            items.add(AuditLedgerEntry.ExpenseEntry(exp))
        }

        // If filtering by specific expense item, skip bhada, handovers & supplier entries
        if (selectedExpenseItem.isNullOrBlank()) {
            // Bhada entries are always treated as APPROVED/active entries
            if (selectedStatus.isNullOrBlank() || selectedStatus == "ALL" || selectedStatus == ApprovalStatus.APPROVED) {
                bhadaEntries.forEach { bhada ->
                    if (!DateUtils.inRange(bhada.dateIso, dateRange)) return@forEach
                    if (effectiveTruckId != null && bhada.truckId != effectiveTruckId) return@forEach
                    if (!selectedStaffEmail.isNullOrBlank() &&
                        !bhada.collectedByEmail.equals(selectedStaffEmail, ignoreCase = true)
                    ) return@forEach
                    items.add(AuditLedgerEntry.BhadaItem(bhada))
                }
            }

            // Cash Handovers
            handovers.forEach { handover ->
                if (!DateUtils.inRange(handover.dateIso, dateRange)) return@forEach
                if (effectiveTruckId != null && handover.truckId.isNotBlank() && handover.truckId != effectiveTruckId) {
                    return@forEach
                }
                if (!selectedStaffEmail.isNullOrBlank() &&
                    !handover.staffEmail.equals(selectedStaffEmail, ignoreCase = true)
                ) return@forEach
                if (!selectedStatus.isNullOrBlank() && selectedStatus != "ALL" && handover.status != selectedStatus) {
                    return@forEach
                }
                items.add(AuditLedgerEntry.HandoverItem(handover))
            }

            // Supplier Hisab Entries (skip when filtering by a specific Staff email)
            if (selectedStaffEmail.isNullOrBlank()) {
                supplierEntries.forEach { se ->
                    if (!DateUtils.inRange(se.dateIso, dateRange)) return@forEach
                    if (effectiveTruckId != null && se.truckId.isNotBlank() && se.truckId != effectiveTruckId) {
                        return@forEach
                    }
                    if (!selectedStatus.isNullOrBlank() && selectedStatus != "ALL" && se.status != selectedStatus) {
                        return@forEach
                    }
                    items.add(AuditLedgerEntry.SupplierItem(se))
                }
            }
        }

        return items.sortedWith(
            compareByDescending<AuditLedgerEntry> { it.dateIso }
                .thenByDescending { it.sortMillis }
        )
    }
}

object StaffSalaryTagHelper {
    private val TAG_REGEX = Regex("""\[STAFF:([^\]]+)\]""")

    fun encodeTag(staffId: String): String =
        if (staffId.isBlank()) "" else "[STAFF:${staffId.trim()}]"

    fun buildSalaryNote(staffName: String, staffId: String, suffix: String = "सैलरी"): String {
        val cleanName = staffName.trim()
        val tag = encodeTag(staffId)
        val base = if (suffix.isNotBlank()) "$cleanName • $suffix" else cleanName
        return if (tag.isNotBlank()) "$base $tag" else base
    }

    fun extractStaffId(note: String): String =
        TAG_REGEX.find(note)?.groupValues?.getOrNull(1)?.trim().orEmpty()

    fun stripTag(note: String): String =
        note.replace(TAG_REGEX, "").replace(Regex("\\s{2,}"), " ").trim()

    fun isSalaryOrBhattaExpense(expenseName: String): Boolean {
        val lower = expenseName.trim().lowercase(Locale.US)
        return lower == "driver salary" ||
            lower == "driver bhatta" ||
            lower.contains("salary") ||
            lower.contains("bhatta") ||
            lower.contains("सैलरी") ||
            lower.contains("भत्ता") ||
            lower.contains("खाना") ||
            lower.contains("खुराकी")
    }
}

