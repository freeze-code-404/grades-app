package com.valutami.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.FontPreset
import com.valutami.app.data.local.entities.GradientPreset
import com.valutami.app.data.local.entities.ThemeMode

@Immutable
data class ValutaMiVisuals(
    val preset: GradientPreset,
    val designStyle: DesignStyle,
    val isDark: Boolean,
    val heroBrush: Brush,
    val accentBrush: Brush,
    val screenWashBrush: Brush,
    val onHeroColor: Color,
    val heroMutedColor: Color,
    val gradientColors: List<Color>,
    val successColor: Color,
    val successContainer: Color,
    val warningColor: Color,
    val cardBorderColor: Color,
    val paperCardColor: Color,
    val highlightMarkerColor: Color,
    val onHighlightMarkerColor: Color,
    val inkPillColor: Color,
    val onInkPillColor: Color,
    val bentoBlueColor: Color
)

private data class GradientSpec(
    val light: ColorScheme,
    val dark: ColorScheme,
    val lightHero: List<Color>,
    val darkHero: List<Color>,
    val lightWash: List<Color>,
    val darkWash: List<Color>
)

private fun buildGradientSpec(preset: GradientPreset): GradientSpec = when (preset) {
    GradientPreset.INDACO_ACCADEMICO -> GradientSpec(
        light = lightColorScheme(
            primary = Color(0xFF3344A8),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE2E8FF),
            onPrimaryContainer = Color(0xFF172059),
            secondary = Color(0xFF3344A8),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0E7FF),
            onSecondaryContainer = Color(0xFF1E1B4B),
            tertiary = Color(0xFFC86416),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFEAD6),
            onTertiaryContainer = Color(0xFF471F04),
            background = Color(0xFFF6F8FC),
            onBackground = Color(0xFF0F172A),
            surface = Color.White,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFECF0F8),
            onSurfaceVariant = Color(0xFF475569),
            error = Color(0xFFCC2936),
            onError = Color.White,
            errorContainer = Color(0xFFFDE8EA),
            onErrorContainer = Color(0xFF71131B)
        ),
        dark = darkColorScheme(
            primary = Color(0xFFA8B6FF),
            onPrimary = Color(0xFF172059),
            primaryContainer = Color(0xFF28347D),
            onPrimaryContainer = Color(0xFFE2E8FF),
            secondary = Color(0xFFA5B4FC),
            onSecondary = Color(0xFF172059),
            secondaryContainer = Color(0xFF2A3569),
            onSecondaryContainer = Color(0xFFE0E7FF),
            tertiary = Color(0xFFFDBA74),
            onTertiary = Color(0xFF4A2005),
            tertiaryContainer = Color(0xFF7C370C),
            onTertiaryContainer = Color(0xFFFFEDD5),
            background = Color(0xFF0B1020),
            onBackground = Color(0xFFE8EDF8),
            surface = Color(0xFF121A2E),
            onSurface = Color(0xFFF1F5FB),
            surfaceVariant = Color(0xFF1D2842),
            onSurfaceVariant = Color(0xFF9FB0CC),
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF671019),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        ),
        lightHero = listOf(Color(0xFF2B3A99), Color(0xFF4F67D8)),
        darkHero = listOf(Color(0xFF1E2A70), Color(0xFF3349A8)),
        lightWash = listOf(Color(0xFFE8EEFF), Color(0xFFF6F8FC), Color(0xFFF8FAFC)),
        darkWash = listOf(Color(0xFF141E3C), Color(0xFF0B1020), Color(0xFF090D1A))
    )

    GradientPreset.AURORA_SMERALDO -> GradientSpec(
        light = lightColorScheme(
            primary = Color(0xFF0B7A5D),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD0F4E8),
            onPrimaryContainer = Color(0xFF05382B),
            secondary = Color(0xFF0D7490),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD4F1F9),
            onSecondaryContainer = Color(0xFF063442),
            tertiary = Color(0xFFD97706),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF0C7),
            onTertiaryContainer = Color(0xFF472503),
            background = Color(0xFFF3FAF7),
            onBackground = Color(0xFF0E1F1B),
            surface = Color.White,
            onSurface = Color(0xFF0E1F1B),
            surfaceVariant = Color(0xFFE5F2ED),
            onSurfaceVariant = Color(0xFF415952),
            error = Color(0xFFCC2936),
            onError = Color.White,
            errorContainer = Color(0xFFFDE8EA),
            onErrorContainer = Color(0xFF71131B)
        ),
        dark = darkColorScheme(
            primary = Color(0xFF6EE7B7),
            onPrimary = Color(0xFF05382B),
            primaryContainer = Color(0xFF0E5A47),
            onPrimaryContainer = Color(0xFFD0F4E8),
            secondary = Color(0xFF67E8F9),
            onSecondary = Color(0xFF063442),
            secondaryContainer = Color(0xFF0F4C5E),
            onSecondaryContainer = Color(0xFFD4F1F9),
            tertiary = Color(0xFFFCD34D),
            onTertiary = Color(0xFF452404),
            tertiaryContainer = Color(0xFF783E0A),
            onTertiaryContainer = Color(0xFFFEF3C7),
            background = Color(0xFF071614),
            onBackground = Color(0xFFE2F4EE),
            surface = Color(0xFF0E211D),
            onSurface = Color(0xFFEEF9F5),
            surfaceVariant = Color(0xFF17322C),
            onSurfaceVariant = Color(0xFF94B9AF),
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF671019),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        ),
        lightHero = listOf(Color(0xFF08664F), Color(0xFF0F92A4)),
        darkHero = listOf(Color(0xFF0A4B3C), Color(0xFF0E667A)),
        lightWash = listOf(Color(0xFFDDF5ED), Color(0xFFF3FAF7), Color(0xFFF7FCFA)),
        darkWash = listOf(Color(0xFF0C2D27), Color(0xFF071614), Color(0xFF06110F))
    )

    GradientPreset.TRAMONTO_AMBRA -> GradientSpec(
        light = lightColorScheme(
            primary = Color(0xFFC2410C),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE4D5),
            onPrimaryContainer = Color(0xFF4A1804),
            secondary = Color(0xFFB45309),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFEF3C7),
            onSecondaryContainer = Color(0xFF451E03),
            tertiary = Color(0xFF9F1239),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFE4EA),
            onTertiaryContainer = Color(0xFF4C0519),
            background = Color(0xFFFFF8F3),
            onBackground = Color(0xFF231712),
            surface = Color.White,
            onSurface = Color(0xFF231712),
            surfaceVariant = Color(0xFFF7EAE2),
            onSurfaceVariant = Color(0xFF664E43),
            error = Color(0xFFB91C1C),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D)
        ),
        dark = darkColorScheme(
            primary = Color(0xFFFDBA74),
            onPrimary = Color(0xFF4A1804),
            primaryContainer = Color(0xFF7C2D12),
            onPrimaryContainer = Color(0xFFFFE4D5),
            secondary = Color(0xFFFCD34D),
            onSecondary = Color(0xFF451E03),
            secondaryContainer = Color(0xFF78350F),
            onSecondaryContainer = Color(0xFFFEF3C7),
            tertiary = Color(0xFFFDA4AF),
            onTertiary = Color(0xFF4C0519),
            tertiaryContainer = Color(0xFF881337),
            onTertiaryContainer = Color(0xFFFFE4E6),
            background = Color(0xFF1A100C),
            onBackground = Color(0xFFF9ECE6),
            surface = Color(0xFF241611),
            onSurface = Color(0xFFFCF3EE),
            surfaceVariant = Color(0xFF332019),
            onSurfaceVariant = Color(0xFFC5A69A),
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF671019),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        ),
        lightHero = listOf(Color(0xFFB53B0B), Color(0xFFD97706)),
        darkHero = listOf(Color(0xFF7D2A0B), Color(0xFF9E5109)),
        lightWash = listOf(Color(0xFFFFEADF), Color(0xFFFFF8F3), Color(0xFFFFFBF8)),
        darkWash = listOf(Color(0xFF2E170F), Color(0xFF1A100C), Color(0xFF140C09))
    )

    GradientPreset.OCEANO_ARTICO -> GradientSpec(
        light = lightColorScheme(
            primary = Color(0xFF0369A1),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD8F0FF),
            onPrimaryContainer = Color(0xFF052E47),
            secondary = Color(0xFF1D4ED8),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFDBEAFE),
            onSecondaryContainer = Color(0xFF102A6B),
            tertiary = Color(0xFF0F766E),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCCFBF1),
            onTertiaryContainer = Color(0xFF042F2E),
            background = Color(0xFFF2F8FC),
            onBackground = Color(0xFF0B1926),
            surface = Color.White,
            onSurface = Color(0xFF0B1926),
            surfaceVariant = Color(0xFFE3EFF7),
            onSurfaceVariant = Color(0xFF42596E),
            error = Color(0xFFCC2936),
            onError = Color.White,
            errorContainer = Color(0xFFFDE8EA),
            onErrorContainer = Color(0xFF71131B)
        ),
        dark = darkColorScheme(
            primary = Color(0xFF7DD3FC),
            onPrimary = Color(0xFF052E47),
            primaryContainer = Color(0xFF0C4A6E),
            onPrimaryContainer = Color(0xFFE0F2FE),
            secondary = Color(0xFF93C5FD),
            onSecondary = Color(0xFF102A6B),
            secondaryContainer = Color(0xFF1E3A8A),
            onSecondaryContainer = Color(0xFFDBEAFE),
            tertiary = Color(0xFF5EEAD4),
            onTertiary = Color(0xFF042F2E),
            tertiaryContainer = Color(0xFF115E59),
            onTertiaryContainer = Color(0xFFCCFBF1),
            background = Color(0xFF07131E),
            onBackground = Color(0xFFE2F1FC),
            surface = Color(0xFF0E1D2C),
            onSurface = Color(0xFFEEF7FD),
            surfaceVariant = Color(0xFF182C40),
            onSurfaceVariant = Color(0xFF93B2CC),
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF671019),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        ),
        lightHero = listOf(Color(0xFF075985), Color(0xFF2563EB)),
        darkHero = listOf(Color(0xFF0A3F5E), Color(0xFF1B409B)),
        lightWash = listOf(Color(0xFFDCEDFA), Color(0xFFF2F8FC), Color(0xFFF7FBFE)),
        darkWash = listOf(Color(0xFF0B253A), Color(0xFF07131E), Color(0xFF060E16))
    )

    GradientPreset.FORESTA_SALVIA -> GradientSpec(
        light = lightColorScheme(
            primary = Color(0xFF2D6A4F),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD8F3DC),
            onPrimaryContainer = Color(0xFF123023),
            secondary = Color(0xFF52796F),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE2EDE9),
            onSecondaryContainer = Color(0xFF1E322D),
            tertiary = Color(0xFF9C6644),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFF3E5DA),
            onTertiaryContainer = Color(0xFF3E2414),
            background = Color(0xFFF6F8F4),
            onBackground = Color(0xFF18221D),
            surface = Color.White,
            onSurface = Color(0xFF18221D),
            surfaceVariant = Color(0xFFE8EFE6),
            onSurfaceVariant = Color(0xFF4B5C51),
            error = Color(0xFFBC2C3B),
            onError = Color.White,
            errorContainer = Color(0xFFFCE8EA),
            onErrorContainer = Color(0xFF6B131C)
        ),
        dark = darkColorScheme(
            primary = Color(0xFF95D5B2),
            onPrimary = Color(0xFF123023),
            primaryContainer = Color(0xFF1B4332),
            onPrimaryContainer = Color(0xFFD8F3DC),
            secondary = Color(0xFFA7C4BC),
            onSecondary = Color(0xFF1E322D),
            secondaryContainer = Color(0xFF314942),
            onSecondaryContainer = Color(0xFFE2EDE9),
            tertiary = Color(0xFFDDB892),
            onTertiary = Color(0xFF3E2414),
            tertiaryContainer = Color(0xFF6C452B),
            onTertiaryContainer = Color(0xFFF3E5DA),
            background = Color(0xFF0E1612),
            onBackground = Color(0xFFE6EFE8),
            surface = Color(0xFF15201A),
            onSurface = Color(0xFFF0F6F2),
            surfaceVariant = Color(0xFF213028),
            onSurfaceVariant = Color(0xFF9EB3A5),
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF671019),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        ),
        lightHero = listOf(Color(0xFF1F543D), Color(0xFF4E856B)),
        darkHero = listOf(Color(0xFF173D2D), Color(0xFF315E49)),
        lightWash = listOf(Color(0xFFE2EFE3), Color(0xFFF6F8F4), Color(0xFFF9FAF7)),
        darkWash = listOf(Color(0xFF14241C), Color(0xFF0E1612), Color(0xFF0A100D))
    )

    GradientPreset.BORDEAUX_IMPERIALE -> GradientSpec(
        light = lightColorScheme(
            primary = Color(0xFF881337),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFCE2E8),
            onPrimaryContainer = Color(0xFF44071A),
            secondary = Color(0xFF9A3412),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFE6D6),
            onSecondaryContainer = Color(0xFF461504),
            tertiary = Color(0xFF374151),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE5E7EB),
            onTertiaryContainer = Color(0xFF111827),
            background = Color(0xFFFBF6F7),
            onBackground = Color(0xFF231419),
            surface = Color.White,
            onSurface = Color(0xFF231419),
            surfaceVariant = Color(0xFFF3E7EA),
            onSurfaceVariant = Color(0xFF654A53),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D)
        ),
        dark = darkColorScheme(
            primary = Color(0xFFFDA4AF),
            onPrimary = Color(0xFF44071A),
            primaryContainer = Color(0xFF6B122C),
            onPrimaryContainer = Color(0xFFFCE2E8),
            secondary = Color(0xFFFDBA74),
            onSecondary = Color(0xFF461504),
            secondaryContainer = Color(0xFF72290F),
            onSecondaryContainer = Color(0xFFFFE6D6),
            tertiary = Color(0xFFD1D5DB),
            onTertiary = Color(0xFF111827),
            tertiaryContainer = Color(0xFF374151),
            onTertiaryContainer = Color(0xFFF3F4F6),
            background = Color(0xFF170D11),
            onBackground = Color(0xFFF7E9ED),
            surface = Color(0xFF211319),
            onSurface = Color(0xFFFCF2F5),
            surfaceVariant = Color(0xFF311E26),
            onSurfaceVariant = Color(0xFFC2A3AE),
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF671019),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        ),
        lightHero = listOf(Color(0xFF7A1031), Color(0xFFB43D4F)),
        darkHero = listOf(Color(0xFF5A0D25), Color(0xFF83273A)),
        lightWash = listOf(Color(0xFFF6E4E9), Color(0xFFFBF6F7), Color(0xFFFCF9FA)),
        darkWash = listOf(Color(0xFF2A121B), Color(0xFF170D11), Color(0xFF12090D))
    )
}

fun gradientPreviewColors(preset: GradientPreset, isDark: Boolean = false): List<Color> {
    val spec = buildGradientSpec(preset)
    return if (isDark) spec.darkHero else spec.lightHero
}

val LocalValutaMiVisuals = staticCompositionLocalOf {
    ValutaMiVisuals(
        preset = GradientPreset.INDACO_ACCADEMICO,
        designStyle = DesignStyle.ELLIE_EDITORIAL,
        isDark = false,
        heroBrush = Brush.linearGradient(listOf(Color(0xFF1A1B1F), Color(0xFF333640))),
        accentBrush = Brush.horizontalGradient(listOf(Color(0xFF4F46E5), Color(0xFF059669))),
        screenWashBrush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFAF8F4))),
        onHeroColor = Color.White,
        heroMutedColor = Color.White.copy(alpha = 0.84f),
        gradientColors = listOf(Color(0xFF1A1B1F), Color(0xFF333640)),
        successColor = Color(0xFF059669),
        successContainer = Color(0xFFD1FAE5),
        warningColor = Color(0xFFD97706),
        cardBorderColor = Color(0xFFE5E7EB),
        paperCardColor = Color(0xFFF8F6F1),
        highlightMarkerColor = Color(0xFFFDE68A),
        onHighlightMarkerColor = Color(0xFF111111),
        inkPillColor = Color(0xFF111111),
        onInkPillColor = Color.White,
        bentoBlueColor = Color(0xFF2563EB)
    )
}

val SubjectColorPalette = listOf(
    "#3344A8", "#1E88E5", "#039BE5", "#00897B",
    "#2D6A4F", "#7CB342", "#D97706", "#EA580C",
    "#C2410C", "#DC2626", "#BE123C", "#881337",
    "#0F766E", "#475569", "#6D4C41", "#546E7A"
)

fun parseHexColor(hex: String, fallback: Color = Color(0xFF3344A8)): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

@Composable
fun ValutaMiTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    gradientPreset: GradientPreset = GradientPreset.INDACO_ACCADEMICO,
    fontPreset: FontPreset = FontPreset.MODERNO_GEOMETRICO,
    designStyle: DesignStyle = DesignStyle.ELLIE_EDITORIAL,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val spec = buildGradientSpec(gradientPreset)
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> spec.dark
        else -> spec.light
    }
    val styledScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> baseScheme
        designStyle == DesignStyle.ELLIE_EDITORIAL && !darkTheme -> baseScheme.copy(
            primary = if (gradientPreset == GradientPreset.INDACO_ACCADEMICO) Color(0xFF4F46E5) else baseScheme.primary,
            secondaryContainer = Color(0xFFF3EFE4),
            onSecondaryContainer = Color(0xFF18181B),
            background = Color(0xFFFFFFFF),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFF5F3EE),
            onBackground = Color(0xFF141414),
            onSurface = Color(0xFF141414),
            onSurfaceVariant = Color(0xFF5A5D66)
        )
        designStyle == DesignStyle.ELLIE_EDITORIAL && darkTheme -> baseScheme.copy(
            primary = if (gradientPreset == GradientPreset.INDACO_ACCADEMICO) Color(0xFFA5B4FC) else baseScheme.primary,
            secondaryContainer = Color(0xFF282E42),
            onSecondaryContainer = Color(0xFFF5F3EE),
            background = Color(0xFF0E1014),
            surface = Color(0xFF171A21),
            surfaceVariant = Color(0xFF212530),
            onBackground = Color(0xFFF5F3EE),
            onSurface = Color(0xFFF5F3EE),
            onSurfaceVariant = Color(0xFFA3A7B3)
        )
        designStyle == DesignStyle.APPSCUOLA_BENTO && !darkTheme -> baseScheme.copy(
            primary = if (gradientPreset == GradientPreset.INDACO_ACCADEMICO) Color(0xFF2563EB) else baseScheme.primary,
            primaryContainer = if (gradientPreset == GradientPreset.INDACO_ACCADEMICO) Color(0xFFDBEAFE) else baseScheme.primaryContainer,
            onPrimaryContainer = if (gradientPreset == GradientPreset.INDACO_ACCADEMICO) Color(0xFF1E3A8A) else baseScheme.onPrimaryContainer,
            secondaryContainer = if (gradientPreset == GradientPreset.INDACO_ACCADEMICO) Color(0xFFDBEAFE) else baseScheme.secondaryContainer,
            onSecondaryContainer = if (gradientPreset == GradientPreset.INDACO_ACCADEMICO) Color(0xFF1E3A8A) else baseScheme.onSecondaryContainer,
            background = Color(0xFFF2F6FC),
            surface = Color.White,
            surfaceVariant = Color(0xFFE8EFF9),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A)
        )
        else -> baseScheme
    }
    // Menus, sheets and dialogs otherwise fall back to Material's stock lilac.
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) styledScheme else {
        val raised = if (darkTheme) lerp(styledScheme.surface, styledScheme.surfaceVariant, 0.6f) else styledScheme.surface
        styledScheme.copy(
            surfaceContainerLowest = styledScheme.background,
            surfaceContainerLow = raised,
            surfaceContainer = raised,
            surfaceContainerHigh = raised,
            surfaceContainerHighest = styledScheme.surfaceVariant,
            surfaceTint = styledScheme.surface,
            inverseSurface = if (darkTheme) Color(0xFFF5F3EE) else Color(0xFF17181C),
            inverseOnSurface = if (darkTheme) Color(0xFF17181C) else Color(0xFFF5F3EE),
            inversePrimary = if (darkTheme) Color(0xFF4F46E5) else Color(0xFFFDE68A),
            outline = if (darkTheme) Color(0xFF6B7180) else Color(0xFF9C9990),
            outlineVariant = if (darkTheme) Color(0xFF2C313D) else Color(0xFFE5E2DA)
        )
    }

    val heroColors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> listOf(colorScheme.primary, colorScheme.secondary)
        designStyle == DesignStyle.ELLIE_EDITORIAL && gradientPreset == GradientPreset.INDACO_ACCADEMICO -> {
            if (darkTheme) listOf(Color(0xFF1F2333), Color(0xFF31385A)) else listOf(Color(0xFF16181D), Color(0xFF2E3240))
        }
        designStyle == DesignStyle.APPSCUOLA_BENTO && gradientPreset == GradientPreset.INDACO_ACCADEMICO -> {
            if (darkTheme) listOf(Color(0xFF1E3A8A), Color(0xFF2563EB)) else listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))
        }
        darkTheme -> spec.darkHero
        else -> spec.lightHero
    }

    val washColors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> listOf(colorScheme.primaryContainer.copy(alpha = if (darkTheme) 0.25f else 0.45f), colorScheme.background)
        designStyle == DesignStyle.ELLIE_EDITORIAL -> {
            if (darkTheme) listOf(Color(0xFF0E1014), Color(0xFF0B0D11)) else listOf(Color(0xFFFFFFFF), Color(0xFFFAF8F4))
        }
        designStyle == DesignStyle.APPSCUOLA_BENTO -> {
            if (darkTheme) spec.darkWash else listOf(Color(0xFFEBF2FC), Color(0xFFF2F6FC), Color(0xFFF6F9FE))
        }
        darkTheme -> spec.darkWash
        else -> spec.lightWash
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (context as? Activity)?.window
            if (window != null) {
                runCatching {
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                }
            }
        }
    }

    val visuals = ValutaMiVisuals(
        preset = gradientPreset,
        designStyle = designStyle,
        isDark = darkTheme,
        heroBrush = Brush.linearGradient(
            colors = heroColors,
            start = Offset.Zero,
            end = Offset(900f, 520f)
        ),
        accentBrush = Brush.horizontalGradient(
            colors = listOf(colorScheme.primary, colorScheme.secondary)
        ),
        screenWashBrush = Brush.verticalGradient(colors = washColors),
        onHeroColor = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme) Color(0xFF0B1120) else Color.White,
        heroMutedColor = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme) Color(0xFF0B1120).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.84f),
        gradientColors = heroColors,
        successColor = if (darkTheme) Color(0xFF6EE7B7) else Color(0xFF059669),
        successContainer = if (darkTheme) Color(0xFF064E3B) else Color(0xFFD1FAE5),
        warningColor = if (darkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
        cardBorderColor = when {
            designStyle == DesignStyle.ELLIE_EDITORIAL && !darkTheme -> Color(0xFFE5E7EB)
            designStyle == DesignStyle.ELLIE_EDITORIAL && darkTheme -> Color(0xFF282D3A)
            darkTheme -> Color.White.copy(alpha = 0.08f)
            else -> Color(0xFF0F172A).copy(alpha = 0.07f)
        },
        paperCardColor = when {
            designStyle == DesignStyle.ELLIE_EDITORIAL && !darkTheme -> Color(0xFFF8F6F1)
            designStyle == DesignStyle.ELLIE_EDITORIAL && darkTheme -> Color(0xFF171A21)
            darkTheme -> Color(0xFF121A2E)
            else -> Color.White
        },
        highlightMarkerColor = if (darkTheme) Color(0xFF5C4514) else Color(0xFFFDE68A),
        onHighlightMarkerColor = if (darkTheme) Color(0xFFFEF3C7) else Color(0xFF111111),
        inkPillColor = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF111111),
        onInkPillColor = if (darkTheme) Color(0xFF111111) else Color.White,
        bentoBlueColor = if (darkTheme) Color(0xFF1D4ED8) else Color(0xFF2563EB)
    )
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildValutaMiTypography(fontPreset, designStyle)
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            LocalValutaMiVisuals provides visuals,
            content = content
        )
    }
}
