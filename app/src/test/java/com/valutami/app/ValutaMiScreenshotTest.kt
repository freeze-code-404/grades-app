package com.valutami.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.valutami.app.data.local.entities.AppIconVariant
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.EnergyLevel
import com.valutami.app.data.local.entities.FontPreset
import com.valutami.app.data.local.entities.GradientPreset
import com.valutami.app.data.local.entities.ThemeMode
import com.valutami.app.ui.components.AnimatedCircularGauge
import com.valutami.app.ui.components.EnergyBadge
import com.valutami.app.ui.components.MonoDurationPill
import com.valutami.app.ui.onboarding.OnboardingScreen
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.ValutaMiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class ValutaMiScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun renderDesignBEditorialLight() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.LIGHT,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.EDITORIALE_CLASSICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                HeroAndTokensPreview(isEditorial = true)
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/design_b_editorial_light.png")
    }

    @Test
    fun renderDesignCBentoLight() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.LIGHT,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.APPSCUOLA_BENTO
            ) {
                HeroAndTokensPreview(isEditorial = false)
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/design_c_bento_light.png")
    }

    @Test
    fun renderDesignBEditorialDark() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.EDITORIALE_CLASSICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                HeroAndTokensPreview(isEditorial = true)
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/design_b_editorial_dark.png")
    }

    @Test
    fun renderProIconSwitcherRealDrawables() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.LIGHT,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                val visuals = LocalValutaMiVisuals.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Icone app (ValutaMi Pro)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    AppIconVariant.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { variant ->
                                val bg = when (variant) {
                                    AppIconVariant.CLASSICA -> R.drawable.ic_launcher_background
                                    AppIconVariant.EDITORIAL -> R.drawable.ic_launcher_editorial_bg
                                    AppIconVariant.BENTO -> R.drawable.ic_launcher_bento_bg
                                    AppIconVariant.MIDNIGHT -> R.drawable.ic_launcher_midnight_bg
                                }
                                val fg = when (variant) {
                                    AppIconVariant.CLASSICA -> R.drawable.ic_launcher_foreground
                                    AppIconVariant.EDITORIAL -> R.drawable.ic_launcher_editorial_fg
                                    AppIconVariant.BENTO -> R.drawable.ic_launcher_bento_fg
                                    AppIconVariant.MIDNIGHT -> R.drawable.ic_launcher_midnight_fg
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(if (variant == AppIconVariant.CLASSICA) 2.dp else 1.dp, if (variant == AppIconVariant.CLASSICA) MaterialTheme.colorScheme.primary else visuals.cardBorderColor, RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .border(0.5.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(11.dp))
                                        ) {
                                            Image(painterResource(bg), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                            Image(painterResource(fg), variant.labelIt, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(variant.labelIt.substringBefore(" "), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                if (variant == AppIconVariant.CLASSICA) {
                                                    Icon(Icons.Default.Check, null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                            Text(if (variant.isPro) "PRO" else "Default", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/pro_icon_switcher.png")
    }

    @Test
    fun renderOnboardingScreen() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.LIGHT,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.EDITORIALE_CLASSICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                OnboardingScreen(
                    onCompleteSetup = { _, _, _, _, _ -> },
                    onLoadDemoData = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/onboarding_screen.png")
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun HeroAndTokensPreview(isEditorial: Boolean) {
        val visuals = LocalValutaMiVisuals.current
        val trend = listOf(6.5f, 7.0f, 6.75f, 7.5f, 8.0f, 7.75f, 8.5f, 8.25f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(visuals.screenWashBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isEditorial) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sabato 26 dicembre",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .drawBehind {
                                    val h = size.height * 0.44f
                                    drawRoundRect(
                                        color = visuals.highlightMarkerColor,
                                        topLeft = Offset(0f, size.height - h - 1f),
                                        size = Size(size.width, h),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("3h 15m pianificate", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = visuals.onHighlightMarkerColor)
                        }
                        Surface(
                            color = visuals.paperCardColor,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.border(1.dp, visuals.cardBorderColor, RoundedCornerShape(999.dp))
                        ) {
                            Text("Energia Media • 4 oggi • 2 dump", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            val heroBg = if (isEditorial) {
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface).border(1.dp, visuals.cardBorderColor, RoundedCornerShape(22.dp))
            } else {
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(visuals.heroBrush)
            }
            val heroPrimary = if (isEditorial) MaterialTheme.colorScheme.onSurface else Color.White
            val heroMuted = if (isEditorial) MaterialTheme.colorScheme.onSurfaceVariant else visuals.heroMutedColor
            val gaugeAccent = if (isEditorial) MaterialTheme.colorScheme.primary else Color(0xFF34D399)
            val gaugeTrack = if (isEditorial) visuals.cardBorderColor else Color.White.copy(alpha = 0.22f)

            Box(modifier = heroBg.padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedCircularGauge(
                            progress = 0.785f,
                            centerLabel = "7.85",
                            subLabel = "su 10",
                            accentColor = gaugeAccent,
                            trackColor = gaugeTrack,
                            centerTextColor = heroPrimary,
                            subTextColor = heroMuted,
                            sizeDp = 92,
                            strokeDp = 8f
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                            Text(if (isEditorial) "ANDAMENTO • MEDIA" else "PROGRESSIONE", style = MaterialTheme.typography.labelSmall, color = heroMuted, fontWeight = FontWeight.SemiBold)
                            Text("Percorso solido", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = heroPrimary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(color = if (isEditorial) visuals.paperCardColor else Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                    Text("6/8 obiettivi ✓", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = heroPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                                Surface(color = if (isEditorial) visuals.paperCardColor else Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                    Text("Crediti 13–14", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = heroPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                            if (!isEditorial) {
                                Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Canvas(modifier = Modifier.weight(1f).height(26.dp)) {
                                        val minV = 6f; val maxV = 9f; val range = maxV - minV
                                        val stepX = size.width / (trend.size - 1)
                                        val path = Path()
                                        trend.forEachIndexed { i, v ->
                                            val x = i * stepX
                                            val y = size.height - ((v - minV) / range) * size.height
                                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        drawPath(path, Color(0xFF34D399), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                                        val lx = (trend.size - 1) * stepX
                                        val ly = size.height - ((trend.last() - minV) / range) * size.height
                                        drawCircle(Color.White, 4.dp.toPx(), Offset(lx, ly))
                                        drawCircle(Color(0xFF10B981), 2.5.dp.toPx(), Offset(lx, ly))
                                    }
                                    Text("ultimi 8", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                }
                            }
                        }
                    }
                    if (isEditorial) HorizontalDivider(color = visuals.cardBorderColor)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier.weight(1.1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            colors = if (isEditorial) ButtonDefaults.buttonColors(containerColor = visuals.inkPillColor, contentColor = visuals.onInkPillColor)
                            else ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = visuals.bentoBlueColor)
                        ) {
                            Icon(Icons.Default.Grade, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Voto", maxLines = 1, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {},
                            modifier = Modifier.weight(1.15f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = heroPrimary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isEditorial) visuals.cardBorderColor else Color.White.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Impegno", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {},
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = heroPrimary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isEditorial) visuals.cardBorderColor else Color.White.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Piano", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Sample Task Card with subtask counter
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ripassare derivate e integrali", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("16:00 • MAT • Verifica mercoledì", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        MonoDurationPill(45)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        EnergyBadge(2)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = visuals.paperCardColor,
                            modifier = Modifier.border(1.dp, visuals.cardBorderColor, RoundedCornerShape(999.dp))
                        ) {
                            Text("✓ 2/3", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}
