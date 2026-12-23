package com.scriptedgenius.filemanager.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scriptedgenius.filemanager.core.prefs.AppColorTheme
import com.scriptedgenius.filemanager.core.prefs.AppearanceState
import com.scriptedgenius.filemanager.core.prefs.DisplayDensity

@Immutable
data class DensityMetrics(
    val rowVerticalPadding: Dp = 10.dp,
    val rowHorizontalPadding: Dp = 12.dp,
    val thumbSize: Dp = 46.dp,
    val iconCornerRadius: Dp = 12.dp,
    val itemSpacing: Dp = 8.dp
)

val LocalDensityMetrics = staticCompositionLocalOf { DensityMetrics() }
val LocalLeftHandedMode = staticCompositionLocalOf { false }
val LocalAppearanceState = staticCompositionLocalOf { AppearanceState() }

fun densityMetricsFor(density: DisplayDensity): DensityMetrics = when (density) {
    DisplayDensity.COMFORTABLE -> DensityMetrics(
        rowVerticalPadding = 10.dp,
        rowHorizontalPadding = 12.dp,
        thumbSize = 46.dp,
        iconCornerRadius = 12.dp,
        itemSpacing = 8.dp
    )
    DisplayDensity.COMPACT -> DensityMetrics(
        rowVerticalPadding = 6.dp,
        rowHorizontalPadding = 10.dp,
        thumbSize = 36.dp,
        iconCornerRadius = 10.dp,
        itemSpacing = 5.dp
    )
    DisplayDensity.ULTRA_DENSE -> DensityMetrics(
        rowVerticalPadding = 3.dp,
        rowHorizontalPadding = 8.dp,
        thumbSize = 28.dp,
        iconCornerRadius = 7.dp,
        itemSpacing = 2.dp
    )
}

private val OrigamiSlateColorScheme: ColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val OledBlackColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF001C3A),
    primaryContainer = Color(0xFF172554),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF00201C),
    secondaryContainer = Color(0xFF0A2E2B),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF2E1A00),
    tertiaryContainer = Color(0xFF3A2400),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF18181B),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerLowest = Color(0xFF0B0B0D),
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF161618),
    surfaceContainerHigh = Color(0xFF1E1E21),
    surfaceContainerHighest = Color(0xFF27272A),
    outline = Color(0xFF52525B),
    outlineVariant = Color(0xFF27272A),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val EditorialDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFD4A359),
    onPrimary = Color(0xFF2B1D06),
    primaryContainer = Color(0xFF3D2E15),
    onPrimaryContainer = Color(0xFFF6DFB7),
    secondary = Color(0xFFB5A99A),
    onSecondary = Color(0xFF241F19),
    secondaryContainer = Color(0xFF332E28),
    onSecondaryContainer = Color(0xFFE8DED1),
    tertiary = Color(0xFF8AB499),
    onTertiary = Color(0xFF102A1A),
    tertiaryContainer = Color(0xFF213C2B),
    onTertiaryContainer = Color(0xFFD1EAD9),
    background = Color(0xFF181715),
    onBackground = Color(0xFFEDE8DF),
    surface = Color(0xFF181715),
    onSurface = Color(0xFFEDE8DF),
    surfaceVariant = Color(0xFF282521),
    onSurfaceVariant = Color(0xFFA8A095),
    surfaceContainerLowest = Color(0xFF201E1B),
    surfaceContainerLow = Color(0xFF24211E),
    surfaceContainer = Color(0xFF2A2723),
    surfaceContainerHigh = Color(0xFF332F2A),
    surfaceContainerHighest = Color(0xFF3C3832),
    outline = Color(0xFF6B645A),
    outlineVariant = Color(0xFF3A352E),
    error = Color(0xFFE57373),
    onError = Color(0xFF3B0909),
    errorContainer = Color(0xFF661818),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val PaperLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF1E293B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2E8F0),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = Color(0xFF334155),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFF92400E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEAECEF),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8F9),
    surfaceContainer = Color(0xFFF1F3F5),
    surfaceContainerHigh = Color(0xFFE9ECEF),
    surfaceContainerHighest = Color(0xFFDEE2E6),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
fun ThemeEngine(
    appearance: AppearanceState,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current

    val colorScheme = when (appearance.colorTheme) {
        AppColorTheme.ORIGAMI_SLATE -> OrigamiSlateColorScheme
        AppColorTheme.OLED_BLACK -> OledBlackColorScheme
        AppColorTheme.EDITORIAL_DARK -> EditorialDarkColorScheme
        AppColorTheme.PAPER_LIGHT -> PaperLightColorScheme
        AppColorTheme.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) OrigamiSlateColorScheme else PaperLightColorScheme
            }
        }
    }

    val metrics = densityMetricsFor(appearance.displayDensity)

    CompositionLocalProvider(
        LocalDensityMetrics provides metrics,
        LocalLeftHandedMode provides appearance.isLeftHanded,
        LocalAppearanceState provides appearance
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = FolioShapes,
            content = content
        )
    }
}
