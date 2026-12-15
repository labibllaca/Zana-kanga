package com.labix.navirom.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.labix.navirom.data.stats.SleepDate
import com.labix.navirom.data.stats.SleepPeriodStats
import com.labix.navirom.data.stats.SleepStats
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import com.labix.navirom.ui.screens.SleepPeriodMode
import com.labix.navirom.ui.screens.SleepPeriodNavigation
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Composable
fun SleepHistorySection(
    stats: SleepPeriodStats,
    appLanguage: AppLanguage,
    mode: SleepPeriodMode,
    onModeChange: (SleepPeriodMode) -> Unit,
    onNavigate: (Int) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun str(key: String) = NaviromStrings.get(key, appLanguage)
    val zone = remember { TimeZone.getDefault() }
    val locale = remember(appLanguage) { Locale.forLanguageTag(appLanguage.code) }
    val axisValues = stats.nights.mapNotNull { night ->
        night.bedtimeAt?.let { SleepStats.minuteAxis(SleepStats.minuteOfDay(it, zone)) }
    }
    val earliestAxis = axisValues.minOrNull() ?: 0
    val latestAxis = axisValues.maxOrNull() ?: earliestAxis
    val range = (latestAxis - earliestAxis).coerceAtLeast(1)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(str("sleep_history_title"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(str("sleep_history_night_first"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onClear, enabled = stats.recordedNights > 0) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = str("sleep_history_clear"), tint = MaterialTheme.colorScheme.error)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == SleepPeriodMode.WEEK,
                onClick = { onModeChange(SleepPeriodMode.WEEK) },
                label = { Text(str("sleep_history_week")) },
                modifier = Modifier.testTag("sleep_history_week")
            )
            FilterChip(
                selected = mode == SleepPeriodMode.MONTH,
                onClick = { onModeChange(SleepPeriodMode.MONTH) },
                label = { Text(str("sleep_history_month")) },
                modifier = Modifier.testTag("sleep_history_month")
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onNavigate(-1) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = str("sleep_history_previous"))
                    }
                    Text(
                        text = periodLabel(stats.startDate, mode, locale),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    IconButton(onClick = { onNavigate(1) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = str("sleep_history_next"))
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(if (mode == SleepPeriodMode.WEEK) 340.dp else 520.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(stats.nights, key = { it.nightDate.isoLabel }) { night ->
                        val axis = night.bedtimeAt?.let { SleepStats.minuteAxis(SleepStats.minuteOfDay(it, zone)) }
                        val progress = axis?.let { ((it - earliestAxis).toFloat() / range).coerceIn(0f, 1f) } ?: 0f
                        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = weekdayDate(night.nightDate, zone, locale),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = night.bedtimeLabel ?: "—",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (night.bedtimeAt == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (night.bedtimeAt != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surface
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                SummaryLine(str("sleep_history_average"), stats.averageBedtimeLabel ?: "—")
                SummaryLine(str("sleep_history_nights_logged"), "${stats.recordedNights}/${stats.nights.size}")
                if (mode == SleepPeriodMode.MONTH) {
                    SummaryLine(str("sleep_history_earliest"), stats.earliestBedtimeLabel ?: "—")
                    SummaryLine(str("sleep_history_latest"), stats.latestBedtimeLabel ?: "—")
                }
            }
        }

        if (stats.recordedNights == 0) {
            Text(str("sleep_history_empty"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun weekdayDate(date: SleepDate, timeZone: TimeZone, locale: Locale): String {
    val calendar = Calendar.getInstance(timeZone).apply {
        clear()
        set(date.year, date.month - 1, date.day, 12, 0, 0)
    }
    val weekday = calendar.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, locale).orEmpty()
    return "$weekday · ${date.isoLabel}"
}

private fun periodLabel(date: SleepDate, mode: SleepPeriodMode, locale: Locale): String = when (mode) {
    SleepPeriodMode.WEEK -> {
        val (start, end) = SleepPeriodNavigation.bounds(date, mode, TimeZone.getDefault())
        "${start.day}.${start.month} – ${end.day}.${end.month}.${end.year}"
    }
    SleepPeriodMode.MONTH -> {
        val month = Calendar.getInstance().apply { set(date.year, date.month - 1, 1) }
            .getDisplayName(Calendar.MONTH, Calendar.LONG, locale).orEmpty()
        "$month ${date.year}"
    }
}
