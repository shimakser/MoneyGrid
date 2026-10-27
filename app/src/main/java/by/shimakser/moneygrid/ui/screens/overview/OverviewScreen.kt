package by.shimakser.moneygrid.ui.screens.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.components.ProgressRing
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.GridBlue
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil

data class BarPartUi(val hex: String, val amount: Long)
data class DayBarUi(val day: Int, val parts: List<BarPartUi>, val future: Boolean, val label: String?)
data class ShareUi(
    val name: String,
    val hex: String,
    val iconKey: String,
    val amountText: String,
    val percent: Int,
    val more: Boolean = false,
)
data class BudgetLineUi(val name: String, val text: String, val fraction: Float, val hex: String)

data class OverviewUiState(
    val balanceText: String = "р. 0.00",
    val balancePositive: Boolean = true,
    val savedPercent: Int = 0,
    val expenseText: String = "р. 0.00",
    val incomeText: String = "р. 0.00",
    val days: List<DayBarUi> = emptyList(),
    val axisTop: String = "",
    val axisMid: String = "",
    val averageText: String = "р. 0.00",
    val todayText: String = "р. 0.00",
    val weekText: String = "р. 0.00",
    val shares: List<ShareUi> = emptyList(),
    val budgetLines: List<BudgetLineUi> = emptyList(),
    val showBudget: Boolean = true,
    val english: Boolean = false,
)

class OverviewViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val month = MutableStateFlow(YearMonth.now())

    val uiState: StateFlow<OverviewUiState> = combine(
        repository.observeTransactions(),
        repository.observeCategories(),
        repository.observeRates(),
        repository.observeBudgets(),
        combine(month, ServiceLocator.settings.settings) { period, settings -> period to settings },
    ) { txs, categories, rates, budgets, extra ->
        val (period, settings) = extra
        val start = settings.monthStartDay
        val base = settings.baseCurrency
        fun show(byn: Long) = CurrencyFormat.format(Rates.fromBase(byn, base, rates), base)
        val expense = Ledger.total(txs, period, TransactionType.EXPENSE, rates, start)
        val income = Ledger.total(txs, period, TransactionType.INCOME, rates, start)
        val balance = income - expense
        val saved = if (income > 0) ((balance.coerceAtLeast(0) * 100) / income).toInt() else 0
        val today = LocalDate.now()
        val range = Period.days(period, start)
        val byParent = Ledger.totalsByCategory(txs, categories, period, TransactionType.EXPENSE, rates, start)
        val parents = categories.filter { it.parentId == null && it.type == CategoryType.EXPENSE }
        val ranked = parents.map { it to (byParent[it.id] ?: 0L) }.filter { it.second > 0 }.sortedByDescending { it.second }
        val top = ranked.take(3)
        val restAmount = ranked.drop(3).sumOf { it.second }
        val shares = top.map { (category, amount) ->
            ShareUi(
                category.name,
                category.colorHex,
                category.iconKey,
                show(amount),
                if (expense > 0) (amount * 100 / expense).toInt() else 0,
            )
        } + if (restAmount > 0) {
            listOf(ShareUi(tr(settings.english, "Ещё…", "More…"), "#607D8B", "more", show(restAmount), if (expense > 0) (restAmount * 100 / expense).toInt() else 0, more = true))
        } else {
            emptyList()
        }
        val dayParts = HashMap<Int, MutableMap<Long, Long>>()
        txs.filter { it.type == TransactionType.EXPENSE && it.dateEpochDay in range }.forEach { tx ->
            val id = tx.categoryId ?: return@forEach
            val category = categories.firstOrNull { it.id == id }
            val parentId = category?.parentId ?: id
            val day = LocalDate.ofEpochDay(tx.dateEpochDay).dayOfMonth
            val bucket = dayParts.getOrPut(day) { HashMap() }
            bucket[parentId] = (bucket[parentId] ?: 0L) + Ledger.baseMagnitude(tx, rates)
        }
        val monthTag = UiDates.monthShort(period, settings.english)
        val lastDay = period.lengthOfMonth()
        val days = (1..lastDay).map { day ->
            val date = period.atDay(day)
            val future = date.toEpochDay() > today.toEpochDay()
            val parts = dayParts[day].orEmpty().mapNotNull { (id, amount) ->
                val hex = categories.firstOrNull { it.id == id }?.colorHex ?: return@mapNotNull null
                BarPartUi(hex, amount)
            }
            val label = when {
                day == 1 -> "1 $monthTag"
                day == lastDay -> "$day $monthTag"
                day == 5 || day == 12 || day == 19 || day == 26 -> day.toString()
                else -> null
            }
            DayBarUi(day, parts, future, label)
        }
        val elapsed = when {
            today.toEpochDay() < range.first -> 1
            today.toEpochDay() > range.last -> (range.last - range.first + 1).toInt()
            else -> (today.toEpochDay() - range.first + 1).toInt()
        }.coerceAtLeast(1)
        val anchor = when {
            today.toEpochDay() in range -> today
            today.toEpochDay() > range.last -> LocalDate.ofEpochDay(range.last)
            else -> LocalDate.ofEpochDay(range.first)
        }
        val weekStartDow = if (settings.weekStartsOnSunday) DayOfWeek.SUNDAY else DayOfWeek.MONDAY
        var weekStart = anchor
        while (weekStart.dayOfWeek != weekStartDow) weekStart = weekStart.minusDays(1)
        val weekFrom = maxOf(weekStart.toEpochDay(), range.first)
        val weekTo = minOf(anchor.toEpochDay(), range.last)
        val week = txs.filter { tx ->
            tx.type == TransactionType.EXPENSE && tx.dateEpochDay in weekFrom..weekTo
        }.sumOf { Ledger.baseMagnitude(it, rates) }
        val todayAmount = txs.filter { it.type == TransactionType.EXPENSE && it.dateEpochDay == today.toEpochDay() && today.toEpochDay() in range }
            .sumOf { Ledger.baseMagnitude(it, rates) }
        val maxBar = days.maxOfOrNull { day -> day.parts.sumOf { it.amount } } ?: 0L
        val axis = niceAxis(maxBar)
        val monthBudgets = budgets.filter { it.periodYearMonth == null || it.periodYearMonth == Period.key(period) }
        val budgetLines = monthBudgets.mapNotNull { budget ->
            val category = categories.firstOrNull { it.id == budget.categoryId } ?: return@mapNotNull null
            if (category.type != CategoryType.EXPENSE || category.parentId != null) return@mapNotNull null
            val spent = byParent[category.id] ?: 0L
            val limit = Rates.toBase(budget.expectedAmountMinor, budget.currency, rates)
            BudgetLineUi(
                category.name,
                "${show(spent)} / ${show(limit)}",
                if (limit <= 0L) 0f else (spent.toFloat() / limit).coerceIn(0f, 1f),
                category.colorHex,
            )
        }.take(4)
        OverviewUiState(
            balanceText = show(balance),
            balancePositive = balance >= 0,
            savedPercent = saved,
            expenseText = show(expense),
            incomeText = show(income),
            days = days,
            axisTop = show(axis),
            axisMid = show(axis / 2),
            averageText = show(expense / elapsed),
            todayText = show(todayAmount),
            weekText = show(week),
            shares = shares,
            budgetLines = budgetLines,
            showBudget = settings.budgetEnabled,
            english = settings.english,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState())

    fun setMonth(value: YearMonth) { month.value = value }

    private fun niceAxis(maxMinor: Long): Long {
        val major = maxMinor / 100.0
        val step = when {
            major <= 100 -> 50.0
            major <= 500 -> 250.0
            major <= 2_000 -> 1_000.0
            major <= 10_000 -> 2_000.0
            else -> 5_000.0
        }
        val top = ceil((major.coerceAtLeast(1.0)) / step).toInt() * step
        return (top * 100).toLong()
    }
}

@Composable
fun OverviewScreen(
    month: YearMonth,
    modifier: Modifier = Modifier,
    viewModel: OverviewViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(month) { viewModel.setMonth(month) }
    val english = state.english
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr(english, "Баланс", "Balance"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    state.balanceText,
                    color = if (state.balancePositive) IncomeGreen else ExpenseRed,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(contentAlignment = Alignment.Center) {
                ProgressRing(state.savedPercent / 100f, Modifier.size(56.dp), IncomeGreen)
                Text("${state.savedPercent}", fontWeight = FontWeight.SemiBold)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard(tr(english, "Расходы", "Expenses"), state.expenseText, ExpenseRed, Modifier.weight(1f))
            SummaryCard(tr(english, "Доходы", "Income"), state.incomeText, IncomeGreen, Modifier.weight(1f))
        }
        DailyBars(state, Modifier.fillMaxWidth().padding(top = 16.dp).height(180.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip(tr(english, "День (сред.)", "Day (avg)"), state.averageText, Color(0xFFE85A8C), Modifier.weight(1f))
            StatChip(tr(english, "Сегодня", "Today"), state.todayText, ExpenseRed, Modifier.weight(1f))
            StatChip(tr(english, "Неделя", "Week"), state.weekText, Color(0xFFE85A8C), Modifier.weight(1f))
        }
        state.shares.forEach { share ->
            ShareRow(share)
        }
        if (state.showBudget) {
            Text(
                tr(english, "Бюджет", "Budget"),
                color = GridBlue,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
            )
            if (state.budgetLines.isEmpty()) {
                Text(
                    tr(english, "Лимиты на этот месяц не заданы", "No limits for this month"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.budgetLines.forEach { line ->
                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row {
                        Text(line.name, modifier = Modifier.weight(1f))
                        Text(line.text, style = MaterialTheme.typography.bodySmall)
                    }
                    Box(
                        Modifier.fillMaxWidth().padding(top = 4.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(Modifier.fillMaxWidth(line.fraction).height(8.dp).background(Visuals.color(line.hex)))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareRow(share: ShareUi) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(Visuals.color(share.hex)),
            contentAlignment = Alignment.Center,
        ) {
            if (share.more) {
                Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = Color.White)
            } else {
                Icon(Visuals.icon(share.iconKey), contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(share.name, modifier = Modifier.weight(1f))
                Text(share.amountText, fontWeight = FontWeight.Medium)
            }
            Box(
                Modifier.fillMaxWidth().padding(top = 6.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    Modifier.fillMaxWidth(share.percent / 100f).height(16.dp).background(Visuals.color(share.hex)),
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
private fun SummaryCard(title: String, amount: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(color).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Color.White.copy(alpha = 0.9f))
        Text(amount, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun StatChip(title: String, amount: String, amountColor: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(amount, color = amountColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DailyBars(state: OverviewUiState, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier) {
        val days = state.days
        if (days.isEmpty()) return@Canvas
        val labelHeight = 22.dp.toPx()
        val gutter = 64.dp.toPx()
        val chartHeight = size.height - labelHeight
        val chartWidth = size.width - gutter
        val max = days.maxOf { day -> day.parts.sumOf { it.amount } }.coerceAtLeast(1L)
        val gap = 2.dp.toPx()
        val barWidth = ((chartWidth - gap * (days.size - 1)) / days.size).coerceAtLeast(1f)
        val grid = labelColor.copy(alpha = 0.35f)
        drawLine(grid, Offset(0f, 0f), Offset(chartWidth, 0f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        drawLine(grid, Offset(0f, chartHeight / 2), Offset(chartWidth, chartHeight / 2), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        days.forEachIndexed { index, day ->
            val x = index * (barWidth + gap)
            if (day.future || day.parts.isEmpty()) {
                var y = 4f
                while (y < chartHeight) {
                    drawLine(grid, Offset(x, y + barWidth), Offset(x + barWidth, y), strokeWidth = 1f)
                    y += 6f
                }
            } else {
                var top = chartHeight
                day.parts.forEach { part ->
                    val height = chartHeight * part.amount / max.toFloat()
                    top -= height
                    drawRect(Visuals.color(part.hex), Offset(x, top), Size(barWidth, height))
                }
            }
            val label = day.label ?: return@forEachIndexed
            drawText(
                measurer,
                label,
                topLeft = Offset(x, chartHeight + 4.dp.toPx()),
                style = TextStyle(color = labelColor, fontSize = 9.sp),
            )
        }
        drawText(measurer, state.axisTop, topLeft = Offset(chartWidth + 6.dp.toPx(), 0f), style = TextStyle(color = labelColor, fontSize = 10.sp))
        drawText(measurer, state.axisMid, topLeft = Offset(chartWidth + 6.dp.toPx(), chartHeight / 2), style = TextStyle(color = labelColor, fontSize = 10.sp))
    }
}
