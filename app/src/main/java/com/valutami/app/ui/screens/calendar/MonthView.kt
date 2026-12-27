package com.valutami.app.ui.screens.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.LocalValutaMiHaptics
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MONTH_PAGES = 480
private const val CURRENT_MONTH_PAGE = MONTH_PAGES / 2

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthView(
    events: List<AgendaEventEntity>,
    subjects: Map<String, SubjectEntity>,
    today: LocalDate,
    selectedDay: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
    lessonsOn: (LocalDate) -> List<TimetableSlotEntity>,
    actions: EventActions,
    onLessonClick: (TimetableSlotEntity) -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val haptics = LocalValutaMiHaptics.current
    val scope = rememberCoroutineScope()
    val base = remember(today) { YearMonth.from(today) }
    val pager = rememberPagerState(initialPage = CURRENT_MONTH_PAGE) { MONTH_PAGES }
    val dots = remember(events, subjects) {
        events.groupBy({ it.dateEpochDay }, { parseHexColor(subjects[it.subjectId]?.colorHex ?: "#7A7D86") }).mapValues { it.value.distinct().take(3) }
    }
    val shown = base.plusMonths((pager.currentPage - CURRENT_MONTH_PAGE).toLong())

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
        item(key = "month") {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        shown.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN)).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Mese precedente")
                    }
                    IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Mese successivo")
                    }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    listOf("L", "M", "M", "G", "V", "S", "D").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalPager(state = pager, verticalAlignment = Alignment.Top) { page ->
                    val month = base.plusMonths((page - CURRENT_MONTH_PAGE).toLong())
                    val leading = month.atDay(1).dayOfWeek.value - 1
                    // Always six rows: the list below does not jump while swiping.
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(6) { week ->
                            Row(Modifier.fillMaxWidth().height(46.dp)) {
                                repeat(7) { column ->
                                    val number = week * 7 + column - leading + 1
                                    if (number !in 1..month.lengthOfMonth()) {
                                        Spacer(Modifier.weight(1f))
                                    } else {
                                        val day = month.atDay(number)
                                        val isSelected = day == selectedDay
                                        val foreground = when {
                                            isSelected -> visuals.onInkPillColor
                                            day == today -> visuals.onHighlightMarkerColor
                                            else -> MaterialTheme.colorScheme.onBackground
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isSelected) visuals.inkPillColor else if (day == today) visuals.highlightMarkerColor else Color.Transparent)
                                                .clickable { haptics?.trigger(HapticStyle.TICK); onSelectDay(day) }
                                                .semantics { contentDescription = day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)) }
                                        ) {
                                            Text(
                                                number.toString(),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = if (isSelected || day == today) FontWeight.Bold else FontWeight.Normal,
                                                color = foreground
                                            )
                                            EventDots(dots[day.toEpochDay()].orEmpty())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "day-title") {
            GroupTitle(selectedDay.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)).replaceFirstChar { it.uppercase() })
        }
        dayContent(selectedDay, events, subjects, today, lessonsOn(selectedDay), actions, onLessonClick)
    }
}
