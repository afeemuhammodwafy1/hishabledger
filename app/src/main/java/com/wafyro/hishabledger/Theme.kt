package com.wafyro.hishabledger

import android.app.Activity
import android.content.Context
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Final Light-First Color Token System for Hishab Ledger 2.0.0.
 *
 * Owner-specified core palette:
 * - Primary (Deep Forest Green): #183D32
 * - Secondary (Muted Sage Green): #91A995
 * - Accent (Champagne Bronze):   #B99B70
 * - Main Background (Warm Ivory):#F7F7F2
 * - Primary Surface (Pure White):#FFFFFF
 * - Secondary Surface:           #EEF1EA
 * - Primary Text:                #202923
 * - Secondary Text:              #777D76
 * - Borders & Dividers:          #E6E9E2
 */
@Immutable
data class HishabColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val surfaceLow: Color,
    val glassSurface: Color,
    val glossHighlight: Color,
    val glossRim: Color,
    val hairline: Color,
    val brand: Color,
    val brandStrong: Color,
    val brandSoft: Color,
    val sage: Color,
    val onBrand: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroText: Color,
    val heroTextMuted: Color,
    val heroBadge: Color,
    val heroAccentText: Color,
    val champagne: Color,
    val champagneText: Color,
    val champagneSoft: Color,
    val onBrandSolid: Color,
    val shadowAmbient: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val due: Color,
    val dueContainer: Color,
    val payment: Color,
    val paymentContainer: Color,
    val positive: Color,
    val negative: Color,
    val warning: Color,
    val warningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val error: Color,
    val errorContainer: Color
)

private val HishabLightTokens = HishabColors(
    isDark = false,
    background = Color(0xFFF7F7F2),       // Warm Ivory (Main Background)
    surface = Color(0xFFFFFFFF),          // Pure White (Primary Surface)
    surfaceElevated = Color(0xFFFFFFFF),  // Crisp White elevated modal/sheet
    surfaceSubtle = Color(0xFFEEF1EA),    // Secondary Surface
    surfaceLow = Color(0xFFF2F4EE),       // Soft Ivory-Sage transition
    glassSurface = Color(0xEDFFFFFF),     // Subtle translucent white nav/bar
    glossHighlight = Color(0xD9FFFFFF),   // Delicate specular edge highlight
    glossRim = Color(0x47FFFFFF),
    hairline = Color(0xFFE6E9E2),         // Borders and Dividers
    brand = Color(0xFF183D32),            // Deep Forest Green (Primary)
    brandStrong = Color(0xFF123027),
    brandSoft = Color(0xFFEEF1EA),        // Soft Muted Sage-tinted surface
    sage = Color(0xFF91A995),             // Muted Sage Green (Secondary)
    onBrand = Color(0xFFF7F7F2),
    heroStart = Color(0xFF1E4A3C),        // Deep Forest hero tonal start
    heroMid = Color(0xFF183D32),          // Primary Deep Forest Green
    heroEnd = Color(0xFF112C24),          // Restrained deep tonal anchor
    heroText = Color(0xFFF7F7F2),
    heroTextMuted = Color(0xFFC9D4CC),
    heroBadge = Color(0x28F7F7F2),
    heroAccentText = Color(0xFFE3D1B4),   // 8.01:1 on #183D32
    champagne = Color(0xFFB99B70),        // Champagne Bronze (Decorative Accent ONLY)
    champagneText = Color(0xFF705633),    // 6.85:1 on #FFFFFF, 6.37:1 on #F7F7F2, 5.92:1 on #F3EEE5
    champagneSoft = Color(0xFFF3EEE5),    // Soft Champagne tint
    onBrandSolid = Color(0xFFF7F7F2),     // Crisp light text/icon on filled brand/dark pills
    shadowAmbient = Color(0xFF202923),
    textPrimary = Color(0xFF202923),      // Primary Text
    textSecondary = Color(0xFF5D645D),    // 5.67:1 on #F7F7F2, 6.09:1 on #FFFFFF
    textMuted = Color(0xFF59615B),        // 5.95:1 on #F7F7F2, 6.39:1 on #FFFFFF, 5.60:1 on #EEF1EA
    due = Color(0xFF964B3E),              // 6.23:1 on #FFFFFF, 5.36:1 on #F6ECE9
    dueContainer = Color(0xFFF6ECE9),
    payment = Color(0xFF1F5241),          // 7.71:1 on #E7F0EA
    paymentContainer = Color(0xFFE7F0EA),
    positive = Color(0xFF1F5241),
    negative = Color(0xFF964B3E),
    warning = Color(0xFF7A5B25),          // >= 5.2:1 on #F5EFE3
    warningContainer = Color(0xFFF5EFE3),
    info = Color(0xFF425D56),             // Muted Forest Slate
    infoContainer = Color(0xFFEBF0ED),
    error = Color(0xFF99332E),
    errorContainer = Color(0xFFF7E7E6)
)

private val HishabDarkTokens = HishabColors(
    isDark = true,
    background = Color(0xFF111513),       // Deep Forest Charcoal
    surface = Color(0xFF191F1C),          // Rich Graphite
    surfaceElevated = Color(0xFF202724),
    surfaceSubtle = Color(0xFF242C28),
    surfaceLow = Color(0xFF151A18),
    glassSurface = Color(0xEC1B221F),
    glossHighlight = Color(0x22FFFFFF),
    glossRim = Color(0x14FFFFFF),
    hairline = Color(0xFF2B342F),
    brand = Color(0xFF91A995),            // Muted Sage Green (Primary on Dark)
    brandStrong = Color(0xFF1F4C3D),      // Deep Forest Green button fill on Dark
    brandSoft = Color(0xFF203029),
    sage = Color(0xFF91A995),
    onBrand = Color(0xFF102019),
    heroStart = Color(0xFF214A3D),
    heroMid = Color(0xFF183D32),
    heroEnd = Color(0xFF102A22),
    heroText = Color(0xFFF2F3EE),
    heroTextMuted = Color(0xFFB7C3BA),
    heroBadge = Color(0x22FFFFFF),
    heroAccentText = Color(0xFFE3D1B4),
    champagne = Color(0xFFCBB089),        // Soft Champagne Bronze (decorative)
    champagneText = Color(0xFFDFC59E),    // 10.06:1 on #191F1C
    champagneSoft = Color(0xFF2D271E),
    onBrandSolid = Color(0xFFF2F3EE),
    shadowAmbient = Color(0xFF000000),
    textPrimary = Color(0xFFECEEE8),
    textSecondary = Color(0xFFA7B0A9),
    textMuted = Color(0xFF98A29B),        // 6.36:1 on #191F1C, 6.99:1 on #111513
    due = Color(0xFFD89083),
    dueContainer = Color(0xFF33211E),
    payment = Color(0xFF91A995),
    paymentContainer = Color(0xFF1B2E26),
    positive = Color(0xFF91A995),
    negative = Color(0xFFD89083),
    warning = Color(0xFFD4B278),
    warningContainer = Color(0xFF2F281B),
    info = Color(0xFF93ABA4),
    infoContainer = Color(0xFF1D2926),
    error = Color(0xFFE08B87),
    errorContainer = Color(0xFF381F1E)
)

// Backwards-compatible legacy aliases
val Green = Color(0xFF183D32)
val GreenDark = Color(0xFF123027)
val Page = Color(0xFFF7F7F2)
val Danger = Color(0xFF99332E)
const val NOTIFICATION_BRAND_COLOR = 0xFF183D32.toInt()
const val NOTIFICATION_WARNING_COLOR = 0xFF7A5B25.toInt()

/**
 * Resolves the active theme preference cleanly:
 * - New installations (no saved key) default to "light".
 * - Existing users who previously saved "dark", "system", or "light" keep their exact choice.
 */
object AppThemePreference {
    private const val PREFS_NAME = "hishab_appearance"
    private const val KEY_MODE = "mode"
    const val DEFAULT_MODE = "light"

    var mode by mutableStateOf(DEFAULT_MODE)

    fun resolveStoredMode(stored: String?): String = when (stored) {
        "light", "dark", "system" -> stored
        else -> DEFAULT_MODE
    }

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        mode = resolveStoredMode(prefs.getString(KEY_MODE, null))
    }

    fun set(context: Context, value: String) {
        val clean = resolveStoredMode(value)
        mode = clean
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, clean).apply()
    }
}

val LocalDarkTheme = staticCompositionLocalOf { false }
val LocalHishabColors = staticCompositionLocalOf { HishabLightTokens }

object HishabThemeTokens {
    val colors: HishabColors
        @Composable get() = LocalHishabColors.current
}

private val HishabLightMaterialScheme = lightColorScheme(
    primary = HishabLightTokens.brand,
    onPrimary = HishabLightTokens.onBrand,
    primaryContainer = HishabLightTokens.brandSoft,
    onPrimaryContainer = HishabLightTokens.brand,
    secondary = HishabLightTokens.sage,
    onSecondary = Color.White,
    secondaryContainer = HishabLightTokens.surfaceSubtle,
    onSecondaryContainer = HishabLightTokens.textPrimary,
    tertiary = HishabLightTokens.champagne,
    onTertiary = Color.White,
    tertiaryContainer = HishabLightTokens.champagneSoft,
    onTertiaryContainer = HishabLightTokens.textPrimary,
    background = HishabLightTokens.background,
    onBackground = HishabLightTokens.textPrimary,
    surface = HishabLightTokens.surface,
    onSurface = HishabLightTokens.textPrimary,
    surfaceVariant = HishabLightTokens.surfaceSubtle,
    onSurfaceVariant = HishabLightTokens.textSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF202923),
    inverseOnSurface = Color(0xFFF7F7F2),
    inversePrimary = Color(0xFF91A995),
    error = HishabLightTokens.error,
    onError = Color.White,
    errorContainer = HishabLightTokens.errorContainer,
    onErrorContainer = HishabLightTokens.error,
    outline = Color(0xFFC8CCC3),
    outlineVariant = HishabLightTokens.hairline,
    scrim = Color(0xFF0E1411),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFEAECE6),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAF6),
    surfaceContainer = HishabLightTokens.surfaceLow,
    surfaceContainerHigh = HishabLightTokens.surfaceSubtle,
    surfaceContainerHighest = Color(0xFFE6E9E2)
)

private val HishabDarkMaterialScheme = darkColorScheme(
    primary = HishabDarkTokens.brand,
    onPrimary = HishabDarkTokens.onBrand,
    primaryContainer = HishabDarkTokens.brandSoft,
    onPrimaryContainer = HishabDarkTokens.textPrimary,
    secondary = HishabDarkTokens.champagne,
    onSecondary = Color(0xFF1F1911),
    secondaryContainer = HishabDarkTokens.champagneSoft,
    onSecondaryContainer = HishabDarkTokens.textPrimary,
    tertiary = HishabDarkTokens.info,
    onTertiary = Color(0xFF0F1D1A),
    tertiaryContainer = HishabDarkTokens.infoContainer,
    onTertiaryContainer = HishabDarkTokens.textPrimary,
    background = HishabDarkTokens.background,
    onBackground = HishabDarkTokens.textPrimary,
    surface = HishabDarkTokens.surface,
    onSurface = HishabDarkTokens.textPrimary,
    surfaceVariant = HishabDarkTokens.surfaceSubtle,
    onSurfaceVariant = HishabDarkTokens.textSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFFECEEE8),
    inverseOnSurface = Color(0xFF202923),
    inversePrimary = Color(0xFF183D32),
    error = HishabDarkTokens.error,
    onError = Color(0xFF2D0D0D),
    errorContainer = HishabDarkTokens.errorContainer,
    onErrorContainer = HishabDarkTokens.error,
    outline = Color(0xFF56605A),
    outlineVariant = HishabDarkTokens.hairline,
    scrim = Color.Black,
    surfaceBright = Color(0xFF2B342F),
    surfaceDim = Color(0xFF0D110F),
    surfaceContainerLowest = Color(0xFF0C100E),
    surfaceContainerLow = HishabDarkTokens.surfaceLow,
    surfaceContainer = HishabDarkTokens.surface,
    surfaceContainerHigh = HishabDarkTokens.surfaceElevated,
    surfaceContainerHighest = HishabDarkTokens.surfaceSubtle
)

/** Clean, editorial typography tuned for crisp financial figures & comfortable Bangla script rendering. */
val HishabTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    )
)

val HishabShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun hishabTopBarColors() = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background,
    scrolledContainerColor = HishabThemeTokens.colors.glassSurface,
    titleContentColor = MaterialTheme.colorScheme.onBackground,
    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
    actionIconContentColor = MaterialTheme.colorScheme.onBackground
)

@Composable
fun HishabTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { AppThemePreference.load(context) }
    val dark = when (AppThemePreference.mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val materialColors = if (dark) HishabDarkMaterialScheme else HishabLightMaterialScheme
    val hishabColors = if (dark) HishabDarkTokens else HishabLightTokens

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.setBackgroundDrawable(ColorDrawable(hishabColors.background.toArgb()))
                @Suppress("DEPRECATION")
                window.statusBarColor = hishabColors.background.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = hishabColors.background.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides dark,
        LocalHishabColors provides hishabColors
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = HishabTypography,
            shapes = HishabShapes
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = hishabColors.background,
                contentColor = hishabColors.textPrimary,
                content = content
            )
        }
    }
}
