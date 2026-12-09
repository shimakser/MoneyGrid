package by.shimakser.moneygrid.ui.screens.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.AnalysisMath
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.SpanKind
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.components.CurrencyPickerDialog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

data class ValueRowUi(
    val label: String,
    val cells: List<String>,
    val summary: Boolean = false,
)

data class AnalysisUiState(
    val year: Int = YearMonth.now().year,
    val yearLabel: String = year.toString(),
    val categories: List<String> = emptyList(),
    val expenseRows: List<MatrixRowUi> = emptyList(),
    val expenseSum: MatrixRowUi = MatrixRowUi("", null, "", "", "", emptyList()),
    val expenseAvg: MatrixRowUi = MatrixRowUi("", null, "", "", "", emptyList()),
    val flowRows: List<FlowRowUi> = emptyList(),
    val flowSum: FlowRowUi = FlowRowUi("", "", "", ""),
    val incomeHeaders: List<String> = emptyList(),
    val incomeRows: List<ValueRowUi> = emptyList(),
    val averageIncome: List<ValueRowUi> = emptyList(),
    val averageLeft: List<String> = emptyList(),
    val historyRows: List<ValueRowUi> = emptyList(),
    val currencyPrimary: String = "USD",
    val currencySecondary: String = "BYN",
)

class AnalysisViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val month = MutableStateFlow(YearMonth.now())
    private val window = MutableStateFlow<LongRange?>(Period.days(YearMonth.now()))
    private val kind = MutableStateFlow(SpanKind.MONTH)

    val uiState = combine(
        combine(
            repository.observeAccountsWithBalance(),
            repository.observeTransactions(),
            repository.observeCategories(),
            combine(repository.observeMonthRates(), repository.observeRates()) { monthRates, exchange ->
                monthRates to exchange
            },
        ) { accounts, txs, categories, ratePair ->
            YearSlice(accounts, txs, categories, ratePair.first, ratePair.second)
        },
        combine(month, window, kind) { period, selectedWindow, selectedKind ->
            Triple(period, selectedWindow, selectedKind)
        },
        ServiceLocator.settings.settings,
    ) { slice, held, settings ->
        val (period, selectedWindow, selectedKind) = held
        val secondary = settings.analysisSecondary.ifBlank { settings.baseCurrency }
        val visible = if (selectedWindow == null) slice.txs else slice.txs.filter { it.dateEpochDay in selectedWindow }
        buildAnalysis(
            slice.copy(txs = visible),
            period,
            settings.monthStartDay,
            settings.english,
            settings.analysisPrimary.ifBlank { "USD" },
            secondary,
            allYears = selectedKind == SpanKind.ALL,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalysisUiState())

    fun setAnalysisCurrency(primary: Boolean, code: String) {
        ServiceLocator.settings.update { current ->
            if (primary) current.copy(analysisPrimary = code) else current.copy(analysisSecondary = code)
        }
    }

    fun setPeriod(value: YearMonth, selectedWindow: LongRange?, selectedKind: SpanKind) {
        month.value = value
        window.value = selectedWindow
        kind.value = selectedKind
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
    period: YearMonth,
    monthStart: Int,
    english: Boolean,
    primaryCurrency: String,
    secondaryCurrency: String,
    allYears: Boolean = false,
): AnalysisUiState {
    val parents = slice.categories
        .filter { it.parentId == null && it.type == CategoryType.EXPENSE }
        .sortedBy { it.sortOrder }
    val incomeColumns = incomeColumns(slice.categories)
    val currencies = listOf(primaryCurrency, secondaryCurrency)
    val years = if (allYears) {
        val found = slice.txs.map { java.time.LocalDate.ofEpochDay(it.dateEpochDay).year }.distinct().sorted()
        if (found.isEmpty()) listOf(period.year) else found
    } else {
        listOf(period.year)
    }
    val months = years.flatMap { year -> (1..12).map { YearMonth.of(year, it) } }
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
        yearLabel = when {
            years.size > 1 -> "${years.first()}–${years.last()}"
            else -> years.first().toString()
        },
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
        incomeHeaders = incomeColumns.map { it.name },
        incomeRows = incomeTable(
            buckets, incomeColumns, slice.categories, primaryCurrency, slice.exchange, period.year, english,
        ),
        averageIncome = incomeColumns.map { category ->
            ValueRowUi(
                label = category.name,
                cells = currencies.map { currency ->
                    val values = buckets.map { bucket ->
                        renderMinor(directIncome(bucket, category, slice.categories), currency, bucket.rate, slice.exchange)
                    }
                    val active = incomeActive.zip(values) { hasIncome, value -> hasIncome && value != null }
                    moneyOrDash(AnalysisMath.average(values.map { it ?: 0L }, active), currency)
                },
            )
        },
        averageLeft = currencies.map { currency ->
            averageRemainder(buckets, incomeActive, expenseActive, currency, slice.exchange)
        },
        historyRows = savingsHistory(slice, months, monthStart, currencies, english),
        currencyPrimary = primaryCurrency,
        currencySecondary = secondaryCurrency,
    )
}

private fun incomeColumns(categories: List<CategoryEntity>): List<CategoryEntity> {
    val income = categories.filter { it.type == CategoryType.INCOME }
    val parents = income.filter { it.parentId == null }.sortedBy { it.sortOrder }
    return parents.flatMap { parent ->
        val children = income.filter { it.parentId == parent.id }.sortedBy { it.sortOrder }
        listOf(parent) + children
    }
}

/** Amount booked on this category itself. A parent does not include its subcategories. */
private fun directIncome(bucket: MonthBucket, category: CategoryEntity, categories: List<CategoryEntity>): Long {
    val children = if (category.parentId != null) emptyList() else categories.filter { it.parentId == category.id }.map { it.id }
    return AnalysisMath.directShare(bucket.incomeByCategory, category.id, children)
}

private fun incomeTable(
    buckets: List<MonthBucket>,
    columns: List<CategoryEntity>,
    categories: List<CategoryEntity>,
    currency: String,
    exchange: List<ExchangeRateEntity>,
    year: Int,
    english: Boolean,
): List<ValueRowUi> {
    val months = buckets.map { bucket ->
        ValueRowUi(
            label = monthLabel(bucket.month, english),
            cells = columns.map { category ->
                val minor = renderMinor(directIncome(bucket, category, categories), currency, bucket.rate, exchange)
                moneyOrDash(minor, currency)
            },
        )
    }
    val sum = ValueRowUi(
        label = year.toString(),
        cells = columns.map { category ->
            val values = buckets.map { bucket ->
                renderMinor(directIncome(bucket, category, categories), currency, bucket.rate, exchange)
            }
            moneyOrDash(sumKnown(values), currency)
        },
        summary = true,
    )
    return months + sum
}

/**
 * BYN is the ledger amount. USD uses the manual month rate. Any other currency
 * uses the stored exchange rate and is blank when that rate is missing.
 * A zero amount stays zero even without a rate.
 */
private fun renderMinor(
    bynMinor: Long,
    currency: String,
    usdRate: Double?,
    exchange: List<ExchangeRateEntity>,
): Long? {
    if (bynMinor == 0L) return 0L
    if (currency == Money.BASE_CURRENCY) return bynMinor
    if (currency == "USD") return AnalysisMath.usdMinor(bynMinor, usdRate)
    val known = exchange.any { rate ->
        (rate.baseCurrency == Money.BASE_CURRENCY && rate.quoteCurrency == currency) ||
            (rate.quoteCurrency == Money.BASE_CURRENCY && rate.baseCurrency == currency)
    }
    if (!known) return null
    return Rates.fromBase(bynMinor, currency, exchange)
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

private fun averageRemainder(
    buckets: List<MonthBucket>,
    incomeActive: List<Boolean>,
    expenseActive: List<Boolean>,
    currency: String,
    exchange: List<ExchangeRateEntity>,
): String {
    val left = buckets.map { bucket ->
        val income = renderMinor(bucket.incomeByn, currency, bucket.rate, exchange)
        val expense = renderMinor(bucket.expenseByn, currency, bucket.rate, exchange)
        if (income == null || expense == null) null else income - expense
    }
    val active = incomeActive.zip(expenseActive) { income, expense -> income || expense }
        .zip(left) { busy, value -> busy && value != null }
    return moneyOrDash(AnalysisMath.average(left.map { it ?: 0L }, active), currency)
}

private fun savingsHistory(
    slice: YearSlice,
    months: List<YearMonth>,
    monthStart: Int,
    currencies: List<String>,
    english: Boolean,
): List<ValueRowUi> {
    fun deposits(month: YearMonth): Long = savingsInflowBase(slice, month, monthStart)
    fun rate(month: YearMonth): Double? =
        slice.rates.firstOrNull { it.periodKey == Period.key(month) && it.currency == "USD" }?.bynPerUnit
    val rows = months.map { month ->
        ValueRowUi(
            label = monthLabel(month, english),
            cells = currencies.map { currency ->
                moneyOrDash(renderMinor(deposits(month), currency, rate(month), slice.exchange), currency)
            },
        )
    }
    val sum = ValueRowUi(
        label = tr(english, "сумма", "sum"),
        cells = currencies.map { currency ->
            val values = months.map { month -> renderMinor(deposits(month), currency, rate(month), slice.exchange) }
            moneyOrDash(sumKnown(values), currency)
        },
        summary = true,
    )
    return rows + sum
}

/** Income credited to a savings account plus transfers into it, in BYN minor units. */
private fun savingsInflowBase(slice: YearSlice, month: YearMonth, monthStart: Int): Long {
    val ids = slice.accounts
        .filter { !it.account.archived && it.account.type == AccountType.SAVINGS }
        .map { it.account.id }
        .toSet()
    if (ids.isEmpty()) return 0L
    var sum = 0L
    for (tx in slice.txs) {
        if (!Ledger.inMonth(tx, month, monthStart)) continue
        when (tx.type) {
            TransactionType.INCOME -> if (tx.accountId in ids) sum += Ledger.baseMagnitude(tx, slice.exchange)
            TransactionType.TRANSFER -> {
                val target = tx.toAccountId
                if (target != null && target in ids) {
                    sum += Rates.toBase(tx.amount2Minor ?: tx.amountMinor, tx.currency2 ?: tx.currency, slice.exchange)
                }
            }
            TransactionType.EXPENSE -> Unit
        }
    }
    return sum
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
    window: LongRange?,
    kind: SpanKind,
    modifier: Modifier = Modifier,
    viewModel: AnalysisViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var rateKey by remember { mutableStateOf<Int?>(null) }
    var currencySlot by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(month, window, kind) { viewModel.setPeriod(month, window, kind) }
    val currentKey = Period.key(month)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        AnalysisCard(
            title = tr(english, "Расходы ${state.yearLabel}", "Expenses ${state.yearLabel}"),
            caption = tr(english, "Курс — сколько BYN за 1 USD. Нажмите, чтобы изменить.", "Rate is BYN per 1 USD. Tap to change."),
        ) {
            Matrix(
                headers = listOf(
                    tr(english, "Месяц", "Month"),
                    tr(english, "Курс $", "Rate $"),
                    tr(english, "Расход $", "Expense $"),
                    tr(english, "Расход BYN", "Expense BYN"),
                ) + state.categories,
                rows = state.expenseRows + state.expenseSum + state.expenseAvg,
                currentKey = currentKey,
                onRate = { rateKey = it },
            )
        }
        AnalysisCard(title = tr(english, "Доходы, расходы, остаток", "Income, expenses, remainder")) {
            FlowTable(state.flowRows + state.flowSum, english)
        }
        AnalysisCard(
            title = tr(english, "Доход, ${state.currencyPrimary}", "Income, ${state.currencyPrimary}"),
            caption = tr(
                english,
                "Колонка категории — только то, что записано на неё саму, без подкатегорий.",
                "A category column is only what was booked on it, without its subcategories.",
            ),
        ) {
            if (state.incomeHeaders.isEmpty()) {
                Text(
                    tr(english, "Нет категорий дохода.", "No income categories."),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ValueTable(
                    headers = listOf(tr(english, "Месяц", "Month")) + state.incomeHeaders,
                    rows = state.incomeRows,
                )
            }
        }
        AnalysisCard(
            title = tr(english, "Средний доход", "Average income"),
            caption = tr(english, "Нажмите валюту, чтобы заменить её.", "Tap a currency to change it."),
        ) {
            ValueTable(
                headers = listOf(""),
                rows = state.averageIncome + ValueRowUi(
                    label = tr(english, "Средний остаток", "Average remainder"),
                    cells = state.averageLeft,
                    summary = true,
                ),
                currencyHeaders = listOf(state.currencyPrimary, state.currencySecondary),
                onCurrency = { currencySlot = it },
            )
        }
        AnalysisCard(
            title = tr(english, "История", "History"),
            caption = tr(english, "Пополнения всех сберегательных счетов за месяц.", "Top-ups of every savings account in the month."),
        ) {
            ValueTable(
                headers = listOf(tr(english, "Месяц", "Month")),
                rows = state.historyRows,
                currencyHeaders = listOf(state.currencyPrimary, state.currencySecondary),
                onCurrency = { currencySlot = it },
            )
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
    val slot = currencySlot
    if (slot != null) {
        CurrencyPickerDialog(
            english = english,
            selected = if (slot) state.currencyPrimary else state.currencySecondary,
            title = tr(english, "Валюта", "Currency"),
            onDismiss = { currencySlot = null },
            onPick = { code ->
                viewModel.setAnalysisCurrency(slot, code)
                currencySlot = null
            },
        )
    }
}

@Composable
private fun AnalysisCard(title: String, caption: String? = null, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(bottom = 8.dp),
    ) {
        Text(
            title,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (caption != null) {
            Text(
                caption,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        content()
    }
}

@Composable
private fun Matrix(headers: List<String>, rows: List<MatrixRowUi>, currentKey: Int, onRate: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Row(Modifier.background(MaterialTheme.colorScheme.surface)) {
                headers.forEach { Cell(it, header = true) }
            }
            HorizontalDivider()
            var summaryOpen = false
            rows.forEach { row ->
                val summary = row.periodKey == null
                if (summary && !summaryOpen) {
                    summaryOpen = true
                    HorizontalDivider()
                }
                val tint = when {
                    summary -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    row.periodKey == currentKey -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else -> Color.Transparent
                }
                Row(Modifier.background(tint)) {
                    Cell(row.label, header = summary)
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
    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            FlowCell(tr(english, "Месяц", "Month"), header = true)
            FlowCell(tr(english, "Доходы $", "Income $"), header = true)
            FlowCell(tr(english, "Расходы $", "Expenses $"), header = true)
            FlowCell(tr(english, "Остаток $", "Remainder $"), header = true)
        }
        HorizontalDivider()
        rows.forEach { row ->
            if (row.summary) HorizontalDivider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (row.summary) MaterialTheme.colorScheme.surface.copy(alpha = 0.55f) else Color.Transparent),
            ) {
                FlowCell(row.label, emphasize = row.summary)
                FlowCell(row.income, emphasize = row.summary)
                FlowCell(row.expense, emphasize = row.summary)
                FlowCell(row.left, emphasize = row.summary)
            }
        }
    }
}

@Composable
private fun ValueTable(
    headers: List<String>,
    rows: List<ValueRowUi>,
    currencyHeaders: List<String> = emptyList(),
    onCurrency: ((Boolean) -> Unit)? = null,
) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Row {
                headers.forEach { Cell(it, header = true) }
                currencyHeaders.forEachIndexed { index, code ->
                    Cell(code, header = true, onClick = { onCurrency?.invoke(index == 0) })
                }
            }
            HorizontalDivider()
            var summaryOpen = false
            rows.forEach { row ->
                if (row.summary && !summaryOpen) {
                    summaryOpen = true
                    HorizontalDivider()
                }
                Row(
                    Modifier.background(
                        if (row.summary) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f) else Color.Transparent,
                    ),
                ) {
                    Cell(row.label, header = row.summary)
                    row.cells.forEach { Cell(it, header = row.summary) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.FlowCell(text: String, header: Boolean = false, emphasize: Boolean = false) {
    Text(
        text = text,
        modifier = Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 7.dp),
        fontWeight = if (header || emphasize) FontWeight.SemiBold else FontWeight.Normal,
        color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun Cell(text: String, header: Boolean = false, wide: Boolean = true, onClick: (() -> Unit)? = null) {
    Text(
        text = text,
        modifier = Modifier
            .width(if (wide) 108.dp else 96.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
        color = when {
            onClick != null -> MaterialTheme.colorScheme.primary
            header -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onSurface
        },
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
