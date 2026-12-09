package by.shimakser.moneygrid.ui.screens.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.SpanKind
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.data.settings.AppSettings
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val ExpensePink = Color(0xFFFF4E8A)
private val MoreGray = "#9AA0A6"
private val CardShape = RoundedCornerShape(16.dp)

data class BarPartUi(val hex: String, val amount: Long)
data class DayBarUi(val parts: List<BarPartUi>, val label: String?)
data class ShareUi(
    val name: String,
    val hex: String,
    val iconKey: String,
    val amountText: String,
    val percent: Int,
    val more: Boolean = false,
)

data class OverviewUiState(
    val expenseText: String = "р. 0.00",
    val incomeText: String = "р. 0.00",
    val expenseSelected: Boolean = true,
    val days: List<DayBarUi> = emptyList(),
    val axisTop: String = "",
    val axisMid: String = "",
    val axisMax: Long = 1L,
    val dayText: String = "р. 0.00",
    val weekText: String = "р. 0.00",
    val monthText: String = "р. 0.00",
    val periodTitle: String = "Month",
    val shares: List<ShareUi> = emptyList(),
    val english: Boolean = false,
)

class OverviewViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val month = MutableStateFlow(YearMonth.now())
    private val window = MutableStateFlow<LongRange?>(Period.days(YearMonth.now()))
    private val kind = MutableStateFlow(SpanKind.MONTH)
    private val mode = MutableStateFlow(TransactionType.EXPENSE)

    val uiState: StateFlow<OverviewUiState> = combine(
        repository.observeTransactions(),
        repository.observeCategories(),
        repository.observeRates(),
        combine(month, window, kind, mode, ServiceLocator.settings.settings) { period, selectedWindow, selectedKind, selected, settings ->
            OverviewQuery(period, selectedWindow, selectedKind, selected, settings)
        },
    ) { txs, categories, rates, extra ->
        buildOverview(txs, categories, rates, extra)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState())

    fun setPeriod(value: YearMonth, selectedWindow: LongRange?, selectedKind: SpanKind) {
        month.value = value
        window.value = selectedWindow
        kind.value = selectedKind
    }

    fun select(type: TransactionType) {
        if (type == TransactionType.EXPENSE || type == TransactionType.INCOME) {
            mode.value = type
        }
    }
}

private data class OverviewQuery(
    val month: YearMonth,
    val window: LongRange?,
    val kind: SpanKind,
    val selected: TransactionType,
    val settings: AppSettings,
)

private fun buildOverview(
    txs: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    rates: List<ExchangeRateEntity>,
    query: OverviewQuery,
): OverviewUiState {
    val settings = query.settings
    val selected = query.selected
    val currency = settings.baseCurrency
    fun show(minor: Long) = CurrencyFormat.format(minor, currency)
    val expense = Ledger.total(txs, query.window, TransactionType.EXPENSE, rates)
    val income = Ledger.total(txs, query.window, TransactionType.INCOME, rates)
    val total = if (selected == TransactionType.INCOME) income else expense
    val bounds = chartBounds(txs, query.window)
    val monthly = query.kind == SpanKind.YEAR || query.kind == SpanKind.ALL ||
        (bounds.last - bounds.first + 1) > 45
    val dates = if (monthly) emptyList() else (bounds.first..bounds.last).map { LocalDate.ofEpochDay(it) }
    val dayCount = (bounds.last - bounds.first + 1).toInt().coerceAtLeast(1)
    val dayAverage = OverviewMath.dayAverageMinor(total, dayCount)
    val weekAverage = OverviewMath.weekAverageMinor(total, dayCount)
    val categoryType = if (selected == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val byParent = Ledger.totalsByCategory(txs, categories, query.window, selected, rates)
    val byId = categories.associateBy { it.id }
    val ranked = categories
        .filter { it.parentId == null && it.type == categoryType }
        .map { it to (byParent[it.id] ?: 0L) }
        .filter { it.second > 0L }
        .sortedByDescending { it.second }
    val limit = OverviewMath.namedCategoryLimit(ranked.size)
    val shown = if (limit == null) ranked else ranked.take(limit)
    val rest = if (limit == null) 0L else ranked.drop(limit).sumOf { it.second }
    val shares = shown.map { (category, amount) ->
        ShareUi(
            name = category.name,
            hex = category.colorHex,
            iconKey = category.iconKey,
            amountText = show(amount),
            percent = OverviewMath.percentOf(amount, total),
        )
    } + if (rest > 0L) {
        listOf(
            ShareUi(
                name = tr(settings.english, "Ещё...", "More..."),
                hex = MoreGray,
                iconKey = "more",
                amountText = show(rest),
                percent = OverviewMath.percentOf(rest, total),
                more = true,
            ),
        )
    } else {
        emptyList()
    }
    val dayAmounts = HashMap<Long, MutableMap<Long, Long>>()
    for (tx in txs) {
        if (tx.type != selected || !Ledger.inWindow(tx, query.window)) continue
        val categoryId = tx.categoryId ?: continue
        val category = byId[categoryId] ?: continue
        val parentId = category.parentId ?: categoryId
        val bucket = dayAmounts.getOrPut(tx.dateEpochDay) { HashMap() }
        bucket[parentId] = (bucket[parentId] ?: 0L) + Ledger.baseMagnitude(tx, rates)
    }
    val days = if (monthly) {
        monthBuckets(bounds).map { month ->
            val parts = HashMap<Long, Long>()
            dayAmounts.forEach { (epoch, amounts) ->
                if (YearMonth.from(LocalDate.ofEpochDay(epoch)) == month) {
                    amounts.forEach { (id, amount) -> parts[id] = (parts[id] ?: 0L) + amount }
                }
            }
            DayBarUi(barParts(parts, byId), UiDates.monthShort(month, settings.english))
        }
    } else {
        val weekStart = if (settings.weekStartsOnSunday) DayOfWeek.SUNDAY else DayOfWeek.MONDAY
        val labels = OverviewMath.axisLabels(dates, weekStart) { date ->
            UiDates.monthShort(YearMonth.from(date), settings.english).lowercase(Locale.US)
        }
        dates.mapIndexed { index, date ->
            DayBarUi(barParts(dayAmounts[date.toEpochDay()].orEmpty(), byId), labels[index])
        }
    }
    val axis = OverviewMath.niceAxis(days.maxOfOrNull { day -> day.parts.sumOf { it.amount } } ?: 0L)
    return OverviewUiState(
        expenseText = show(expense),
        incomeText = show(income),
        expenseSelected = selected == TransactionType.EXPENSE,
        days = days,
        axisTop = OverviewMath.axisTick(axis, currency),
        axisMid = OverviewMath.axisTick(axis / 2, currency),
        axisMax = axis,
        dayText = show(dayAverage),
        weekText = show(weekAverage),
        monthText = show(total),
        periodTitle = when (query.kind) {
            SpanKind.DAY -> tr(settings.english, "День", "Day")
            SpanKind.WEEK -> tr(settings.english, "Неделя", "Week")
            SpanKind.YEAR -> tr(settings.english, "Год", "Year")
            SpanKind.ALL -> tr(settings.english, "Всё", "All")
            SpanKind.RANGE -> tr(settings.english, "Период", "Period")
            SpanKind.MONTH -> tr(settings.english, "Месяц", "Month")
        },
        shares = shares,
        english = settings.english,
    )
}

private fun barParts(amounts: Map<Long, Long>, byId: Map<Long, CategoryEntity>): List<BarPartUi> =
    amounts.entries
        .sortedWith(compareByDescending<Map.Entry<Long, Long>> { it.value }.thenBy { it.key })
        .map { (id, amount) -> BarPartUi(byId[id]?.colorHex ?: MoreGray, amount) }

private fun monthBuckets(bounds: LongRange): List<YearMonth> {
    val months = mutableListOf<YearMonth>()
    var cursor = YearMonth.from(LocalDate.ofEpochDay(bounds.first))
    val end = YearMonth.from(LocalDate.ofEpochDay(bounds.last))
    while (!cursor.isAfter(end)) {
        months += cursor
        cursor = cursor.plusMonths(1)
    }
    return months
}

private fun chartBounds(txs: List<TransactionEntity>, window: LongRange?): LongRange {
    if (window != null) return window
    val days = txs.map { it.dateEpochDay }
    if (days.isEmpty()) {
        val today = LocalDate.now().toEpochDay()
        return today..today
    }
    return days.min()..days.max()
}

@Composable
fun OverviewScreen(
    month: YearMonth,
    window: LongRange?,
    kind: SpanKind,
    modifier: Modifier = Modifier,
    viewModel: OverviewViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(month, window, kind) { viewModel.setPeriod(month, window, kind) }
    val english = state.english
    val accent = if (state.expenseSelected) ExpensePink else IncomeGreen
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeCard(
                title = tr(english, "Расходы", "Expenses"),
                amount = state.expenseText,
                color = ExpensePink,
                selected = state.expenseSelected,
                onClick = { viewModel.select(TransactionType.EXPENSE) },
                modifier = Modifier.weight(1f),
            )
            ModeCard(
                title = tr(english, "Доходы", "Income"),
                amount = state.incomeText,
                color = IncomeGreen,
                selected = !state.expenseSelected,
                onClick = { viewModel.select(TransactionType.INCOME) },
                modifier = Modifier.weight(1f),
            )
        }
        DailyBars(state, Modifier.fillMaxWidth().padding(top = 12.dp).height(188.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip(tr(english, "День (сред.)", "Day (avg.)"), state.dayText, accent, Modifier.weight(1f))
            StatChip(tr(english, "Неделя (сред.)", "Week (avg.)"), state.weekText, accent, Modifier.weight(1f))
            StatChip(state.periodTitle, state.monthText, accent, Modifier.weight(1f))
        }
        state.shares.forEach { share ->
            ShareRow(share)
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    amount: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(CardShape)
            .background(if (selected) color else muted(color))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
        Text(
            amount,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun muted(color: Color): Color {
    val base = Color(0xFF121416)
    return Color(
        red = base.red * 0.58f + color.red * 0.42f,
        green = base.green * 0.58f + color.green * 0.42f,
        blue = base.blue * 0.58f + color.blue * 0.42f,
    )
}

@Composable
private fun ShareRow(share: ShareUi) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Visuals.color(share.hex)),
            contentAlignment = Alignment.Center,
        ) {
            if (share.more) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color.White)
            } else {
                Icon(Visuals.icon(share.iconKey), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(share.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(share.amountText, fontWeight = FontWeight.Medium)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(share.percent.coerceIn(0, 100) / 100f)
                        .height(14.dp)
                        .background(Visuals.color(share.hex)),
                )
                Text(
                    "${share.percent}%",
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun StatChip(title: String, amount: String, amountColor: Color, modifier: Modifier) {
    Column(
        modifier.clip(CardShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            amount,
            color = amountColor,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DailyBars(state: OverviewUiState, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier) {
        val days = state.days
        if (days.isEmpty()) return@Canvas
        val labelStyle = TextStyle(color = labelColor, fontSize = 10.sp)
        val topMeasured = measurer.measure(state.axisTop, labelStyle)
        val midMeasured = measurer.measure(state.axisMid, labelStyle)
        val labelHeight = 22.dp.toPx()
        val gutter = topMeasured.size.width.coerceAtLeast(midMeasured.size.width).toFloat() + 8.dp.toPx()
        val chartHeight = size.height - labelHeight
        val chartWidth = (size.width - gutter).coerceAtLeast(1f)
        val scale = state.axisMax.coerceAtLeast(1L).toFloat()
        val gap = 2.dp.toPx()
        val barWidth = ((chartWidth - gap * (days.size - 1)) / days.size).coerceAtLeast(1f)
        val grid = labelColor.copy(alpha = 0.35f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
        val spans = mutableListOf<LabelSpan>()
        days.forEachIndexed { index, day ->
            val label = day.label ?: return@forEachIndexed
            val width = measurer.measure(label, labelStyle).size.width.toFloat()
            val x = index * (barWidth + gap)
            val maxLeft = (chartWidth - width).coerceAtLeast(0f)
            val raw = when (index) {
                0 -> x
                days.lastIndex -> x + barWidth - width
                else -> x + barWidth / 2f - width / 2f
            }
            val left = raw.coerceIn(0f, maxLeft)
            spans += LabelSpan(index, left, left + width)
        }
        val visible = OverviewMath.visibleLabelIndices(spans).toSet()
        val leftByIndex = spans.associate { it.index to it.left }
        drawLine(grid, Offset(0f, 0f), Offset(chartWidth, 0f), pathEffect = dash)
        drawLine(grid, Offset(0f, chartHeight / 2f), Offset(chartWidth, chartHeight / 2f), pathEffect = dash)
        days.forEachIndexed { index, day ->
            if (index !in visible) return@forEachIndexed
            val center = index * (barWidth + gap) + barWidth / 2f
            drawLine(grid, Offset(center, 0f), Offset(center, chartHeight), pathEffect = dash)
        }
        days.forEachIndexed { index, day ->
            if (day.parts.isEmpty()) return@forEachIndexed
            val x = index * (barWidth + gap)
            var top = chartHeight
            day.parts.forEach { part ->
                val height = chartHeight * part.amount / scale
                top -= height
                drawRect(Visuals.color(part.hex), Offset(x, top), Size(barWidth, height))
            }
        }
        days.forEachIndexed { index, day ->
            if (index !in visible) return@forEachIndexed
            val label = day.label ?: return@forEachIndexed
            drawText(
                measurer,
                label,
                topLeft = Offset(leftByIndex[index] ?: 0f, chartHeight + 4.dp.toPx()),
                style = labelStyle,
            )
        }
        drawText(topMeasured, topLeft = Offset(chartWidth + 6.dp.toPx(), 0f))
        drawText(
            midMeasured,
            topLeft = Offset(chartWidth + 6.dp.toPx(), chartHeight / 2f - midMeasured.size.height / 2f),
        )
    }
}
