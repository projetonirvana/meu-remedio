package com.projetonirvana.meuremedio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.projetonirvana.meuremedio.data.ThemeMode

/** Cores de status e das pessoas, que o Material 3 não tem. */
@Immutable
data class ExtraColors(
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val neutral: Color,
    val neutralSoft: Color,
    /** Cor de destaque e fundo suave de cada pessoa, na ordem das amostras do cadastro. */
    val people: List<Pair<Color, Color>>,
    val frame: Color,
    val alarmBackground: Color,
    val alarmOnBackground: Color,
    val alarmSubtle: Color,
    val alarmRing: Color,
    val alarmButton: Color,
    val alarmOnButton: Color,
)

private val LightExtra = ExtraColors(
    ok = Color(0xFF166534), okSoft = Color(0xFFDAF1E1),
    warn = Color(0xFF9A4A06), warnSoft = Color(0xFFFCEAD2),
    danger = Color(0xFFB42318), dangerSoft = Color(0xFFFCE3DF),
    neutral = Color(0xFF55645F), neutralSoft = Color(0xFFE9F0EE),
    people = listOf(
        Color(0xFF1D4ED8) to Color(0xFFDCE7FD),
        Color(0xFFB23A0A) to Color(0xFFFCE6D8),
        Color(0xFF6D28D9) to Color(0xFFEBE1FD),
        Color(0xFFBE185D) to Color(0xFFFBE0EC),
        Color(0xFF0E7490) to Color(0xFFD5F0F5),
        Color(0xFF4D7C0F) to Color(0xFFE3F1CF),
    ),
    frame = Color(0xFFD9E3E0),
    alarmBackground = Color(0xFF0F766E), alarmOnBackground = Color.White,
    alarmSubtle = Color(0xFFCDEDE8), alarmRing = Color(0xFF1A8A80),
    alarmButton = Color.White, alarmOnButton = Color(0xFF0B5C55),
)

private val DarkExtra = ExtraColors(
    ok = Color(0xFF6FD18F), okSoft = Color(0xFF153221),
    warn = Color(0xFFF3A95B), warnSoft = Color(0xFF3A2913),
    danger = Color(0xFFF59084), dangerSoft = Color(0xFF3D1D19),
    neutral = Color(0xFF9EAFAA), neutralSoft = Color(0xFF1E2A27),
    people = listOf(
        Color(0xFF8DB0F7) to Color(0xFF1B2A48),
        Color(0xFFF59B6B) to Color(0xFF3D2316),
        Color(0xFFB69BF5) to Color(0xFF2C2147),
        Color(0xFFF28CB8) to Color(0xFF3F1D2E),
        Color(0xFF5CC8DF) to Color(0xFF123540),
        Color(0xFFA3CF5E) to Color(0xFF24321A),
    ),
    frame = Color(0xFF2A3734),
    alarmBackground = Color(0xFF0B2421), alarmOnBackground = Color(0xFFE6EFEC),
    alarmSubtle = Color(0xFF9FD3CB), alarmRing = Color(0xFF15403B),
    alarmButton = Color(0xFF34B3A4), alarmOnButton = Color(0xFF04201C),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0F766E), onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EDE9), onPrimaryContainer = Color(0xFF0B5C55),
    secondary = Color(0xFF0F766E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3EDE9), onSecondaryContainer = Color(0xFF0B5C55),
    background = Color(0xFFF3F6F5), onBackground = Color(0xFF13201D),
    surface = Color(0xFFF3F6F5), onSurface = Color(0xFF13201D),
    surfaceVariant = Color(0xFFE9F0EE), onSurfaceVariant = Color(0xFF55645F),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF7FAF9),
    surfaceContainerHighest = Color(0xFFE9F0EE),
    outline = Color(0xFF8A9893), outlineVariant = Color(0xFFD9E3E0),
    error = Color(0xFFB42318), onError = Color.White,
    errorContainer = Color(0xFFFCE3DF), onErrorContainer = Color(0xFF7A1A12),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF34B3A4), onPrimary = Color(0xFF04201C),
    primaryContainer = Color(0xFF133A35), onPrimaryContainer = Color(0xFF86DCD1),
    secondary = Color(0xFF34B3A4), onSecondary = Color(0xFF04201C),
    secondaryContainer = Color(0xFF133A35), onSecondaryContainer = Color(0xFF86DCD1),
    background = Color(0xFF0D1513), onBackground = Color(0xFFE6EFEC),
    surface = Color(0xFF0D1513), onSurface = Color(0xFFE6EFEC),
    surfaceVariant = Color(0xFF1E2A27), onSurfaceVariant = Color(0xFF9EAFAA),
    surfaceContainerLowest = Color(0xFF111A18), surfaceContainerLow = Color(0xFF16201E),
    surfaceContainer = Color(0xFF16201E), surfaceContainerHigh = Color(0xFF1B2623),
    surfaceContainerHighest = Color(0xFF1E2A27),
    outline = Color(0xFF6B7B77), outlineVariant = Color(0xFF2A3734),
    error = Color(0xFFF59084), onError = Color(0xFF3D1D19),
    errorContainer = Color(0xFF3D1D19), onErrorContainer = Color(0xFFF9C1BA),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 28.sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
    )
}

val SectionLabel = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalExtraColors = staticCompositionLocalOf { LightExtra }

object AppTheme {
    val extra: ExtraColors
        @Composable get() = LocalExtraColors.current
}

@Composable
fun isAppInDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MeuRemedioTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = isAppInDarkTheme(mode)
    CompositionLocalProvider(LocalExtraColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
