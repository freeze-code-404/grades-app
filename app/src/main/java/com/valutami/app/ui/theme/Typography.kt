package com.valutami.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.valutami.app.R
import com.valutami.app.data.local.entities.DesignStyle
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
    Font(R.font.fraunces_regular, FontWeight.Normal),
    Font(R.font.fraunces_bold, FontWeight.Bold)
)

val OpenDyslexicFontFamily = FontFamily(
    Font(R.font.open_dyslexic_regular, FontWeight.Normal),
    Font(R.font.open_dyslexic_bold, FontWeight.Bold)
)

fun buildValutaMiTypography(
    preset: FontPreset,
    designStyle: DesignStyle = DesignStyle.ELLIE_EDITORIAL
): Typography {
    if (preset == FontPreset.ALTA_LEGGIBILITA) {
        return Typography(
            displayLarge = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 50.sp, lineHeight = 62.sp, letterSpacing = 0.4.sp, fontFeatureSettings = "tnum"),
            displaySmall = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 40.sp, letterSpacing = 0.4.sp, fontFeatureSettings = "tnum"),
            headlineLarge = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 38.sp, letterSpacing = 0.4.sp, fontFeatureSettings = "tnum"),
            displayMedium = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 46.sp, letterSpacing = 0.4.sp, fontFeatureSettings = "tnum"),
            headlineMedium = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 34.sp, letterSpacing = 0.35.sp, fontFeatureSettings = "tnum"),
            headlineSmall = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 29.sp, letterSpacing = 0.35.sp, fontFeatureSettings = "tnum"),
            titleLarge = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 26.sp, letterSpacing = 0.3.sp, fontFeatureSettings = "tnum"),
            titleMedium = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 23.sp, letterSpacing = 0.3.sp),
            titleSmall = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, lineHeight = 20.sp, letterSpacing = 0.3.sp),
            bodyLarge = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 23.sp, letterSpacing = 0.4.sp),
            bodyMedium = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 21.sp, letterSpacing = 0.35.sp),
            bodySmall = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 19.sp, letterSpacing = 0.35.sp),
            labelLarge = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 18.sp, letterSpacing = 0.3.sp),
            labelMedium = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.3.sp),
            labelSmall = TextStyle(fontFamily = OpenDyslexicFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 16.sp, letterSpacing = 0.25.sp)
        )
    }

    val useEditorialPair = preset == FontPreset.EDITORIALE_CLASSICO ||
        (preset == FontPreset.MODERNO_GEOMETRICO && designStyle == DesignStyle.ELLIE_EDITORIAL)

    val displayFamily = when {
        preset == FontPreset.COMPATTO_TECNICO -> JetBrainsMonoFontFamily
        useEditorialPair -> EditorialSerifFontFamily
        else -> PlusJakartaFontFamily
    }
    val bodyFamily = PlusJakartaFontFamily
    val numericFamily = when {
        preset == FontPreset.COMPATTO_TECNICO -> JetBrainsMonoFontFamily
        else -> displayFamily
    }
    val compactAdjust = if (preset == FontPreset.COMPATTO_TECNICO) -1f else 0f

    return Typography(
        displayLarge = TextStyle(
            fontFamily = numericFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 56.sp,
            lineHeight = 62.sp,
            letterSpacing = (-1).sp,
            fontFeatureSettings = "tnum"
        ),
        displaySmall = TextStyle(
            fontFamily = numericFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = "tnum"
        ),
        headlineLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = "tnum"
        ),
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
            fontSize = 13.sp,
            lineHeight = 19.sp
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
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.2.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
