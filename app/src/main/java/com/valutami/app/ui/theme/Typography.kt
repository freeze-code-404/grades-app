package com.valutami.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.valutami.app.R
import com.valutami.app.data.local.entities.FontPreset

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_semibold, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
)

val EditorialSerifFontFamily = FontFamily(
    Font(R.font.liberation_serif_regular, FontWeight.Normal),
    Font(R.font.liberation_serif_bold, FontWeight.Bold)
)

fun buildValutaMiTypography(preset: FontPreset): Typography {
    val displayFamily = when (preset) {
        FontPreset.MODERNO_GEOMETRICO -> PlusJakartaFontFamily
        FontPreset.EDITORIALE_CLASSICO -> EditorialSerifFontFamily
        FontPreset.COMPATTO_TECNICO -> JetBrainsMonoFontFamily
    }
    val bodyFamily = when (preset) {
        FontPreset.MODERNO_GEOMETRICO -> PlusJakartaFontFamily
        FontPreset.EDITORIALE_CLASSICO -> PlusJakartaFontFamily
        FontPreset.COMPATTO_TECNICO -> PlusJakartaFontFamily
    }
    val numericFamily = when (preset) {
        FontPreset.COMPATTO_TECNICO -> JetBrainsMonoFontFamily
        else -> displayFamily
    }
    val compactAdjust = if (preset == FontPreset.COMPATTO_TECNICO) -1f else 0f

    return Typography(
        displayMedium = TextStyle(
            fontFamily = numericFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (40f + compactAdjust * 2f).sp,
            lineHeight = (46f + compactAdjust * 2f).sp,
            letterSpacing = (-0.5).sp,
            fontFeatureSettings = "tnum"
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f + compactAdjust).sp,
            lineHeight = (34f + compactAdjust).sp,
            letterSpacing = (-0.3).sp,
            fontFeatureSettings = "tnum"
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (23f + compactAdjust).sp,
            lineHeight = (29f + compactAdjust).sp,
            letterSpacing = (-0.2).sp,
            fontFeatureSettings = "tnum"
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (20f + compactAdjust).sp,
            lineHeight = (26f + compactAdjust).sp,
            letterSpacing = (-0.1).sp,
            fontFeatureSettings = "tnum"
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f + compactAdjust * 0.5f).sp,
            lineHeight = (22f + compactAdjust * 0.5f).sp,
            fontFeatureSettings = "tnum"
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f + compactAdjust * 0.5f).sp,
            lineHeight = (20f + compactAdjust * 0.5f).sp,
            fontFeatureSettings = "tnum"
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontFeatureSettings = "tnum"
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
