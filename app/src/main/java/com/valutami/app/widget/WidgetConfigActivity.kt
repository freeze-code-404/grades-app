package com.valutami.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import com.valutami.app.ValutaMiApplication
import com.valutami.app.ui.components.FieldLabel
import com.valutami.app.ui.components.SwitchRow
import com.valutami.app.ui.theme.ValutaMiTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Opened by the launcher when a widget is placed or edited. Shows no personal data. */
class WidgetConfigActivity : ComponentActivity() {
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider
        val widget: GlanceAppWidget? = if (provider?.packageName != packageName) null else when (provider.className) {
            ValutaMiTodayWidgetReceiver::class.java.name -> ValutaMiTodayWidget()
            ValutaMiTimetableWidgetReceiver::class.java.name -> ValutaMiTimetableWidget()
            ValutaMiAgendaWidgetReceiver::class.java.name -> ValutaMiAgendaWidget()
            ValutaMiFocusWidgetReceiver::class.java.name -> ValutaMiFocusWidget()
            else -> null
        }
        if (widget == null) {
            finish()
            return
        }
        enableEdgeToEdge()
        lifecycleScope.launch {
            val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(widgetId)
            val initial = WidgetOptions.from(getAppWidgetState(this@WidgetConfigActivity, PreferencesGlanceStateDefinition, glanceId))
            val prefs = (application as ValutaMiApplication).preferencesRepository.preferences.first()
            setContent {
                ValutaMiTheme(prefs.themeMode, prefs.dynamicColorEnabled, prefs.gradientPreset, prefs.fontPreset, prefs.designStyle) {
                    var options by remember { mutableStateOf(initial) }
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(20.dp)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("Personalizza il widget", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                            FieldLabel("Colori")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WidgetLook.entries.forEach { FilterChip(options.look == it, { options = options.copy(look = it) }, { Text(it.labelIt) }) }
                            }
                            FieldLabel("Sfondo")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(100 to "Pieno", 80 to "Leggero", 50 to "Trasparente").forEach { (value, label) ->
                                    FilterChip(options.opacityPercent == value, { options = options.copy(opacityPercent = value) }, { Text(label) })
                                }
                            }
                            if (widget is ValutaMiAgendaWidget) {
                                FieldLabel("Cosa mostrare")
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WidgetEventFilter.entries.forEach { FilterChip(options.filter == it, { options = options.copy(filter = it) }, { Text(it.labelIt) }) }
                                }
                            }
                            SwitchRow("Testo più grande", options.largeText, { options = options.copy(largeText = it) })
                            if (widget !is ValutaMiFocusWidget) {
                                SwitchRow(if (widget is ValutaMiAgendaWidget) "Mostra data e ora" else "Mostra l'aula", options.showDetails, { options = options.copy(showDetails = it) })
                            }
                        }
                        Button(
                            onClick = {
                                lifecycleScope.launch {
                                    updateAppWidgetState(this@WidgetConfigActivity, glanceId) {
                                        it[WidgetOptions.LOOK] = options.look.name
                                        it[WidgetOptions.OPACITY] = options.opacityPercent
                                        it[WidgetOptions.LARGE] = options.largeText
                                        it[WidgetOptions.FILTER] = options.filter.name
                                        it[WidgetOptions.DETAILS] = options.showDetails
                                    }
                                    widget.update(this@WidgetConfigActivity, glanceId)
                                    setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                                    finish()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) { Text("Salva il widget", style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
        }
    }
}
