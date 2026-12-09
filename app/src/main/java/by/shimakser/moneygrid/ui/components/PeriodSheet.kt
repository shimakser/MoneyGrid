package by.shimakser.moneygrid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import by.shimakser.moneygrid.data.model.ReportSpan
import by.shimakser.moneygrid.data.model.SpanKind
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.tr
import java.time.LocalDate

private enum class DatePick { DAY, RANGE_FROM, RANGE_TO }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodSheet(
    span: ReportSpan,
    onDismiss: () -> Unit,
    onPick: (ReportSpan) -> Unit,
) {
    val settings = ServiceLocator.settings.settings.collectAsState().value
    val english = settings.english
    val today = LocalDate.now()
    val weekStart = ReportSpan.weekStart(today, settings.weekStartsOnSunday)
    var picking by remember { mutableStateOf<DatePick?>(null) }
    var rangeStart by remember { mutableStateOf<LocalDate?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            Text(
                tr(english, "Период", "Period"),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
            )
            PeriodWide(
                title = tr(english, "Выбрать диапазон", "Select range"),
                subtitle = rangeCaption(span, english, settings.weekStartsOnSunday),
                icon = Icons.Filled.MoreHoriz,
                selected = span.kind == SpanKind.RANGE,
                onClick = { picking = DatePick.RANGE_FROM },
            )
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PeriodTile(
                    title = tr(english, "Всё время", "All time"),
                    subtitle = null,
                    number = null,
                    icon = Icons.Outlined.AllInclusive,
                    selected = span.kind == SpanKind.ALL,
                    onClick = { onPick(ReportSpan(SpanKind.ALL, today)) },
                    modifier = Modifier.weight(1f),
                )
                PeriodTile(
                    title = tr(english, "Выбрать день", "Select day"),
                    subtitle = UiDates.prettyDay(today, english),
                    number = null,
                    icon = Icons.Outlined.CalendarMonth,
                    selected = false,
                    onClick = { picking = DatePick.DAY },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PeriodTile(
                    title = tr(english, "Неделя", "Week"),
                    subtitle = UiDates.weekSpan(weekStart, weekStart.plusDays(6), english),
                    number = "7",
                    icon = null,
                    selected = span.kind == SpanKind.WEEK,
                    onClick = { onPick(ReportSpan(SpanKind.WEEK, today)) },
                    modifier = Modifier.weight(1f),
                )
                PeriodTile(
                    title = tr(english, "Сегодня", "Today"),
                    subtitle = UiDates.prettyDay(today, english),
                    number = "1",
                    icon = null,
                    selected = span.kind == SpanKind.DAY && span.anchor == today,
                    onClick = { onPick(ReportSpan(SpanKind.DAY, today)) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PeriodTile(
                    title = tr(english, "Год", "Year"),
                    subtitle = if (english) "Year ${today.year}" else "${today.year} год",
                    number = "365",
                    icon = null,
                    selected = span.kind == SpanKind.YEAR,
                    onClick = { onPick(ReportSpan(SpanKind.YEAR, today)) },
                    modifier = Modifier.weight(1f),
                )
                PeriodTile(
                    title = tr(english, "Месяц", "Month"),
                    subtitle = UiDates.prettyMonth(span.month(), english),
                    number = span.month().lengthOfMonth().toString(),
                    icon = null,
                    selected = span.kind == SpanKind.MONTH,
                    onClick = { onPick(span.copy(kind = SpanKind.MONTH)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    val active = picking
    if (active != null) {
        key(active) {
        val initial = when (active) {
            DatePick.RANGE_TO -> rangeStart ?: today
            else -> if (span.kind == SpanKind.DAY) span.anchor else today
        }
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    val millis = dateState.selectedDateMillis
                    if (millis != null) {
                        val date = LocalDate.ofEpochDay(millis / 86_400_000L)
                        when (active) {
                            DatePick.DAY -> onPick(ReportSpan(SpanKind.DAY, date))
                            DatePick.RANGE_FROM -> {
                                rangeStart = date
                                picking = DatePick.RANGE_TO
                            }
                            DatePick.RANGE_TO -> {
                                val start = rangeStart ?: date
                                onPick(ReportSpan(SpanKind.RANGE, start, start, date))
                            }
                        }
                    }
                    if (active != DatePick.RANGE_FROM) picking = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { picking = null }) { Text(tr(english, "Отмена", "Cancel")) }
            },
        ) { DatePicker(state = dateState) }
        }
    }
}

private fun rangeCaption(span: ReportSpan, english: Boolean, weekSunday: Boolean): String = when (span.kind) {
    SpanKind.MONTH -> UiDates.prettyMonth(span.month(), english)
    SpanKind.WEEK -> {
        val start = ReportSpan.weekStart(span.anchor, weekSunday)
        UiDates.weekSpan(start, start.plusDays(6), english)
    }
    SpanKind.YEAR -> if (english) "Year ${span.anchor.year}" else "${span.anchor.year} год"
    SpanKind.DAY -> UiDates.prettyDay(span.anchor, english)
    SpanKind.ALL -> if (english) "All time" else "Всё время"
    SpanKind.RANGE -> {
        val start = span.from ?: span.anchor
        val end = span.to ?: start
        UiDates.weekSpan(minOf(start, end), maxOf(start, end), english)
    }
}

@Composable
private fun PeriodWide(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PeriodTile(
    title: String,
    subtitle: String?,
    number: String?,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (number != null) {
            Text(number, fontSize = 28.sp, fontWeight = FontWeight.Medium)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
        }
        Text(title, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        if (subtitle != null) {
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}
