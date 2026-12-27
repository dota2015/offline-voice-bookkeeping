package com.yimi.ledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.yimi.ledger.data.SettingsStore

enum class AppThemeStyle(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    PROFESSIONAL(
        id = SettingsStore.THEME_PROFESSIONAL,
        title = "克制专业",
        subtitle = "深蓝顶栏 · 商务稳重",
    ),
    LIGHTWEIGHT(
        id = SettingsStore.THEME_LIGHTWEIGHT,
        title = "轻量高密度",
        subtitle = "纯净白底 · 清爽翠绿",
    ),
    WARM(
        id = SettingsStore.THEME_WARM,
        title = "温暖生活化",
        subtitle = "暖米色调 · 山花插画",
    ),
    ;

    companion object {
        fun fromId(id: String?): AppThemeStyle =
            entries.firstOrNull { it.id == id } ?: WARM
    }
}

@Immutable
data class YimiPalette(
    val style: AppThemeStyle,
    val bg: Color,
    val surface: Color,
    val hairline: Color,
    val dividerSoft: Color,
    val fillMuted: Color,
    val quoteFill: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val brandAccent: Color,
    val expenseRed: Color,
    val incomeGreen: Color,
    val readyGreen: Color,
    val readyGreenBg: Color,
    val headerTitleColor: Color,
    val headerSubtitleColor: Color,
    val assetCardStart: Color,
    val assetCardEnd: Color,
    val assetCardText: Color,
    val assetCardMutedText: Color,
    val assetCardBorder: Color,
    val chartPalette: List<Color>,
)

val ProfessionalPalette = YimiPalette(
    style = AppThemeStyle.PROFESSIONAL,
    bg = Color(0xFFF3F5F8),
    surface = Color(0xFFFFFFFF),
    hairline = Color(0xFFE2E8F0),
    dividerSoft = Color(0xFFEDF2F7),
    fillMuted = Color(0xFFEBF0F6),
    quoteFill = Color(0xFFE6ECF4),
    ink = Color(0xFF1C2B45),
    inkSecondary = Color(0xFF5A6A82),
    inkTertiary = Color(0xFF8B99AE),
    brandAccent = Color(0xFF1E3252),
    expenseRed = Color(0xFFDF4C4C),
    incomeGreen = Color(0xFF1E9E63),
    readyGreen = Color(0xFF1A8754),
    readyGreenBg = Color(0xFFDDF5E9),
    headerTitleColor = Color(0xFFFFFFFF),
    headerSubtitleColor = Color(0xCCFFFFFF),
    assetCardStart = Color(0xFF1D2F4D),
    assetCardEnd = Color(0xFF2B446D),
    assetCardText = Color(0xFFFFFFFF),
    assetCardMutedText = Color(0xCCFFFFFF),
    assetCardBorder = Color.Transparent,
    chartPalette = listOf(
        Color(0xFF2B6CB0),
        Color(0xFFDF5A49),
        Color(0xFF1E9E63),
        Color(0xFFD69E2E),
        Color(0xFF5A67D8),
        Color(0xFF319795),
        Color(0xFF805AD5),
        Color(0xFF718096),
    ),
)

val LightweightPalette = YimiPalette(
    style = AppThemeStyle.LIGHTWEIGHT,
    bg = Color(0xFFF6F8F7),
    surface = Color(0xFFFFFFFF),
    hairline = Color(0xFFE4ECE8),
    dividerSoft = Color(0xFFEDF3F0),
    fillMuted = Color(0xFFEDF5F1),
    quoteFill = Color(0xFFE6F2EC),
    ink = Color(0xFF15221D),
    inkSecondary = Color(0xFF5A6D65),
    inkTertiary = Color(0xFF8B9E95),
    brandAccent = Color(0xFF0E8A5F),
    expenseRed = Color(0xFFE04F4F),
    incomeGreen = Color(0xFF0E8A5F),
    readyGreen = Color(0xFF0C7852),
    readyGreenBg = Color(0xFFD9F3E7),
    headerTitleColor = Color(0xFF15221D),
    headerSubtitleColor = Color(0xFF5A6D65),
    assetCardStart = Color(0xFFFFFFFF),
    assetCardEnd = Color(0xFFF0FAF5),
    assetCardText = Color(0xFF15221D),
    assetCardMutedText = Color(0xFF5A6D65),
    assetCardBorder = Color(0xFFD4EAE0),
    chartPalette = listOf(
        Color(0xFF0E8A5F),
        Color(0xFF2B90D9),
        Color(0xFF38B2AC),
        Color(0xFFEAB308),
        Color(0xFFED645A),
        Color(0xFF7C69EF),
        Color(0xFF48BB78),
        Color(0xFF718096),
    ),
)

val WarmLifestylePalette = YimiPalette(
    style = AppThemeStyle.WARM,
    bg = Color(0xFFFFF8F0),
    surface = Color(0xFFFFFCF7),
    hairline = Color(0xFFF1E4D6),
    dividerSoft = Color(0xFFF5E9DD),
    fillMuted = Color(0xFFFFF1E5),
    quoteFill = Color(0xFFFFEBDD),
    ink = Color(0xFF4A2718),
    inkSecondary = Color(0xFF765B4A),
    inkTertiary = Color(0xFFA68C78),
    brandAccent = Color(0xFFF06B57),
    expenseRed = Color(0xFFF06B57),
    incomeGreen = Color(0xFF839E3E),
    readyGreen = Color(0xFF6F8C31),
    readyGreenBg = Color(0xFFE8F0CF),
    headerTitleColor = Color(0xFF4A2718),
    headerSubtitleColor = Color(0xFFA68C78),
    assetCardStart = Color(0xFFF5745E),
    assetCardEnd = Color(0xFFE85C49),
    assetCardText = Color(0xFFFFFFFF),
    assetCardMutedText = Color(0xD9FFFFFF),
    assetCardBorder = Color.Transparent,
    chartPalette = listOf(
        Color(0xFFF06B57),
        Color(0xFFF39A32),
        Color(0xFF839E3E),
        Color(0xFFB48752),
        Color(0xFFD88942),
        Color(0xFF6E9F8A),
        Color(0xFF8EAC45),
        Color(0xFFCB8F76),
    ),
)

fun paletteFor(style: AppThemeStyle): YimiPalette = when (style) {
    AppThemeStyle.PROFESSIONAL -> ProfessionalPalette
    AppThemeStyle.LIGHTWEIGHT -> LightweightPalette
    AppThemeStyle.WARM -> WarmLifestylePalette
}

private val activePaletteState = mutableStateOf(WarmLifestylePalette)

val LocalYimiPalette = staticCompositionLocalOf { WarmLifestylePalette }

val CurrentPalette: YimiPalette get() = activePaletteState.value

// Reactive top-level color tokens backed by Compose SnapshotState so switching themes
// recomposes every screen and Canvas draw scope automatically with zero call-site churn.
val Bg: Color get() = activePaletteState.value.bg
val SurfaceWhite: Color get() = activePaletteState.value.surface
val Hairline: Color get() = activePaletteState.value.hairline
val DividerSoft: Color get() = activePaletteState.value.dividerSoft
val FillMuted: Color get() = activePaletteState.value.fillMuted
val QuoteFill: Color get() = activePaletteState.value.quoteFill
val Ink: Color get() = activePaletteState.value.ink
val InkSecondary: Color get() = activePaletteState.value.inkSecondary
val InkTertiary: Color get() = activePaletteState.value.inkTertiary
val BrandAccent: Color get() = activePaletteState.value.brandAccent
val ExpenseRed: Color get() = activePaletteState.value.expenseRed
val IncomeGreen: Color get() = activePaletteState.value.incomeGreen
val ReadyGreen: Color get() = activePaletteState.value.readyGreen
val ReadyGreenBg: Color get() = activePaletteState.value.readyGreenBg

// Compatibility aliases used by older call sites.
val Cream: Color get() = Bg
val CreamCard: Color get() = SurfaceWhite
val InkSoft: Color get() = InkSecondary
val Terracotta: Color get() = Ink
val TerracottaSoft: Color get() = Hairline
val Line: Color get() = Hairline

// Use the device system family so Regular/Medium/SemiBold/Bold CJK weights resolve correctly.
val CjkSans = FontFamily.Default

val TabularFigures = TextStyle(
    fontFamily = CjkSans,
    fontFeatureSettings = "tnum",
)

private fun buildColorScheme(p: YimiPalette) = lightColorScheme(
    primary = p.ink,
    onPrimary = Color.White,
    primaryContainer = p.quoteFill,
    onPrimaryContainer = p.ink,
    secondary = p.incomeGreen,
    onSecondary = Color.White,
    secondaryContainer = p.readyGreenBg,
    onSecondaryContainer = p.readyGreen,
    tertiary = p.inkSecondary,
    onTertiary = Color.White,
    tertiaryContainer = p.quoteFill,
    onTertiaryContainer = p.ink,
    background = p.bg,
    onBackground = p.ink,
    surface = p.surface,
    onSurface = p.ink,
    surfaceVariant = p.fillMuted,
    onSurfaceVariant = p.inkSecondary,
    surfaceTint = Color.Transparent,
    outline = p.hairline,
    outlineVariant = p.dividerSoft,
    error = p.expenseRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = p.expenseRed,
    inverseSurface = p.ink,
    inverseOnSurface = Color.White,
    inversePrimary = Color.White,
    scrim = Color(0x66111827),
)

private fun TextStyle.withCjk(): TextStyle = copy(fontFamily = CjkSans)

private fun buildTypography(p: YimiPalette) = Typography().run {
    copy(
        displayLarge = displayLarge.withCjk().copy(fontWeight = FontWeight.Bold, color = p.ink),
        displayMedium = displayMedium.withCjk().copy(fontWeight = FontWeight.Bold, color = p.ink),
        displaySmall = displaySmall.withCjk().copy(fontWeight = FontWeight.Bold, color = p.ink),
        headlineLarge = headlineLarge.withCjk().copy(fontWeight = FontWeight.Bold, color = p.ink),
        headlineMedium = headlineMedium.withCjk().copy(fontWeight = FontWeight.Bold, color = p.ink),
        headlineSmall = headlineSmall.withCjk().copy(fontWeight = FontWeight.Bold, fontSize = 28.sp, color = p.ink),
        titleLarge = titleLarge.withCjk().copy(fontWeight = FontWeight.Bold, color = p.ink),
        titleMedium = titleMedium.withCjk().copy(fontWeight = FontWeight.SemiBold, color = p.ink),
        titleSmall = titleSmall.withCjk().copy(fontWeight = FontWeight.SemiBold, color = p.ink),
        bodyLarge = bodyLarge.withCjk().copy(fontWeight = FontWeight.Medium, color = p.ink),
        bodyMedium = bodyMedium.withCjk().copy(fontWeight = FontWeight.Medium, color = p.ink),
        bodySmall = bodySmall.withCjk().copy(fontWeight = FontWeight.Medium, color = p.inkSecondary),
        labelLarge = labelLarge.withCjk().copy(fontWeight = FontWeight.SemiBold, color = p.ink),
        labelMedium = labelMedium.withCjk().copy(fontWeight = FontWeight.Medium, color = p.inkSecondary),
        labelSmall = labelSmall.withCjk().copy(fontWeight = FontWeight.Medium, color = p.inkTertiary),
    )
}

@Composable
fun YimiTheme(
    style: AppThemeStyle = AppThemeStyle.WARM,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(style)
    if (activePaletteState.value != palette) {
        activePaletteState.value = palette
    }
    CompositionLocalProvider(LocalYimiPalette provides palette) {
        MaterialTheme(
            colorScheme = buildColorScheme(palette),
            typography = buildTypography(palette),
            content = content,
        )
    }
}
