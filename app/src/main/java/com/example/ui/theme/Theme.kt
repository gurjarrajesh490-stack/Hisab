package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class TruckSemanticColors(
    val profit: Color,
    val profitContainer: Color,
    val onProfitContainer: Color,
    val kharcha: Color,
    val kharchaContainer: Color,
    val onKharchaContainer: Color,
    val fastag: Color,
    val fastagContainer: Color,
    val onFastagContainer: Color,
    val amberAccent: Color,
    val amberContainer: Color,
    val onAmberContainer: Color,
    val heroStart: Color,
    val heroEnd: Color
)

private val LightSemanticColors = TruckSemanticColors(
    profit = ProfitEmerald,
    profitContainer = ProfitEmeraldContainer,
    onProfitContainer = OnProfitEmeraldContainer,
    kharcha = KharchaCrimson,
    kharchaContainer = KharchaCrimsonContainer,
    onKharchaContainer = OnKharchaCrimsonContainer,
    fastag = FastagTeal,
    fastagContainer = FastagTealContainer,
    onFastagContainer = OnFastagTealContainer,
    amberAccent = SaffronAmber,
    amberContainer = SaffronContainer,
    onAmberContainer = OnSaffronContainer,
    heroStart = HighwayNavy,
    heroEnd = HighwayNavyLight
)

private val DarkSemanticColors = TruckSemanticColors(
    profit = DarkTertiary,
    profitContainer = DarkTertiaryContainer,
    onProfitContainer = Color(0xFFA7F3D0),
    kharcha = DarkError,
    kharchaContainer = DarkErrorContainer,
    onKharchaContainer = Color(0xFFFECACA),
    fastag = DarkSecondary,
    fastagContainer = DarkSecondaryContainer,
    onFastagContainer = Color(0xFFBAE6FD),
    amberAccent = SaffronBright,
    amberContainer = DarkPrimaryContainer,
    onAmberContainer = DarkOnPrimaryContainer,
    heroStart = Color(0xFF0F1D3A),
    heroEnd = Color(0xFF1B335E)
)

val LocalTruckSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = HighwayNavy,
    onPrimary = Color.White,
    primaryContainer = SaffronContainer,
    onPrimaryContainer = OnSaffronContainer,
    secondary = FastagTeal,
    onSecondary = Color.White,
    secondaryContainer = FastagTealContainer,
    onSecondaryContainer = OnFastagTealContainer,
    tertiary = ProfitEmerald,
    onTertiary = Color.White,
    tertiaryContainer = ProfitEmeraldContainer,
    onTertiaryContainer = OnProfitEmeraldContainer,
    error = KharchaCrimson,
    onError = Color.White,
    errorContainer = KharchaCrimsonContainer,
    onErrorContainer = OnKharchaCrimsonContainer,
    background = LedgerPaper,
    onBackground = InkPrimary,
    surface = LedgerSurface,
    onSurface = InkPrimary,
    surfaceVariant = LedgerSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = Color(0xFFF1F4FA),
    surfaceContainerHigh = Color(0xFFEAEFF7),
    outline = LedgerOutline,
    outlineVariant = LedgerOutlineSubtle
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = Color(0xFF00273B),
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF00281C),
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = DarkError,
    onError = Color(0xFF450A0A),
    errorContainer = DarkErrorContainer,
    onErrorContainer = Color(0xFFFECACA),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF070A12),
    surfaceContainerLow = Color(0xFF0F1522),
    surfaceContainer = Color(0xFF141C2B),
    surfaceContainerHigh = Color(0xFF1B263B),
    outline = DarkOutline,
    outlineVariant = Color(0xFF202E46)
)

val TruckShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun TruckHisabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalTruckSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = TruckShapes,
            content = content
        )
    }
}
