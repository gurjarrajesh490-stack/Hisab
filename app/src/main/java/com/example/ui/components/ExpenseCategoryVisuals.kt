package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddRoad
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rich visual identity (gradient + crisp icon/custom vector logo) for every truck expense category.
 * Used across both OwnerExpenseHubDialog and ExpenseCategoryPickerDialog for 1-glance recognition.
 */
fun expenseGradientFor(canonicalName: String): Pair<Color, Color> = when {
    canonicalName.contains("Diesel", ignoreCase = true) -> Color(0xFFEA580C) to Color(0xFFF59E0B)
    canonicalName.contains("Tyre", ignoreCase = true) ||
        canonicalName.contains("Puncture", ignoreCase = true) -> Color(0xFF1E3A8A) to Color(0xFF3B82F6)
    canonicalName.contains("FASTag", ignoreCase = true) ||
        canonicalName.contains("Toll", ignoreCase = true) -> Color(0xFF0F766E) to Color(0xFF14B8A6)
    canonicalName.contains("Driver Bhatta", ignoreCase = true) -> Color(0xFF7C3AED) to Color(0xFFA855F7)
    canonicalName.contains("Driver Salary", ignoreCase = true) ||
        canonicalName.contains("Driver", ignoreCase = true) ||
        canonicalName.contains("Cleaner", ignoreCase = true) -> Color(0xFF4338CA) to Color(0xFF6366F1)
    canonicalName.contains("Urea", ignoreCase = true) ||
        canonicalName.contains("DEF", ignoreCase = true) -> Color(0xFF0284C7) to Color(0xFF38BDF8)
    canonicalName.contains("Engine Oil", ignoreCase = true) ||
        canonicalName.contains("Oil", ignoreCase = true) -> Color(0xFFB45309) to Color(0xFFF59E0B)
    canonicalName.contains("Grease", ignoreCase = true) -> Color(0xFF78350F) to Color(0xFFD97706)
    canonicalName.contains("Repair", ignoreCase = true) -> Color(0xFF2563EB) to Color(0xFF60A5FA)
    canonicalName.contains("Spare", ignoreCase = true) -> Color(0xFF334155) to Color(0xFF64748B)
    canonicalName.contains("Battery", ignoreCase = true) -> Color(0xFF15803D) to Color(0xFF22C55E)
    canonicalName.contains("Chai", ignoreCase = true) ||
        canonicalName.contains("Tea", ignoreCase = true) ||
        canonicalName.contains("Khuraki", ignoreCase = true) ||
        canonicalName.contains("Food", ignoreCase = true) -> Color(0xFFDB2777) to Color(0xFFF472B6)
    canonicalName.contains("Wash", ignoreCase = true) -> Color(0xFF0891B2) to Color(0xFF22D3EE)
    canonicalName.contains("Police", ignoreCase = true) -> Color(0xFF991B1B) to Color(0xFFEF4444)
    canonicalName.contains("RTO", ignoreCase = true) -> Color(0xFFC2410C) to Color(0xFFFB923C)
    canonicalName.contains("Challan", ignoreCase = true) -> Color(0xFFDC2626) to Color(0xFFF87171)
    canonicalName.contains("Insurance", ignoreCase = true) -> Color(0xFF047857) to Color(0xFF10B981)
    canonicalName.contains("EMI", ignoreCase = true) -> Color(0xFF065F46) to Color(0xFF0D9488)
    canonicalName.contains("Permit", ignoreCase = true) -> Color(0xFF6D28D9) to Color(0xFF8B5CF6)
    canonicalName.contains("Road Tax", ignoreCase = true) -> Color(0xFF115E59) to Color(0xFF2DD4BF)
    canonicalName.contains("Fitness", ignoreCase = true) -> Color(0xFF3F6212) to Color(0xFF84CC16)
    canonicalName.contains("Broker", ignoreCase = true) ||
        canonicalName.contains("Commission", ignoreCase = true) -> Color(0xFF9333EA) to Color(0xFFC084FC)
    canonicalName.contains("Loading", ignoreCase = true) ||
        canonicalName.contains("Unloading", ignoreCase = true) ||
        canonicalName.contains("Kanta", ignoreCase = true) -> Color(0xFF059669) to Color(0xFF34D399)
    canonicalName.contains("Parking", ignoreCase = true) -> Color(0xFF4F46E5) to Color(0xFF818CF8)
    else -> Color(0xFF0369A1) to Color(0xFF38BDF8)
}

fun expenseIconFor(canonicalName: String): ImageVector = when {
    canonicalName.contains("Diesel", ignoreCase = true) -> Icons.Filled.LocalGasStation
    canonicalName.contains("FASTag", ignoreCase = true) ||
        canonicalName.contains("Toll", ignoreCase = true) -> Icons.Filled.Toll
    canonicalName.contains("Driver", ignoreCase = true) ||
        canonicalName.contains("Cleaner", ignoreCase = true) -> Icons.Filled.Person
    canonicalName.contains("Urea", ignoreCase = true) ||
        canonicalName.contains("DEF", ignoreCase = true) -> Icons.Filled.WaterDrop
    canonicalName.contains("Engine Oil", ignoreCase = true) ||
        canonicalName.contains("Oil", ignoreCase = true) -> Icons.Filled.OilBarrel
    canonicalName.contains("Grease", ignoreCase = true) -> Icons.Filled.Opacity
    canonicalName.contains("Repair", ignoreCase = true) -> Icons.Filled.Build
    canonicalName.contains("Spare", ignoreCase = true) -> Icons.Filled.Settings
    canonicalName.contains("Battery", ignoreCase = true) -> Icons.Filled.BatteryChargingFull
    canonicalName.contains("Chai", ignoreCase = true) ||
        canonicalName.contains("Tea", ignoreCase = true) -> Icons.Filled.LocalCafe
    canonicalName.contains("Khuraki", ignoreCase = true) ||
        canonicalName.contains("Food", ignoreCase = true) -> Icons.Filled.Restaurant
    canonicalName.contains("Wash", ignoreCase = true) -> Icons.Filled.LocalCarWash
    canonicalName.contains("Police", ignoreCase = true) -> Icons.Filled.LocalPolice
    canonicalName.contains("RTO", ignoreCase = true) -> Icons.Filled.Traffic
    canonicalName.contains("Challan", ignoreCase = true) -> Icons.Filled.Gavel
    canonicalName.contains("Insurance", ignoreCase = true) -> Icons.Filled.VerifiedUser
    canonicalName.contains("EMI", ignoreCase = true) -> Icons.Filled.AccountBalance
    canonicalName.contains("Permit", ignoreCase = true) -> Icons.Filled.WorkspacePremium
    canonicalName.contains("Road Tax", ignoreCase = true) -> Icons.Filled.AddRoad
    canonicalName.contains("Fitness", ignoreCase = true) -> Icons.Filled.TaskAlt
    canonicalName.contains("Broker", ignoreCase = true) ||
        canonicalName.contains("Commission", ignoreCase = true) -> Icons.Filled.Handshake
    canonicalName.contains("Loading", ignoreCase = true) ||
        canonicalName.contains("Unloading", ignoreCase = true) ||
        canonicalName.contains("Kanta", ignoreCase = true) -> Icons.Filled.LocalShipping
    canonicalName.contains("Parking", ignoreCase = true) -> Icons.Filled.LocalParking
    else -> Icons.Filled.ReceiptLong
}

/**
 * Glossy squircle logo badge for an expense category.
 * Uses a custom crisp Truck Tyre vector for "Tyre", Person + Rupee mini-tag for "Driver Salary",
 * Fuel Pump for "Diesel", Person for "Driver Bhatta", etc.
 */
@Composable
fun ExpenseCategoryLogoBox(
    canonicalName: String,
    contentDescription: String,
    highlighted: Boolean = false,
    boxSize: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val (gradStart, gradEnd) = expenseGradientFor(canonicalName)
    val isTyre = canonicalName.contains("Tyre", ignoreCase = true) ||
        canonicalName.contains("Puncture", ignoreCase = true)
    val isDriverSalary = canonicalName.contains("Driver Salary", ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) Color(0xFFFDE68A) else gradEnd.copy(alpha = 0.65f)
        ),
        shadowElevation = if (highlighted) 5.dp else 2.dp,
        modifier = modifier
            .size(boxSize)
            .background(
                brush = Brush.linearGradient(
                    if (highlighted) listOf(gradStart, gradEnd)
                    else listOf(gradStart.copy(alpha = 0.92f), gradEnd.copy(alpha = 0.80f))
                ),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                isTyre -> {
                    TruckTyreVectorLogo(modifier = Modifier.size(iconSize + 2.dp))
                }
                isDriverSalary -> {
                    // Person (Aadmi) + golden ₹ badge so Driver Salary clearly stands apart from Driver Bhatta
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = contentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(iconSize)
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF59E0B),
                        border = BorderStroke(1.dp, Color(0xFF0F172A)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(15.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "₹",
                                fontSize = 9.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }
                }
                else -> {
                    Icon(
                        imageVector = expenseIconFor(canonicalName),
                        contentDescription = contentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }
    }
}

/**
 * Unmistakable custom Truck Tyre wheel graphic (outer rubber treads, sidewall, rim & lug spokes).
 */
@Composable
private fun TruckTyreVectorLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val maxR = size.minDimension / 2f

        // Outer tyre tread notches (12 rugged lugs)
        val treadOuter = maxR * 0.96f
        val treadInner = maxR * 0.78f
        for (i in 0 until 12) {
            val angle = (i * 30.0) * PI / 180.0
            val sx = cx + (treadInner * cos(angle)).toFloat()
            val sy = cy + (treadInner * sin(angle)).toFloat()
            val ex = cx + (treadOuter * cos(angle)).toFloat()
            val ey = cy + (treadOuter * sin(angle)).toFloat()
            drawLine(
                color = Color.White,
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = maxR * 0.16f,
                cap = StrokeCap.Round
            )
        }

        // Solid rubber tyre ring
        drawCircle(
            color = Color(0xFF0F172A),
            radius = maxR * 0.82f,
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = maxR * 0.72f,
            center = center,
            style = Stroke(width = maxR * 0.24f)
        )

        // Inner metallic wheel rim
        drawCircle(
            color = Color(0xFF1E3A8A),
            radius = maxR * 0.44f,
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = maxR * 0.40f,
            center = center,
            style = Stroke(width = maxR * 0.09f)
        )

        // 5 wheel spokes + center hub
        for (i in 0 until 5) {
            val angle = (i * 72.0 - 90.0) * PI / 180.0
            val ex = cx + (maxR * 0.38f * cos(angle)).toFloat()
            val ey = cy + (maxR * 0.38f * sin(angle)).toFloat()
            drawLine(
                color = Color.White,
                start = center,
                end = Offset(ex, ey),
                strokeWidth = maxR * 0.09f,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = Color.White,
            radius = maxR * 0.14f,
            center = center
        )
    }
}
