package com.valutami.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.valutami.app.data.local.entities.AppIconVariant
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.FontPreset
import com.valutami.app.data.local.entities.GradientPreset
import com.valutami.app.data.local.entities.ThemeMode
import com.valutami.app.ui.LiveFocusState
import com.valutami.app.ui.components.AnimatedCircularGauge
import com.valutami.app.ui.components.AnimatedRollingText
import com.valutami.app.ui.components.AnimatedStatusText
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.EnergyBadge
import com.valutami.app.ui.components.FullScreenFocusOverlay
import com.valutami.app.ui.components.MonoDurationPill
import com.valutami.app.ui.components.SectionHeader
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.TargetReachedPill
import com.valutami.app.ui.theme.JetBrainsMonoFontFamily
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
    fun renderDesignCBentoDark() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.APPSCUOLA_BENTO
            ) {
                SubjectsAndBadgesPreview()
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/design_c_bento_dark.png")
    }

    @Test
    fun renderStudyFocusDark() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.APPSCUOLA_BENTO
            ) {
                StudioFocusCardPreview()
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/study_focus_dark.png")
    }

    @Test
    fun renderStudyFocusLight() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.LIGHT,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.EDITORIALE_CLASSICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                StudioFocusCardPreview()
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/study_focus_light.png")
    }

    @Test
    fun renderFullScreenFocusDark() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                FullScreenFocusOverlay(
                    focusState = LiveFocusState(
                        isActive = true,
                        isRunning = true,
                        isBreakPhase = false,
                        isFullScreen = true,
                        title = "Ripassare derivate e integrali",
                        totalSeconds = 25 * 60,
                        remainingSeconds = 18 * 60 + 42,
                        elapsedSeconds = 6 * 60 + 18
                    ),
                    subjectName = "Matematica",
                    linkedTodo = null,
                    onToggleSubtask = { _, _ -> },
                    onTogglePause = {},
                    onEarlyBreak = {},
                    onComplete = {},
                    onMinimize = {},
                    onStop = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/fullscreen_focus_dark.png")
    }

    @Test
    fun renderSettingsScreenDark() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                SettingsPreviewContent()
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_screen_dark.png")
    }

    @Test
    fun renderSettingsScreenLight() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.LIGHT,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                SettingsPreviewContent()
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_screen_light.png")
    }

    @Test
    fun renderOnboardingScreenLightReal() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.LIGHT,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                com.valutami.app.ui.onboarding.OnboardingScreen(
                    onCompleteSetup = { _, _, _, _, _ -> },
                    onLoadDemoData = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/onboarding_screen_light_real.png")
    }

    @Test
    fun renderOnboardingScreenDarkReal() {
        composeRule.setContent {
            ValutaMiTheme(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                gradientPreset = GradientPreset.INDACO_ACCADEMICO,
                fontPreset = FontPreset.MODERNO_GEOMETRICO,
                designStyle = DesignStyle.ELLIE_EDITORIAL
            ) {
                com.valutami.app.ui.onboarding.OnboardingScreen(
                    onCompleteSetup = { _, _, _, _, _ -> },
                    onLoadDemoData = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/onboarding_screen_dark_real.png")
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun HeroAndTokensPreview(isEditorial: Boolean) {
        val visuals = LocalValutaMiVisuals.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(visuals.screenWashBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("2° Liceo Scientifico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                        Text("Sett. A", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                    Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Settings, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text("Sabato 26 dicembre", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Box(
                modifier = Modifier
                    .drawBehind {
                        val h = size.height * 0.38f
                        drawRoundRect(visuals.highlightMarkerColor, Offset(0f, size.height - h), Size(size.width, h), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                    }
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                Text("3h 15m pianificate", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = visuals.onHighlightMarkerColor)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedCircularGauge(
                            progress = 0.859f,
                            centerLabel = "8,59",
                            subLabel = "su 10",
                            accentColor = MaterialTheme.colorScheme.primary,
                            trackColor = visuals.cardBorderColor,
                            centerTextColor = MaterialTheme.colorScheme.onSurface,
                            subTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            sizeDp = 92,
                            strokeDp = 8f
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("ANDAMENTO • MEDIA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Percorso solido", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            TargetReachedPill(text = "Obiettivo")
                        }
                    }
                    HorizontalDivider(color = visuals.cardBorderColor)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {}, modifier = Modifier.weight(1.1f), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp), colors = ButtonDefaults.buttonColors(containerColor = visuals.inkPillColor, contentColor = visuals.onInkPillColor)) {
                            Icon(Icons.Default.Grade, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(5.dp)); Text("Voto", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = {}, modifier = Modifier.weight(1.15f), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                            Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)); Text("Impegno")
                        }
                        OutlinedButton(onClick = {}, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                            Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)); Text("Piano")
                        }
                    }
                }
            }
            SectionHeader(title = "Lezioni di oggi", actionLabel = "Orario", onActionClick = {})
            EmptyStateCard("Giornata libera!", "Nessuna lezione programmata oggi per questa carriera.")
            SectionHeader(title = "Prossimi impegni", actionLabel = "Agenda", onActionClick = {})
            EmptyStateCard("Tutto tranquillo", "Nessuna verifica, interrogazione o esame nei prossimi 14 giorni.")
        }
    }

    @Composable
    private fun SubjectsAndBadgesPreview() {
        val visuals = LocalValutaMiVisuals.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(visuals.screenWashBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Materie e Voti", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            listOf(
                Triple("Arte", "7,98", "8") to Color(0xFFD97706),
                Triple("Fisica", "8,63", "9") to Color(0xFF2D6A4F),
                Triple("Inglese", "10,00", "10") to Color(0xFF039BE5)
            ).forEach { (info, dotCol) ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SubjectDot(dotCol, 14)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(info.first, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                TargetReachedPill(text = "Obiettivo")
                            }
                            Text("Scritto ${info.second} • Ob. 7,5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF064E3B)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                Text("Media", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.74f))
                                Text(info.second, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF6EE7B7))
                            }
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF059669)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                Text("Pagella", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.88f))
                                Text(info.third, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
            EmptyStateCard("Storico presenze", "Tutte le scritte ora usano onBackground/onSurface nitido.")
        }
    }

    @Composable
    private fun StudioFocusCardPreview() {
        val visuals = LocalValutaMiVisuals.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(visuals.screenWashBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Studio & Focus", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Text("Concentrazione, timer e cronologia", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.border(1.dp, visuals.cardBorderColor, RoundedCornerShape(999.dp))) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Settings, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                        Text("Impostazioni", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(visuals.heroBrush).padding(18.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Sprint 15m", "Pomodoro 25m", "Deep 50m").forEachIndexed { idx, lbl ->
                            Surface(shape = RoundedCornerShape(999.dp), color = if (idx == 1) Color.White else Color.White.copy(alpha = 0.14f)) {
                                Text(lbl, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (idx == 1) Color(0xFF0F172A) else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
                        Canvas(modifier = Modifier.size(186.dp)) {
                            val stroke = 11.dp.toPx(); val pad = stroke / 2f
                            drawArc(Color.White.copy(alpha = 0.22f), 0f, 360f, false, Offset(pad, pad), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                            drawArc(Color.White, -90f, 220f, false, Offset(pad, pad), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedStatusText("FOCUS LIVE", MaterialTheme.typography.labelSmall, Color.White.copy(alpha = 0.85f))
                            AnimatedRollingText("25:00", MaterialTheme.typography.displaySmall.copy(fontSize = 42.sp), Color.White, FontWeight.Bold, JetBrainsMonoFontFamily)
                            Text("MAT", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ART" to Color(0xFFD97706), "MAT" to Color(0xFF4F46E5), "FIS" to Color(0xFF2D6A4F)).forEachIndexed { idx, (code, col) ->
                            Surface(shape = RoundedCornerShape(999.dp), color = if (idx == 1) Color.White else Color.White.copy(alpha = 0.14f)) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    SubjectDot(col, 8)
                                    Text(code, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (idx == 1) Color(0xFF0F172A) else Color.White)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F172A))) {
                            Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Avvia", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = {}, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))) {
                            Icon(Icons.Default.OpenInFull, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Immersiva")
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Oggi" to "1h 15m", "Sessioni" to "4", "Totale" to "12h 40m").forEach { (k, v) ->
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f).border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedRollingText(v, MaterialTheme.typography.titleMedium, MaterialTheme.colorScheme.onSurface, FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingsPreviewContent() {
        val visuals = LocalValutaMiVisuals.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(visuals.screenWashBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = MaterialTheme.colorScheme.onBackground)
                Column {
                    Text("Impostazioni", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Text("Aspetto, vibrazioni, timer, scuola e backup", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Aspetto e Stile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesignStyle.entries.forEachIndexed { idx, style ->
                            val isB = idx == 0
                            val bg = when {
                                isB && visuals.isDark -> Color(0xFF1A1D26)
                                isB -> Color(0xFFF8F6F1)
                                visuals.isDark -> Color(0xFF14213D)
                                else -> Color(0xFFEFF6FF)
                            }
                            val fg = if (visuals.isDark) Color(0xFFF8FAFC) else Color(0xFF141414)
                            Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = Modifier.weight(1f).border(if (isB) 2.dp else 1.dp, if (isB && visuals.isDark) Color(0xFFFDE68A) else if (isB) Color(0xFF111111) else visuals.cardBorderColor, RoundedCornerShape(14.dp))) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(style.shortIt, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fg)
                                    Text(style.labelIt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Vibration, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Vibrazioni e Feedback Aptico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Vibrazioni attive", color = MaterialTheme.colorScheme.onSurface)
                        Switch(checked = true, onCheckedChange = {})
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Leggera", "Normale", "Decisa").forEachIndexed { i, lbl ->
                            FilterChip(selected = i == 1, onClick = {}, label = { Text(lbl) })
                        }
                    }
                    OutlinedButton(onClick = {}) {
                        Icon(Icons.Default.Vibration, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Prova vibrazione")
                    }
                }
            }
            Text("ValutaMi v${BuildConfig.VERSION_NAME} • Aggiornamento sicuro", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
