package by.shimakser.moneygrid.ui.screens.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.MonthRateEntity
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.AnalysisMath
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private val MONTH_NAMES = listOf(
    "январь", "февраль", "март", "апрель", "май", "июнь",
    "июль", "август", "сентябрь", "октябрь", "ноябрь", "декабрь",
)
private val MONTH_NAMES_EN = listOf(
    "january", "february", "march", "april", "may", "june",
    "july", "august", "september", "october", "november", "december",
)

data class MatrixRowUi(
    val label: String,
    val periodKey: Int?,
    val rate: String,
    val usd: String,
    val byn: String,
    val cells: List<String>,
)

data class FlowRowUi(
    val label: String,
    val income: String,
    val expense: String,
    val left: String,
    val summary: Boolean = false,
)

data class HistoryRowUi(
    val label: String,
    val before: String,
    val after: String,
    val plus: String,
)

data class HistoryBlockUi(
    val title: String,
    val rows: List<HistoryRowUi>,
)

data class AnalysisUiState(
    val year: Int = YearMonth.now().year,
    val categories: List<String> = emptyList(),
    val expenseRows: List<MatrixRowUi> = emptyList(),
    val expenseSum: MatrixRowUi = MatrixRowUi("", null, "", "", "", emptyList()),
    val expenseAvg: MatrixRowUi = MatrixRowUi("", null, "", "", "", emptyList()),
    val flowRows: List<FlowRowUi> = emptyList(),
    val flowSum: FlowRowUi = FlowRowUi("", "", "", ""),
    val averageIncome: List<Pair<String, String>> = emptyList(),
    val averageLeft: String = "—",
    val histories: List<HistoryBlockUi> = emptyList(),
)

class AnalysisViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val month = MutableStateFlow(YearMonth.now())

    val uiState = combine(
        combine(
            repository.observeAccountsWithBalance(),
            repository.observeTransactions(),
            repository.observeCategories(),
            combine(repository.observeMonthRates(), repository.observeRates()) { monthRates, exchange ->
                monthRates to exchange
            },
            repository.observeGoals(),
        ) { accounts, txs, categories, ratePair, goals ->
            YearSlice(accounts, txs, categories, ratePair.first, ratePair.second, goals)
        },
        repository.observeGoalLinks(),
        month,
        ServiceLocator.settings.settings,
    ) { slice, links, period, settings ->
        buildAnalysis(slice, links, period, settings.monthStartDay, settings.english)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalysisUiState())

    fun setMonth(value: YearMonth) {
        month.value = value
    }

    fun setRate(periodKey: Int, text: String) {
        val rate = text.trim().replace(',', '.').toDoubleOrNull()
        viewModelScope.launch { repository.setMonthRate(periodKey, rate) }
    }
}

private data class YearSlice(
    val accounts: List<AccountWithBalance>,
    val txs: List<by.shimakser.moneygrid.data.local.entity.TransactionEntity>,
    val categories: List<CategoryEntity>,
    val rates: List<MonthRateEntity>,
    val exchange: List<ExchangeRateEntity>,
    val goals: List<by.shimakser.moneygrid.data.local.entity.GoalEntity>,
)

private data class MonthBucket(
    val month: YearMonth,
    val expenseByCategory: Map<Long, Long>,
    val incomeByCategory: Map<Long, Long>,
    val expenseByn: Long,
    val incomeByn: Long,
    val rate: Double?,
)

private fun buildAnalysis(
    slice: YearSlice,
    links: List<by.shimakser.moneygrid.data.local.entity.GoalAccountEntity>,
    period: YearMonth,
    monthStart: Int,
    english: Boolean,
): AnalysisUiState {
    val parents = slice.categories
        .filter { it.parentId == null && it.type == CategoryType.EXPENSE }
        .sortedBy { it.sortOrder }
    val incomeLines = incomeLines(slice.categories)
    val months = (1..12).map { YearMonth.of(period.year, it) }
    val buckets = months.map { month ->
        val key = Period.key(month)
        MonthBucket(
            month = month,
            expenseByCategory = Ledger.totalsByCategory(
                slice.txs, slice.categories, month, TransactionType.EXPENSE, slice.exchange, monthStart,
            ),
            incomeByCategory = Ledger.totalsByCategory(
                slice.txs, slice.categories, month, TransactionType.INCOME, slice.exchange, monthStart,
            ),
            expenseByn = Ledger.total(slice.txs, month, TransactionType.EXPENSE, slice.exchange, monthStart),
            incomeByn = Ledger.total(slice.txs, month, TransactionType.INCOME, slice.exchange, monthStart),
            rate = slice.rates.firstOrNull { it.periodKey == key && it.currency == "USD" }?.bynPerUnit,
        )
    }
    val expenseActive = buckets.map { it.expenseByn != 0L }
    val incomeActive = buckets.map { it.incomeByn != 0L }
    val expenseRows = buckets.map { bucket ->
        MatrixRowUi(
            label = monthLabel(bucket.month, english),
            periodKey = Period.key(bucket.month),
            rate = rateText(bucket.rate),
            usd = moneyOrDash(AnalysisMath.usdMinor(bucket.expenseByn, bucket.rate), "USD"),
            byn = Money.format(bucket.expenseByn),
            cells = parents.map { Money.format(bucket.expenseByCategory[it.id] ?: 0L) },
        )
    }
    val usdExpenses = buckets.map { AnalysisMath.usdMinor(it.expenseByn, it.rate) }
    val usdIncomes = buckets.map { AnalysisMath.usdMinor(it.incomeByn, it.rate) }
    return AnalysisUiState(
        year = period.year,
        categories = parents.map { it.name },
        expenseRows = expenseRows,
        expenseSum = MatrixRowUi(
            label = tr(english, "сумма", "sum"),
            periodKey = null,
            rate = "",
            usd = moneyOrDash(sumKnown(usdExpenses), "USD"),
            byn = Money.format(buckets.sumOf { it.expenseByn }),
            cells = parents.map { category -> Money.format(buckets.sumOf { it.expenseByCategory[category.id] ?: 0L }) },
        ),
        expenseAvg = MatrixRowUi(
            label = tr(english, "среднее", "average"),
            periodKey = null,
            rate = "",
            usd = moneyOrDash(
                AnalysisMath.average(
                    usdExpenses.map { it ?: 0L },
                    expenseActive.zip(usdExpenses) { active, usd -> active && usd != null },
                ),
                "USD",
            ),
            byn = plainOrDash(AnalysisMath.average(buckets.map { it.expenseByn }, expenseActive)),
            cells = parents.map { category ->
                val values = buckets.map { it.expenseByCategory[category.id] ?: 0L }
                plainOrDash(AnalysisMath.average(values, expenseActive))
            },
        ),
        flowRows = buckets.mapIndexed { index, bucket ->
            val income = usdIncomes[index]
            val expense = usdExpenses[index]
            FlowRowUi(
                label = monthLabel(bucket.month, english),
                income = moneyOrDash(income, "USD"),
                expense = moneyOrDash(expense, "USD"),
                left = if (income == null || expense == null) "—" else CurrencyFormat.format(income - expense, "USD"),
            )
        },
        flowSum = flowSum(usdIncomes, usdExpenses, english),
        averageIncome = incomeLines.map { category ->
            val values = buckets.map { AnalysisMath.usdMinor(it.incomeByCategory[category.id] ?: 0L, it.rate) }
            val active = incomeActive.zip(values) { hasIncome, usd -> hasIncome && usd != null }
            category.name to moneyOrDash(AnalysisMath.average(values.map { it ?: 0L }, active), "USD")
        },
        averageLeft = averageLeft(usdIncomes, usdExpenses, incomeActive, expenseActive),
        histories = histories(slice, links, months, monthStart, english),
    )
}

private fun incomeLines(categories: List<CategoryEntity>): List<CategoryEntity> {
    val income = categories.filter { it.type == CategoryType.INCOME }
    return income
        .filter { category -> category.parentId != null || income.none { it.parentId == category.id } }
        .sortedBy { it.sortOrder }
}

private fun sumKnown(values: List<Long?>): Long? {
    val known = values.filterNotNull()
    if (known.isEmpty()) return null
    return known.sum()
}

private fun flowSum(incomes: List<Long?>, expenses: List<Long?>, english: Boolean): FlowRowUi {
    val income = sumKnown(incomes)
    val expense = sumKnown(expenses)
    val left = if (income == null || expense == null) null else income - expense
    return FlowRowUi(tr(english, "сумма", "sum"), moneyOrDash(income, "USD"), moneyOrDash(expense, "USD"), moneyOrDash(left, "USD"), summary = true)
}

private fun averageLeft(
    incomes: List<Long?>,
    expenses: List<Long?>,
    incomeActive: List<Boolean>,
    expenseActive: List<Boolean>,
): String {
    val left = incomes.zip(expenses) { income, expense ->
        if (income == null || expense == null) null else income - expense
    }
    val active = incomeActive.zip(expenseActive) { income, expense -> income || expense }
        .zip(left) { busy, value -> busy && value != null }
    return moneyOrDash(AnalysisMath.average(left.map { it ?: 0L }, active), "USD")
}

private fun histories(
    slice: YearSlice,
    links: List<by.shimakser.moneygrid.data.local.entity.GoalAccountEntity>,
    months: List<YearMonth>,
    monthStart: Int,
    english: Boolean,
): List<HistoryBlockUi> {
    val today = YearMonth.now()
    val todayDay = LocalDate.now().toEpochDay()
    return slice.goals.map { goal ->
        val accountIds = links.filter { it.goalId == goal.id }.map { it.accountId }
        val blocks = accountIds.mapNotNull { accountId ->
            val item = slice.accounts.firstOrNull { it.account.id == accountId } ?: return@mapNotNull null
            HistoryBlockUi(
                title = "${goal.name} · ${item.account.name}",
                rows = months.map { month ->
                    val range = Period.days(month, monthStart)
                    val before = Ledger.balanceThrough(item.account.initialBalanceMinor, accountId, slice.txs, range.first - 1)
                    val after = when {
                        month.isAfter(today) -> null
                        month == today -> Ledger.balanceThrough(item.account.initialBalanceMinor, accountId, slice.txs, todayDay)
                        else -> Ledger.balanceThrough(item.account.initialBalanceMinor, accountId, slice.txs, range.last)
                    }
                    HistoryRowUi(
                        label = monthLabel(month, english),
                        before = if (month.isAfter(today)) "—" else CurrencyFormat.format(before, item.account.currency),
                        after = if (after == null) "—" else CurrencyFormat.format(after, item.account.currency),
                        plus = if (after == null) "0" else CurrencyFormat.format(after - before, item.account.currency),
                    )
                },
            )
        }
        blocks
    }.flatten()
}

private fun monthLabel(month: YearMonth, english: Boolean): String {
    val name = if (english) MONTH_NAMES_EN[month.monthValue - 1] else MONTH_NAMES[month.monthValue - 1]
    return "$name ${month.year % 100}"
}

private fun rateText(rate: Double?): String {
    if (rate == null) return "—"
    return rate.toString().trimEnd('0').trimEnd('.')
}

private fun moneyOrDash(minor: Long?, currency: String): String =
    if (minor == null) "—" else CurrencyFormat.format(minor, currency)

private fun plainOrDash(minor: Long?): String = if (minor == null) "—" else Money.format(minor)

@Composable
fun AnalysisScreen(
    month: YearMonth,
    modifier: Modifier = Modifier,
    viewModel: AnalysisViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var rateKey by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(month) { viewModel.setMonth(month) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SectionTitle(tr(english, "Расходы ${state.year}", "Expenses ${state.year}"))
        Text(
            tr(english, "Курс — сколько BYN за 1 USD. Нажмите, чтобы изменить.", "Rate is BYN per 1 USD. Tap to change."),
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Matrix(
            headers = listOf(
                tr(english, "Месяц", "Month"),
                tr(english, "Курс $", "Rate $"),
                tr(english, "Расход $", "Expense $"),
                tr(english, "Расход BYN", "Expense BYN"),
            ) + state.categories,
            rows = state.expenseRows + state.expenseSum + state.expenseAvg,
            onRate = { rateKey = it },
        )
        SectionTitle(tr(english, "Доходы, расходы, остаток", "Income, expenses, remainder"))
        FlowTable(state.flowRows + state.flowSum, english)
        SectionTitle(tr(english, "Средний доход, $", "Average income, $"))
        state.averageIncome.forEach { (name, amount) ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(name, modifier = Modifier.weight(1f))
                Text(amount, fontWeight = FontWeight.Medium)
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(tr(english, "Средний остаток", "Average remainder"), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(state.averageLeft, fontWeight = FontWeight.SemiBold)
        }
        SectionTitle(tr(english, "История", "History"))
        if (state.histories.isEmpty()) {
            Text(
                tr(english, "Появится, когда у цели будет хотя бы один счёт.", "Shows up once a goal has an account."),
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.histories.forEach { block ->
            Text(block.title, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontWeight = FontWeight.Medium)
            HistoryTable(block.rows, english)
        }
    }
    val key = rateKey
    if (key != null) {
        val current = state.expenseRows.firstOrNull { it.periodKey == key }?.rate?.takeUnless { it == "—" }.orEmpty()
        RateDialog(
            initial = current,
            onDismiss = { rateKey = null },
            onSave = { text ->
                viewModel.setRate(key, text)
                rateKey = null
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Matrix(headers: List<String>, rows: List<MatrixRowUi>, onRate: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
        Column {
            Row {
                headers.forEach { Cell(it, header = true) }
            }
            rows.forEach { row ->
                Row {
                    Cell(row.label, header = row.periodKey == null)
                    if (row.periodKey == null) Cell(row.rate) else Cell(row.rate, onClick = { onRate(row.periodKey) })
                    Cell(row.usd)
                    Cell(row.byn)
                    row.cells.forEach { Cell(it) }
                }
            }
        }
    }
}

@Composable
private fun FlowTable(rows: List<FlowRowUi>, english: Boolean) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row {
            Cell(tr(english, "Месяц", "Month"), header = true, wide = false)
            Cell(tr(english, "Доходы $", "Income $"), header = true, wide = false)
            Cell(tr(english, "Расходы $", "Expenses $"), header = true, wide = false)
            Cell(tr(english, "Остаток $", "Remainder $"), header = true, wide = false)
        }
        rows.forEach { row ->
            Row {
                Cell(row.label, header = row.summary, wide = false)
                Cell(row.income, wide = false)
                Cell(row.expense, wide = false)
                Cell(row.left, wide = false)
            }
        }
    }
}

@Composable
private fun HistoryTable(rows: List<HistoryRowUi>, english: Boolean) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
        Column {
            Row {
                Cell(tr(english, "Месяц", "Month"), header = true)
                Cell(tr(english, "Было", "Before"), header = true)
                Cell(tr(english, "Стало", "After"), header = true)
                Cell("plus", header = true)
            }
            rows.forEach { row ->
                Row {
                    Cell(row.label)
                    Cell(row.before)
                    Cell(row.after)
                    Cell(row.plus)
                }
            }
        }
    }
}

@Composable
private fun Cell(text: String, header: Boolean = false, wide: Boolean = true, onClick: (() -> Unit)? = null) {
    Text(
        text = text,
        modifier = Modifier
            .width(if (wide) 108.dp else 96.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(4.dp),
        fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
        color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun RateDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(english, "Курс доллара, BYN", "Dollar rate, BYN")) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(tr(english, "BYN за 1 USD", "BYN per 1 USD")) },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(tr(english, "Сохранить", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Отмена", "Cancel")) } },
    )
}
