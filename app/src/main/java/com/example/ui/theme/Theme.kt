package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class DashboardTheme(val displayName: String, val subtitle: String, val isDark: Boolean) {
    FOREST_BRASS("Forest & Brass", "Architectural teal & warm alabaster", false),
    OBSIDIAN_NIGHT("Obsidian Night", "High-contrast dark slate & gold", true),
    SLATE_INDIGO("Slate & Indigo", "Crisp fintech navy & porcelain", false),
    TERRACOTTA_SAND("Terracotta Sand", "Warm linen & baked terracotta", false);

    companion object {
        fun fromKey(raw: String): DashboardTheme =
            entries.firstOrNull { it.name == raw } ?: FOREST_BRASS
    }
}

@Immutable
data class KeystoneColors(
    val paid: Color,
    val paidBg: Color,
    val overdue: Color,
    val overdueBg: Color,
    val pending: Color,
    val pendingBg: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val chartIncome: Color,
    val chartExpense: Color,
    val chartAccent: Color,
    val onHero: Color,
)

val LocalKeystoneColors = staticCompositionLocalOf {
    KeystoneColors(
        paid = StatusPaidLight,
        paidBg = StatusPaidBgLight,
        overdue = StatusOverdueLight,
        overdueBg = StatusOverdueBgLight,
        pending = StatusPendingLight,
        pendingBg = StatusPendingBgLight,
        cardBorder = HairlineWarm,
        heroStart = ForestPrimary,
        heroEnd = Color(0xFF165752),
        chartIncome = ForestPrimary,
        chartExpense = BrassAccent,
        chartAccent = Color(0xFF2E8A78),
        onHero = Color(0xFFFAF8F4),
    )
}

private val ForestBrassScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = ForestOnContainerFallback,
    secondary = BrassAccent,
    onSecondary = Color.White,
    secondaryContainer = BrassContainer,
    onSecondaryContainer = BrassOnContainer,
    tertiary = StatusPaidLight,
    background = AlabasterBg,
    onBackground = CharcoalInk,
    surface = TravertineSurface,
    onSurface = CharcoalInk,
    surfaceVariant = TravertineSurfaceAlt,
    onSurfaceVariant = MutedSlate,
    outline = HairlineWarm,
    outlineVariant = Color(0xFFEAE5DC),
    error = StatusOverdueLight,
    errorContainer = StatusOverdueBgLight,
)

private val ForestOnContainerFallback: Color get() = ForestOnPrimaryContainer

private val ObsidianNightScheme = darkColorScheme(
    primary = GoldAccent,
    onPrimary = Color(0xFF1C1508),
    primaryContainer = GoldPrimaryContainer,
    onPrimaryContainer = GoldOnContainer,
    secondary = ObsidianTeal,
    onSecondary = Color(0xFF061E1A),
    secondaryContainer = Color(0xFF163532),
    onSecondaryContainer = Color(0xFFC2ECE6),
    tertiary = StatusPaidDark,
    background = ObsidianBg,
    onBackground = ObsidianInk,
    surface = ObsidianSurface,
    onSurface = ObsidianInk,
    surfaceVariant = ObsidianSurfaceAlt,
    onSurfaceVariant = ObsidianMuted,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF232E32),
    error = StatusOverdueDark,
    errorContainer = StatusOverdueBgDark,
)

private val SlateIndigoScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoPrimaryContainer,
    onPrimaryContainer = IndigoOnContainer,
    secondary = CobaltAccent,
    onSecondary = Color.White,
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = Color(0xFF0E2B61),
    tertiary = StatusPaidLight,
    background = PorcelainBg,
    onBackground = SlateInk,
    surface = PorcelainSurface,
    onSurface = SlateInk,
    surfaceVariant = PorcelainSurfaceAlt,
    onSurfaceVariant = SlateMuted,
    outline = PorcelainBorder,
    outlineVariant = Color(0xFFE2E7F0),
    error = StatusOverdueLight,
    errorContainer = StatusOverdueBgLight,
)

private val TerracottaSandScheme = lightColorScheme(
    primary = EspressoPrimary,
    onPrimary = Color.White,
    primaryContainer = EspressoPrimaryContainer,
    onPrimaryContainer = EspressoOnContainer,
    secondary = TerracottaAccent,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = Color(0xFF511C0D),
    tertiary = StatusPaidLight,
    background = LinenBg,
    onBackground = EspressoInk,
    surface = LinenSurface,
    onSurface = EspressoInk,
    surfaceVariant = LinenSurfaceAlt,
    onSurfaceVariant = EspressoMuted,
    outline = LinenBorder,
    outlineVariant = Color(0xFFE8DFD3),
    error = StatusOverdueLight,
    errorContainer = StatusOverdueBgLight,
)

private fun keystoneColorsFor(theme: DashboardTheme): KeystoneColors = when (theme) {
    DashboardTheme.FOREST_BRASS -> KeystoneColors(
        paid = StatusPaidLight,
        paidBg = StatusPaidBgLight,
        overdue = StatusOverdueLight,
        overdueBg = StatusOverdueBgLight,
        pending = StatusPendingLight,
        pendingBg = StatusPendingBgLight,
        cardBorder = HairlineWarm,
        heroStart = ForestPrimary,
        heroEnd = Color(0xFF175B55),
        chartIncome = ForestPrimary,
        chartExpense = BrassAccent,
        chartAccent = Color(0xFF2B8C78),
        onHero = Color(0xFFFAF8F4),
    )
    DashboardTheme.OBSIDIAN_NIGHT -> KeystoneColors(
        paid = StatusPaidDark,
        paidBg = StatusPaidBgDark,
        overdue = StatusOverdueDark,
        overdueBg = StatusOverdueBgDark,
        pending = StatusPendingDark,
        pendingBg = StatusPendingBgDark,
        cardBorder = ObsidianBorder,
        heroStart = Color(0xFF1A2529),
        heroEnd = Color(0xFF282016),
        chartIncome = ObsidianTeal,
        chartExpense = GoldAccent,
        chartAccent = Color(0xFF72B5E8),
        onHero = Color(0xFFF5F1E8),
    )
    DashboardTheme.SLATE_INDIGO -> KeystoneColors(
        paid = StatusPaidLight,
        paidBg = StatusPaidBgLight,
        overdue = StatusOverdueLight,
        overdueBg = StatusOverdueBgLight,
        pending = StatusPendingLight,
        pendingBg = StatusPendingBgLight,
        cardBorder = PorcelainBorder,
        heroStart = IndigoPrimary,
        heroEnd = Color(0xFF254C99),
        chartIncome = CobaltAccent,
        chartExpense = Color(0xFFD97724),
        chartAccent = Color(0xFF142850),
        onHero = Color(0xFFF6F9FF),
    )
    DashboardTheme.TERRACOTTA_SAND -> KeystoneColors(
        paid = StatusPaidLight,
        paidBg = StatusPaidBgLight,
        overdue = StatusOverdueLight,
        overdueBg = StatusOverdueBgLight,
        pending = StatusPendingLight,
        pendingBg = StatusPendingBgLight,
        cardBorder = LinenBorder,
        heroStart = EspressoPrimary,
        heroEnd = Color(0xFF6B3928),
        chartIncome = EspressoPrimary,
        chartExpense = TerracottaAccent,
        chartAccent = Color(0xFF9C7248),
        onHero = Color(0xFFFBF6F0),
    )
}

private fun colorSchemeFor(theme: DashboardTheme): ColorScheme = when (theme) {
    DashboardTheme.FOREST_BRASS -> ForestBrassScheme
    DashboardTheme.OBSIDIAN_NIGHT -> ObsidianNightScheme
    DashboardTheme.SLATE_INDIGO -> SlateIndigoScheme
    DashboardTheme.TERRACOTTA_SAND -> TerracottaSandScheme
}

val KeystoneShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KeystoneTheme(
    dashboardTheme: DashboardTheme = DashboardTheme.FOREST_BRASS,
    content: @Composable () -> Unit,
) {
    val scheme = colorSchemeFor(dashboardTheme)
    val extras = keystoneColorsFor(dashboardTheme)
    CompositionLocalProvider(LocalKeystoneColors provides extras) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KeystoneTypography,
            shapes = KeystoneShapes,
            content = content,
        )
    }
}
