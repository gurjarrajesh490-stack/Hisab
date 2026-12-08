package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max

data class LivePhotoStampData(
    val dateTimeText: String,
    val locationLine: String,
    val coordinatesLine: String,
    val hasGps: Boolean
)

object LivePhotoStampHelper {

    fun formatCurrentDateTime(): String {
        val fmt = SimpleDateFormat("dd MMM yyyy  |  hh:mm:ss a", Locale.ENGLISH)
        return fmt.format(Date())
    }

    suspend fun captureStampData(context: Context): LivePhotoStampData = withContext(Dispatchers.IO) {
        val dateTimeText = formatCurrentDateTime()
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            return@withContext LivePhotoStampData(
                dateTimeText = dateTimeText,
                locationLine = "Location permission off (Allow Location for GPS)",
                coordinatesLine = "",
                hasGps = false
            )
        }

        val location = fetchBestLocation(context)
        if (location == null) {
            return@withContext LivePhotoStampData(
                dateTimeText = dateTimeText,
                locationLine = "GPS signal unavailable (Turn ON phone Location)",
                coordinatesLine = "",
                hasGps = false
            )
        }

        val coords = String.format(Locale.US, "Lat %.5f, Lng %.5f", location.latitude, location.longitude)
        val addressLine = resolveReadableAddress(context, location.latitude, location.longitude)
            ?: "GPS Verified Location"

        LivePhotoStampData(
            dateTimeText = dateTimeText,
            locationLine = addressLine,
            coordinatesLine = coords,
            hasGps = true
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchBestLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        // First try to get a fresh current fix on API 30+ (with short 3.2s timeout so UX stays fast)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val providersToTry = listOf(
                LocationManager.FUSED_PROVIDER,
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER
            )
            for (provider in providersToTry) {
                val enabled = try {
                    lm.isProviderEnabled(provider)
                } catch (_: Exception) {
                    false
                }
                if (!enabled) continue

                val fresh = withTimeoutOrNull(3_200L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        try {
                            lm.getCurrentLocation(
                                provider,
                                signal,
                                context.mainExecutor
                            ) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }

        // Fallback to best last known location across all enabled/available providers
        val candidates = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            try {
                lm.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            }
        }

        return candidates.maxByOrNull { it.time }
    }

    private suspend fun resolveReadableAddress(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.ENGLISH)

        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(2_500L) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(latitude, longitude, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            } catch (_: Exception) {
                null
            }
        }

        if (address == null) return null

        val parts = linkedSetOf<String>()
        address.thoroughfare?.takeIf { it.isNotBlank() && !it.equals("Unnamed Road", true) }?.let { parts.add(it) }
        address.subLocality?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        address.locality?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        address.subAdminArea?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        address.adminArea?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        address.postalCode?.takeIf { it.isNotBlank() }?.let { parts.add(it) }

        return parts.take(4).joinToString(", ").ifBlank {
            address.getAddressLine(0)?.take(90)
        }
    }

    fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }

        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } catch (_: Exception) {
            bitmap
        }
    }

    fun drawLiveProofWatermark(
        source: Bitmap,
        titleTag: String,
        truckNumber: String,
        stamp: LivePhotoStampData
    ): Bitmap {
        val mutable = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val w = mutable.width.toFloat()
        val h = mutable.height.toFloat()

        val scale = (w / 720f).coerceIn(0.68f, 1.35f)
        val padH = 18f * scale
        val padV = 14f * scale
        val outerMargin = 14f * scale

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = 21f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(2f * scale, 0f, 1f, Color.BLACK)
        }
        val dateTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(2f * scale, 0f, 1f, Color.BLACK)
        }
        val locationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0F2FE")
            textSize = 19f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            setShadowLayer(2f * scale, 0f, 1f, Color.BLACK)
        }
        val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 17f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val maxTextWidth = (w - outerMargin * 2f - padH * 2f - 10f * scale).coerceAtLeast(180f)
        val headerLine = buildString {
            append("LIVE CAMERA")
            if (titleTag.isNotBlank()) append("  •  ").append(titleTag)
            if (truckNumber.isNotBlank()) append("  •  ").append(truckNumber)
        }
        val headerLines = wrapText(headerLine, headerPaint, maxTextWidth, maxLines = 1)
        val dtLines = wrapText("Time: ${stamp.dateTimeText}", dateTimePaint, maxTextWidth, maxLines = 1)
        val locLines = wrapText("Loc: ${stamp.locationLine}", locationPaint, maxTextWidth, maxLines = 2)
        val coordLines = if (stamp.coordinatesLine.isNotBlank()) {
            wrapText("GPS: ${stamp.coordinatesLine}", coordPaint, maxTextWidth, maxLines = 1)
        } else {
            emptyList()
        }

        val lineGap = 6f * scale
        val headerH = headerPaint.fontSpacing * headerLines.size
        val dtH = dateTimePaint.fontSpacing * dtLines.size
        val locH = locationPaint.fontSpacing * locLines.size
        val coordH = if (coordLines.isNotEmpty()) coordPaint.fontSpacing * coordLines.size + lineGap else 0f

        val boxHeight = padV * 2f + headerH + lineGap + dtH + lineGap + locH + coordH
        val boxTop = max(outerMargin, h - boxHeight - outerMargin)
        val boxRect = RectF(outerMargin, boxTop, w - outerMargin, h - outerMargin)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(214, 11, 19, 36) // Deep Slate translucent glass
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 245, 158, 11) // Highway Amber border
            style = Paint.Style.STROKE
            strokeWidth = 2f * scale
        }
        val accentStripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            style = Paint.Style.FILL
        }

        val cornerRadius = 14f * scale
        canvas.drawRoundRect(boxRect, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(boxRect, cornerRadius, cornerRadius, borderPaint)

        // Left amber accent strip
        val stripRect = RectF(
            boxRect.left + 8f * scale,
            boxRect.top + 10f * scale,
            boxRect.left + 13f * scale,
            boxRect.bottom - 10f * scale
        )
        canvas.drawRoundRect(stripRect, 4f * scale, 4f * scale, accentStripPaint)

        val textX = boxRect.left + padH + 6f * scale
        var cursorY = boxRect.top + padV

        headerLines.forEach { line ->
            cursorY += -headerPaint.ascent()
            canvas.drawText(line, textX, cursorY, headerPaint)
            cursorY += headerPaint.descent()
        }
        cursorY += lineGap

        dtLines.forEach { line ->
            cursorY += -dateTimePaint.ascent()
            canvas.drawText(line, textX, cursorY, dateTimePaint)
            cursorY += dateTimePaint.descent()
        }
        cursorY += lineGap

        locLines.forEach { line ->
            cursorY += -locationPaint.ascent()
            canvas.drawText(line, textX, cursorY, locationPaint)
            cursorY += locationPaint.descent()
        }

        if (coordLines.isNotEmpty()) {
            cursorY += lineGap
            coordLines.forEach { line ->
                cursorY += -coordPaint.ascent()
                canvas.drawText(line, textX, cursorY, coordPaint)
                cursorY += coordPaint.descent()
            }
        }

        return mutable
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        if (text.isBlank()) return emptyList()
        val words = text.trim().split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = ""

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current)
                    if (lines.size >= maxLines) break
                    current = word
                } else {
                    lines.add(ellipsize(word, paint, maxWidth))
                    if (lines.size >= maxLines) break
                    current = ""
                }
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(ellipsize(current, paint, maxWidth))
        } else if (lines.size == maxLines && current.isNotEmpty()) {
            val lastIdx = lines.lastIndex
            if (!lines[lastIdx].endsWith("...") && lines[lastIdx] != current) {
                lines[lastIdx] = ellipsize(lines[lastIdx], paint, maxWidth)
            }
        }
        return lines
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "..."
    }
}
