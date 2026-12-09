package com.example.util

import com.example.model.StaffAccess
import com.example.model.Truck

/**
 * Encodes and resolves a Driver's assigned Truck inside StaffAccess.salaryNote
 * (format: "[GAADI:RJ32GE9192] <optional note>") so zero Firestore schema or rules changes are required.
 * Also provides clean payment-mode tagging (Cash vs PhonePe/UPI) for Driver Bhada entries.
 */
object DriverTruckCodec {

    private val TRUCK_TAG_REGEX = Regex("\\[GAADI:([^\\]]+)\\]\\s*", RegexOption.IGNORE_CASE)
    private val PAYMENT_MODE_TAG_REGEX = Regex("\\[(PhonePe / UPI|नकद Cash)\\]\\s*", RegexOption.IGNORE_CASE)

    fun encode(assignedTruckNumber: String, plainNote: String): String {
        val cleanTruck = assignedTruckNumber.trim().uppercase()
        val cleanNote = cleanDisplayNote(plainNote)
        return when {
            cleanTruck.isNotBlank() && cleanNote.isNotBlank() -> "[GAADI:$cleanTruck] $cleanNote"
            cleanTruck.isNotBlank() -> "[GAADI:$cleanTruck]"
            else -> cleanNote
        }.take(240)
    }

    fun extractAssignedTruckNumber(rawSalaryNote: String): String {
        val match = TRUCK_TAG_REGEX.find(rawSalaryNote) ?: return ""
        return match.groupValues.getOrNull(1)?.trim()?.uppercase().orEmpty()
    }

    fun cleanDisplayNote(rawSalaryNote: String): String {
        return rawSalaryNote.replace(TRUCK_TAG_REGEX, "").trim()
    }

    /**
     * Resolves the single truck assigned to this Driver:
     * 1. Explicit [GAADI:<truckNumber>] tag set by Owner in StaffAccess.salaryNote
     * 2. Truck whose driverName matches staffAccess.staffName
     * 3. If the fleet only has 1 truck, return that truck automatically
     */
    fun resolveAssignedTruck(staffAccess: StaffAccess, trucks: List<Truck>): Truck? {
        if (trucks.isEmpty()) return null

        val tagged = extractAssignedTruckNumber(staffAccess.salaryNote)
        if (tagged.isNotBlank()) {
            val normalizedTag = tagged.replace(" ", "")
            trucks.firstOrNull {
                it.truckNumber.replace(" ", "").equals(normalizedTag, ignoreCase = true)
            }?.let { return it }
        }

        val staffNameClean = staffAccess.staffName.trim()
        if (staffNameClean.length >= 2) {
            trucks.firstOrNull {
                val dn = it.driverName.trim()
                dn.isNotBlank() && (
                    dn.equals(staffNameClean, ignoreCase = true) ||
                        dn.contains(staffNameClean, ignoreCase = true) ||
                        staffNameClean.contains(dn, ignoreCase = true)
                    )
            }?.let { return it }
        }

        if (trucks.size == 1) return trucks.first()
        return null
    }

    fun tagBhadaPaymentMode(routeNote: String, isPhonePeUpi: Boolean): String {
        val cleaned = routeNote.replace(PAYMENT_MODE_TAG_REGEX, "").trim()
        val tag = if (isPhonePeUpi) "[PhonePe / UPI]" else "[नकद Cash]"
        return if (cleaned.isNotBlank()) "$tag $cleaned" else tag
    }

    fun isPhonePeUpiBhada(routeNote: String): Boolean {
        val lower = routeNote.lowercase()
        return lower.contains("phonepe") || lower.contains("phone pe") || lower.contains("upi")
    }

    fun stripPaymentModeTag(routeNote: String): String {
        return routeNote.replace(PAYMENT_MODE_TAG_REGEX, "").trim()
    }
}
