package com.example.util

/**
 * Encodes and decodes Loading Location ("लोडिंग स्थान") and Unloading Location ("अनलोडिंग स्थान")
 * cleanly inside BhadaEntry.routeNote so existing Firestore rules and records stay 100% compatible.
 */
object RouteLocationCodec {

    data class DecodedRoute(
        val loadingLocation: String,
        val unloadingLocation: String,
        val extraNote: String
    )

    private val ARROW_REGEX = Regex("\\s*(?:→|->|to|से)\\s*", RegexOption.IGNORE_CASE)

    fun encode(
        loadingLocation: String,
        unloadingLocation: String,
        extraNote: String = ""
    ): String {
        val load = loadingLocation.trim()
        val unload = unloadingLocation.trim()
        val note = extraNote.trim()

        val routePart = when {
            load.isNotBlank() && unload.isNotBlank() -> "$load → $unload"
            load.isNotBlank() -> "लोडिंग: $load"
            unload.isNotBlank() -> "अनलोडिंग: $unload"
            else -> ""
        }

        return when {
            routePart.isNotBlank() && note.isNotBlank() && !note.contains(routePart, ignoreCase = true) ->
                "$routePart | $note"
            routePart.isNotBlank() -> routePart
            else -> note
        }.take(200)
    }

    fun decode(rawRouteNote: String): DecodedRoute {
        val cleaned = rawRouteNote
            .replace("[पुराना हिसाब]", "")
            .trim()
        if (cleaned.isBlank()) {
            return DecodedRoute("", "", "")
        }

        // Split optional "| extraNote"
        val segments = cleaned.split("|", limit = 2)
        val primary = segments[0].trim()
        val extra = segments.getOrNull(1)?.trim().orEmpty()

        // Check explicit "Load → Unload" or "Load -> Unload"
        if (primary.contains("→") || primary.contains("->")) {
            val parts = primary.split(Regex("\\s*(?:→|->)\\s*"), limit = 2)
            val l = parts.getOrNull(0)?.removePrefix("लोडिंग:")?.trim().orEmpty()
            val u = parts.getOrNull(1)?.removePrefix("अनलोडिंग:")?.trim().orEmpty()
            return DecodedRoute(l.take(60), u.take(60), extra)
        }

        // Check explicit prefixes
        if (primary.startsWith("लोडिंग:", ignoreCase = true)) {
            val l = primary.removePrefix("लोडिंग:").trim()
            return DecodedRoute(l.take(60), "", extra)
        }
        if (primary.startsWith("अनलोडिंग:", ignoreCase = true)) {
            val u = primary.removePrefix("अनलोडिंग:").trim()
            return DecodedRoute("", u.take(60), extra)
        }

        // Check "City1 - City2" (only when it doesn't look like a material/tons summary)
        val looksLikeWeightSummary = primary.contains("टन") || primary.contains("×") || primary.contains("₹")
        if (!looksLikeWeightSummary && primary.contains(" - ")) {
            val parts = primary.split(" - ", limit = 2)
            return DecodedRoute(parts[0].trim().take(60), parts.getOrNull(1)?.trim().orEmpty().take(60), extra)
        }

        // If it looks like a single place name (not weight/material summary), treat as loading/route location
        if (!looksLikeWeightSummary && primary.length <= 45) {
            return DecodedRoute(primary, "", extra)
        }

        return DecodedRoute("", "", cleaned)
    }
}
