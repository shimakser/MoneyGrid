package by.shimakser.moneygrid.ui.screens.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.BudgetEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.SpanKind
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.components.AmountDialog
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import kotlin.math.abs

data class BudgetChipUi(
    val id: Long?,
    val name: String,
    val spentText: String,
    val colorHex: String,
    val iconKey: String,
    val isOther: Boolean,
)

data class SavingsRowUi(
    val accountId: Long,
    val name: String,
    val flowText: String,
    val positive: Boolean,
    val colorHex: String,
    val iconKey: String,
    val currency: String,
)

data class IncomeRowUi(
    val categoryId: Long,
    val name: String,
    val amountText: String,
    val colorHex: String,
    val iconKey: String,
)

data class PlanLineUi(
    val id: Long,
    val kind: String,
    val name: String,
    val spentText: String,
    val budgetText: String,
    val leftText: String,
    val overspent: Boolean,
    val colorHex: String,
    val iconKey: String,
    val currency: String,
)

enum class BudgetPreset { CURRENT, LAST, AVERAGE }

data class BudgetUiState(
    val expenseSpentText: String = "р. 0.00",
    val expenseBudgetText: String = "р. 0.00",
    val chips: List<BudgetChipUi> = emptyList(),
    val savingsFlowText: String = "р. 0.00",
    val savingsBudgetText: String = "р. 0.00",
    val savings: List<SavingsRowUi> = emptyList(),
    val incomeReceivedText: String = "р. 0.00",
    val incomeBudgetText: String = "р. 0.00",
    val incomes: List<IncomeRowUi> = emptyList(),
    val hasPlan: Boolean = false,
    val activePreset: BudgetPreset? = null,
    val expenseRows: List<PlanLineUi> = emptyList(),
    val expenseExtras: List<BudgetChipUi> = emptyList(),
    val expenseLeftText: String = "р. 0",
    val savingsRows: List<PlanLineUi> = emptyList(),
    val savingsExtras: List<BudgetChipUi> = emptyList(),
    val savingsLeftText: String = "р. 0",
    val incomeRows: List<PlanLineUi> = emptyList(),
    val incomeExtras: List<BudgetChipUi> = emptyList(),
    val incomeLeftText: String = "р. 0",
    val gapMinor: Long = 0,
    val gapText: String = "р. 0",
)

private data class BudgetTarget(val kind: String, val id: Long, val currency: String, val title: String)

class BudgetViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val periodState = MutableStateFlow(BudgetPeriod(YearMonth.now(), Period.days(YearMonth.now()), SpanKind.MONTH))

    val uiState: StateFlow<BudgetUiState> = combine(
        repository.observeAccountsWithBalance(),
        repository.observeCategories(),
        repository.observeTransactions(),
        repository.observeBudgets(),
        combine(repository.observeRates(), periodState, ServiceLocator.settings.settings) { rates, held, settings ->
            Triple(rates, held, settings)
        },
    ) { accounts, categories, txs, budgets, extra ->
        val (rates, held, settings) = extra
        val period = held.month
        val window = held.window
        val start = settings.monthStartDay
        val base = settings.baseCurrency
        fun show(byn: Long) = CurrencyFormat.format(Rates.fromBase(byn, base, rates), base)
        val key = Period.key(period)
        val monthBudgets = budgets.filter { it.periodYearMonth == null || it.periodYearMonth == key }
        val expenseTotals = Ledger.totalsByCategory(txs, categories, window, TransactionType.EXPENSE, rates)
        val parents = categories.filter { it.parentId == null && it.type == CategoryType.EXPENSE }
        val ranked = parents.map { it to (expenseTotals[it.id] ?: 0L) }.sortedByDescending { it.second }
        val top = ranked.take(3)
        val rest = ranked.drop(3)
        val chips = top.map { (category, amount) ->
            BudgetChipUi(category.id, category.name, show(amount), category.colorHex, category.iconKey, false)
        } + if (rest.isNotEmpty()) {
            listOf(
                BudgetChipUi(
                    id = null,
                    name = tr(settings.english, "Ещё", "More"),
                    spentText = show(rest.sumOf { it.second }),
                    colorHex = "#607D8B",
                    iconKey = "tag",
                    isOther = true,
                ),
            )
        } else {
            emptyList()
        }
        val expenseSpent = Ledger.total(txs, window, TransactionType.EXPENSE, rates)
        val expenseBudget = monthBudgets.filter { it.categoryId != null }.sumOf { budget ->
            val category = categories.firstOrNull { it.id == budget.categoryId }
            if (category?.type == CategoryType.EXPENSE) Rates.toBase(budget.expectedAmountMinor, budget.currency, rates) else 0L
        }
        val savingsAccounts = accounts.filter { !it.account.archived && it.account.type == AccountType.SAVINGS }
        val savingsRows = savingsAccounts.map { item ->
            val flow = Ledger.accountFlow(item.account.id, txs, window)
            SavingsRowUi(
                accountId = item.account.id,
                name = item.account.name,
                flowText = CurrencyFormat.format(flow, item.account.currency),
                positive = flow >= 0,
                colorHex = item.account.colorHex,
                iconKey = item.account.iconKey,
                currency = item.account.currency,
            )
        }
        val savingsBase = savingsAccounts.sumOf { item ->
            Rates.toBase(Ledger.accountFlow(item.account.id, txs, window), item.account.currency, rates)
        }
        val savingsBudget = monthBudgets.filter { it.accountId != null }.sumOf {
            Rates.toBase(it.expectedAmountMinor, it.currency, rates)
        }
        val incomeTotals = Ledger.totalsByCategory(txs, categories, window, TransactionType.INCOME, rates)
        val incomeCategories = categories.filter { it.parentId == null && it.type == CategoryType.INCOME }
        val incomeRows = incomeCategories.map { category ->
            IncomeRowUi(
                category.id,
                category.name,
                show(incomeTotals[category.id] ?: 0L),
                category.colorHex,
                category.iconKey,
            )
        }
        val incomeReceived = Ledger.total(txs, window, TransactionType.INCOME, rates)
        val incomeBudget = monthBudgets.filter { it.categoryId != null }.sumOf { budget ->
            val category = categories.firstOrNull { it.id == budget.categoryId }
            if (category?.type == CategoryType.INCOME) Rates.toBase(budget.expectedAmountMinor, budget.currency, rates) else 0L
        }
        val stored = budgets.filter { it.periodYearMonth == key && it.expectedAmountMinor > 0L }
        val hasPlan = stored.isNotEmpty()
        val currentSeeds = monthSeeds(period, txs, categories, accounts, rates, start)
        val lastSeeds = monthSeeds(period.minusMonths(1), txs, categories, accounts, rates, start)
        val meanSeeds = averageSeeds(period, txs, categories, accounts, rates, start)
        val activePreset = when {
            samePlan(stored, currentSeeds) -> BudgetPreset.CURRENT
            samePlan(stored, lastSeeds) -> BudgetPreset.LAST
            samePlan(stored, meanSeeds) -> BudgetPreset.AVERAGE
            else -> null
        }
        val expenseParents = categories
            .filter { it.parentId == null && it.type == CategoryType.EXPENSE && !it.archived }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val incomeParents = categories
            .filter { it.parentId == null && it.type == CategoryType.INCOME && !it.archived }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val expenseBuilt = planCategories(expenseParents, expenseTotals, stored, rates, ::show, hasPlan)
        val incomeBuilt = planCategories(incomeParents, incomeTotals, stored, rates, ::show, hasPlan)
        val savingsBuilt = planSavings(savingsAccounts, txs, period, start, stored, rates, hasPlan)
        val gap = expenseBuilt.planBase + savingsBuilt.planBase - incomeBuilt.planBase
        BudgetUiState(
            expenseSpentText = show(if (hasPlan) expenseBuilt.spentBase else expenseSpent),
            expenseBudgetText = show(if (hasPlan) expenseBuilt.planBase else expenseBudget),
            chips = chips,
            savingsFlowText = show(if (hasPlan) savingsBuilt.spentBase else savingsBase),
            savingsBudgetText = show(if (hasPlan) savingsBuilt.planBase else savingsBudget),
            savings = savingsRows,
            incomeReceivedText = show(if (hasPlan) incomeBuilt.spentBase else incomeReceived),
            incomeBudgetText = show(if (hasPlan) incomeBuilt.planBase else incomeBudget),
            incomes = incomeRows,
            hasPlan = hasPlan,
            activePreset = activePreset,
            expenseRows = expenseBuilt.lines,
            expenseExtras = expenseBuilt.extras,
            expenseLeftText = show(expenseBuilt.planBase - expenseBuilt.spentBase),
            savingsRows = savingsBuilt.lines,
            savingsExtras = savingsBuilt.extras,
            savingsLeftText = show(savingsBuilt.planBase - savingsBuilt.spentBase),
            incomeRows = incomeBuilt.lines,
            incomeExtras = incomeBuilt.extras,
            incomeLeftText = show(incomeBuilt.planBase - incomeBuilt.spentBase),
            gapMinor = gap,
            gapText = show(abs(gap)),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetUiState())

    fun setPeriod(month: YearMonth, window: LongRange?, kind: SpanKind) {
        periodState.value = BudgetPeriod(month, window, kind)
    }

    fun setCategoryBudget(categoryId: Long, text: String) = save(categoryId, text, account = false, currency = Money.BASE_CURRENCY)
    fun setAccountBudget(accountId: Long, text: String, currency: String) = save(accountId, text, account = true, currency = currency)

    fun applyPreset(preset: BudgetPreset) {
        viewModelScope.launch {
            val txs = repository.observeTransactions().first()
            val categories = repository.observeCategories().first()
            val accounts = repository.observeAccountsWithBalance().first()
            val rates = repository.observeRates().first()
            val start = ServiceLocator.settings.settings.first().monthStartDay
            val period = periodState.value.month
            val seeds = when (preset) {
                BudgetPreset.CURRENT -> monthSeeds(period, txs, categories, accounts, rates, start)
                BudgetPreset.LAST -> monthSeeds(period.minusMonths(1), txs, categories, accounts, rates, start)
                BudgetPreset.AVERAGE -> averageSeeds(period, txs, categories, accounts, rates, start)
            }
            val key = Period.key(period)
            repository.replaceMonthBudgets(
                key,
                seeds.map { seed ->
                    BudgetEntity(
                        categoryId = seed.categoryId,
                        accountId = seed.accountId,
                        expectedAmountMinor = seed.minor,
                        currency = seed.currency,
                        periodYearMonth = key,
                    )
                },
            )
        }
    }

    fun clearPlan() {
        viewModelScope.launch { repository.replaceMonthBudgets(Period.key(periodState.value.month), emptyList()) }
    }

    private fun save(id: Long, text: String, account: Boolean, currency: String) {
        val amount = Money.toMinorOrNull(text) ?: 0L
        viewModelScope.launch {
            val key = Period.key(periodState.value.month)
            if (account) repository.upsertAccountBudget(id, key, amount, currency)
            else repository.upsertCategoryBudget(id, key, amount, currency)
        }
    }
}

private data class BudgetPeriod(val month: YearMonth, val window: LongRange?, val kind: SpanKind)

private enum class BudgetPage { PLAN, ANALYSIS }

@Composable
fun BudgetScreen(
    month: YearMonth,
    window: LongRange?,
    kind: SpanKind,
    planToken: Int,
    modifier: Modifier = Modifier,
    viewModel: BudgetViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var page by rememberSaveable { mutableStateOf(BudgetPage.PLAN) }
    var target by remember { mutableStateOf<BudgetTarget?>(null) }
    var showOthers by remember { mutableStateOf(false) }
    var planSheet by remember { mutableStateOf(false) }
    var seenPlanToken by remember { mutableIntStateOf(planToken) }
    LaunchedEffect(month, window, kind) { viewModel.setPeriod(month, window, kind) }
    LaunchedEffect(planToken) {
        if (planToken != seenPlanToken) {
            seenPlanToken = planToken
            planSheet = true
        }
    }

    Column(modifier.fillMaxSize()) {
        BudgetPages(page, english) { page = it }
        if (page == BudgetPage.ANALYSIS) {
            AnalysisScreen(month = month, window = window, kind = kind, modifier = Modifier.weight(1f))
        } else {
            Column(Modifier.weight(1f)) {
                BudgetPlan(state, english, Modifier.weight(1f), onChip = { chip ->
                    if (chip.isOther) showOthers = true else if (chip.id != null) {
                        target = BudgetTarget("category", chip.id, Money.BASE_CURRENCY, chip.name)
                    }
                }, onIncome = { row ->
                    target = BudgetTarget("category", row.categoryId, Money.BASE_CURRENCY, row.name)
                }, onSavings = { row ->
                    target = BudgetTarget("account", row.accountId, row.currency, row.name)
                }, onLine = { line ->
                    target = BudgetTarget(line.kind, line.id, line.currency, line.name)
                })
                if (state.hasPlan && state.gapMinor != 0L) {
                    Text(
                        text = if (state.gapMinor > 0) {
                            tr(english, "перерасход ${state.gapText}", "overspent by ${state.gapText}")
                        } else {
                            tr(english, "осталось ${state.gapText}", "left ${state.gapText}")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (state.gapMinor > 0) ExpenseRed else IncomeGreen)
                            .padding(vertical = 12.dp),
                        color = Color.White,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
    if (planSheet) {
        PlanSheet(
            month = month,
            english = english,
            selected = state.activePreset,
            onDismiss = { planSheet = false },
            onPreset = {
                viewModel.applyPreset(it)
                planSheet = false
            },
            onDelete = {
                viewModel.clearPlan()
                planSheet = false
            },
        )
    }

    if (target != null) {
        val current = target!!
        AmountDialog(tr(english, "Бюджет: ${current.title}", "Budget: ${current.title}"), "", { target = null }) { text ->
            if (current.kind == "account") viewModel.setAccountBudget(current.id, text, current.currency)
            else viewModel.setCategoryBudget(current.id, text)
            target = null
        }
    }
    if (showOthers) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showOthers = false },
            title = { Text(tr(english, "Остальные категории", "Other categories")) },
            text = { Text(tr(english, "Их суммы собраны в «Ещё». Лимит задаётся на карточке категории.", "Their amounts are grouped under More. Set the limit on the category card.")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showOthers = false }) { Text("OK") }
            },
        )
    }
}

@Composable
private fun BudgetPages(page: BudgetPage, english: Boolean, onSelect: (BudgetPage) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        BudgetTab(tr(english, "Бюджет", "Budget"), page == BudgetPage.PLAN) { onSelect(BudgetPage.PLAN) }
        BudgetTab(tr(english, "Анализ", "Analysis"), page == BudgetPage.ANALYSIS) { onSelect(BudgetPage.ANALYSIS) }
    }
}

@Composable
private fun BudgetTab(title: String, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            title,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Box(
            Modifier.padding(top = 6.dp).size(width = 72.dp, height = 2.dp)
                .background(if (selected) MaterialTheme.colorScheme.secondary else Color.Transparent),
        )
    }
}

@Composable
private fun BudgetPlan(
    state: BudgetUiState,
    english: Boolean,
    modifier: Modifier,
    onChip: (BudgetChipUi) -> Unit,
    onIncome: (IncomeRowUi) -> Unit,
    onSavings: (SavingsRowUi) -> Unit,
    onLine: (PlanLineUi) -> Unit,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        PlanSection(
            title = tr(english, "Расходы", "Expenses"),
            spent = tr(english, "расход ${state.expenseSpentText}", "spent ${state.expenseSpentText}"),
            budget = tr(english, "бюджет ${state.expenseBudgetText}", "budgeted ${state.expenseBudgetText}"),
            left = state.expenseLeftText,
            leftColor = ExpenseRed,
            headerTint = ExpenseRed.copy(alpha = 0.18f),
            hasPlan = state.hasPlan,
            lines = state.expenseRows,
            extras = state.expenseExtras,
            chips = state.chips,
            chipColor = ExpenseRed,
            english = english,
            onLine = onLine,
            onChip = onChip,
        )
        PlanSection(
            title = tr(english, "Сбережения", "Savings"),
            spent = tr(english, "внесено ${state.savingsFlowText}", "deposited ${state.savingsFlowText}"),
            budget = tr(english, "бюджет ${state.savingsBudgetText}", "budgeted ${state.savingsBudgetText}"),
            left = state.savingsLeftText,
            leftColor = Color(0xFFE0A106),
            headerTint = Color(0xFFE0A106).copy(alpha = 0.16f),
            hasPlan = state.hasPlan,
            lines = state.savingsRows,
            extras = state.savingsExtras,
            chips = state.savings.map { row ->
                BudgetChipUi(row.accountId, row.name, row.flowText, row.colorHex, row.iconKey, false)
            },
            chipColor = IncomeGreen,
            english = english,
            onLine = onLine,
            onChip = { chip ->
                val row = state.savings.firstOrNull { it.accountId == chip.id } ?: return@PlanSection
                onSavings(row)
            },
        )
        PlanSection(
            title = tr(english, "Доходы", "Income"),
            spent = tr(english, "получено ${state.incomeReceivedText}", "received ${state.incomeReceivedText}"),
            budget = tr(english, "бюджет ${state.incomeBudgetText}", "budgeted ${state.incomeBudgetText}"),
            left = state.incomeLeftText,
            leftColor = IncomeGreen,
            headerTint = IncomeGreen.copy(alpha = 0.16f),
            hasPlan = state.hasPlan,
            lines = state.incomeRows,
            extras = state.incomeExtras,
            chips = state.incomes.map { row ->
                BudgetChipUi(row.categoryId, row.name, row.amountText, row.colorHex, row.iconKey, false)
            },
            chipColor = IncomeGreen,
            english = english,
            onLine = onLine,
            onChip = { chip ->
                val row = state.incomes.firstOrNull { it.categoryId == chip.id } ?: return@PlanSection
                onIncome(row)
            },
        )
    }
}

@Composable
private fun PlanSection(
    title: String,
    spent: String,
    budget: String,
    left: String,
    leftColor: Color,
    headerTint: Color,
    hasPlan: Boolean,
    lines: List<PlanLineUi>,
    extras: List<BudgetChipUi>,
    chips: List<BudgetChipUi>,
    chipColor: Color,
    english: Boolean,
    onLine: (PlanLineUi) -> Unit,
    onChip: (BudgetChipUi) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(if (hasPlan) headerTint else Color.Transparent).padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(spent, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (hasPlan) {
                    Text(left, color = leftColor, fontWeight = FontWeight.SemiBold)
                }
                Text(budget, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (hasPlan) {
        lines.forEach { line -> PlanRow(line, leftColor) { onLine(line) } }
        ExtraChips(extras, chipColor, english, onChip)
    } else {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            chips.forEach { chip -> MiniChip(chip, chipColor) { onChip(chip) } }
        }
    }
}

@Composable
private fun PlanRow(line: PlanLineUi, leftColor: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(Visuals.color(line.colorHex).copy(alpha = 0.28f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Visuals.color(line.colorHex)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Visuals.icon(line.iconKey), contentDescription = null, tint = Color.White)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(line.name, maxLines = 1)
            Text(line.spentText, color = Visuals.color(line.colorHex), style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (line.overspent) {
                Text(
                    line.leftText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(CircleShape).background(ExpenseRed).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            } else {
                Text(line.leftText, color = leftColor, fontWeight = FontWeight.SemiBold)
            }
            Text(
                line.budgetText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtraChips(
    chips: List<BudgetChipUi>,
    amountColor: Color,
    english: Boolean,
    onChip: (BudgetChipUi) -> Unit,
) {
    if (chips.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val more = BudgetChipUi(null, tr(english, "Ещё...", "More..."), "", "#607D8B", "tag", true)
    val shown = if (!open && chips.size > 3) chips.take(3) else chips
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        shown.forEach { chip -> MiniChip(chip, amountColor) { onChip(chip) } }
        if (!open && chips.size > 3) {
            MiniChip(more, amountColor) { open = true }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanSheet(
    month: YearMonth,
    english: Boolean,
    selected: BudgetPreset?,
    onDismiss: () -> Unit,
    onPreset: (BudgetPreset) -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(english, "Закрыть", "Close"))
            }
            Text(planMonthTitle(month, english), style = MaterialTheme.typography.titleLarge)
        }
        Text(
            tr(english, "Операции", "Transactions"),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        PlanChoice(
            Icons.Filled.FastRewind,
            tr(english, "Средние расходы", "Average expenses"),
            tr(english, "Последние 3 месяца", "The last 3 months"),
            selected == BudgetPreset.AVERAGE,
        ) { onPreset(BudgetPreset.AVERAGE) }
        PlanChoice(
            Icons.Filled.SkipPrevious,
            tr(english, "Прошлые расходы", "Last expenses"),
            planMonthTitle(month.minusMonths(1), english),
            selected == BudgetPreset.LAST,
        ) { onPreset(BudgetPreset.LAST) }
        PlanChoice(
            if (selected == BudgetPreset.CURRENT) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
            tr(english, "Текущие расходы", "Current expenses"),
            planMonthTitle(month, english),
            selected == BudgetPreset.CURRENT,
        ) { onPreset(BudgetPreset.CURRENT) }
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onDelete).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null, tint = ExpenseRed)
            Text(
                tr(english, "Удалить бюджет", "Delete budget"),
                color = ExpenseRed,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
        Box(Modifier.padding(bottom = 12.dp))
    }
}

@Composable
private fun PlanChoice(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        Column(Modifier.padding(start = 16.dp)) {
            Text(title)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun planMonthTitle(month: YearMonth, english: Boolean): String {
    val ru = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь",
    )
    val name = if (english) {
        month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
    } else {
        ru[month.monthValue - 1]
    }
    return "$name ${month.year}"
}

@Composable
private fun MiniChip(chip: BudgetChipUi, amountColor: Color, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Visuals.color(chip.colorHex)), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(Visuals.icon(chip.iconKey), contentDescription = null, tint = Color.White)
        }
        Text(chip.name, style = MaterialTheme.typography.labelMedium)
        Text(chip.spentText, style = MaterialTheme.typography.labelMedium, color = amountColor)
    }
}

private data class PlanSeed(
    val categoryId: Long?,
    val accountId: Long?,
    val minor: Long,
    val currency: String,
)

private data class BuiltPlan(
    val lines: List<PlanLineUi>,
    val extras: List<BudgetChipUi>,
    val spentBase: Long,
    val planBase: Long,
)

private fun monthSeeds(
    month: YearMonth,
    txs: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    accounts: List<AccountWithBalance>,
    rates: List<ExchangeRateEntity>,
    monthStart: Int,
): List<PlanSeed> {
    val expenses = Ledger.totalsByCategory(txs, categories, month, TransactionType.EXPENSE, rates, monthStart)
    val incomes = Ledger.totalsByCategory(txs, categories, month, TransactionType.INCOME, rates, monthStart)
    val seeds = mutableListOf<PlanSeed>()
    categories.filter { it.parentId == null && !it.archived }.forEach { category ->
        val amount = when (category.type) {
            CategoryType.EXPENSE -> expenses[category.id] ?: 0L
            CategoryType.INCOME -> incomes[category.id] ?: 0L
        }
        if (amount > 0L) seeds += PlanSeed(category.id, null, amount, Money.BASE_CURRENCY)
    }
    accounts.filter { !it.account.archived && it.account.type == AccountType.SAVINGS }.forEach { item ->
        val flow = Ledger.accountFlow(item.account.id, txs, month, monthStart).coerceAtLeast(0L)
        if (flow > 0L) seeds += PlanSeed(null, item.account.id, flow, item.account.currency)
    }
    return seeds
}

private fun averageSeeds(
    month: YearMonth,
    txs: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    accounts: List<AccountWithBalance>,
    rates: List<ExchangeRateEntity>,
    monthStart: Int,
): List<PlanSeed> {
    val parts = (1..3).map { monthSeeds(month.minusMonths(it.toLong()), txs, categories, accounts, rates, monthStart) }
    val keys = parts.flatMap { list -> list.map { it.categoryId to it.accountId } }.distinct()
    return keys.mapNotNull { (categoryId, accountId) ->
        val samples = parts.map { list -> list.firstOrNull { it.categoryId == categoryId && it.accountId == accountId } }
        val currency = samples.firstNotNullOfOrNull { it?.currency } ?: return@mapNotNull null
        val average = samples.sumOf { it?.minor ?: 0L } / 3
        if (average <= 0L) null else PlanSeed(categoryId, accountId, average, currency)
    }
}

private fun samePlan(stored: List<BudgetEntity>, seeds: List<PlanSeed>): Boolean {
    if (stored.isEmpty() || stored.size != seeds.size) return false
    return stored.all { row ->
        seeds.any {
            it.categoryId == row.categoryId &&
                it.accountId == row.accountId &&
                it.minor == row.expectedAmountMinor &&
                it.currency == row.currency
        }
    }
}

private fun planCategories(
    parents: List<CategoryEntity>,
    totals: Map<Long, Long>,
    stored: List<BudgetEntity>,
    rates: List<ExchangeRateEntity>,
    show: (Long) -> String,
    hasPlan: Boolean,
): BuiltPlan {
    val lines = mutableListOf<PlanLineUi>()
    val extras = mutableListOf<BudgetChipUi>()
    var spentBase = 0L
    var planBase = 0L
    parents.forEach { category ->
        val spent = totals[category.id] ?: 0L
        val row = stored.firstOrNull { it.categoryId == category.id }
        if (row != null) {
            val budgetBase = Rates.toBase(row.expectedAmountMinor, row.currency, rates)
            val left = budgetBase - spent
            spentBase += spent
            planBase += budgetBase
            lines += PlanLineUi(
                id = category.id,
                kind = "category",
                name = category.name,
                spentText = show(spent),
                budgetText = show(budgetBase),
                leftText = show(abs(left)),
                overspent = left < 0L,
                colorHex = category.colorHex,
                iconKey = category.iconKey,
                currency = Money.BASE_CURRENCY,
            )
        } else if (hasPlan) {
            extras += BudgetChipUi(category.id, category.name, show(spent), category.colorHex, category.iconKey, false)
        }
    }
    return BuiltPlan(lines, extras, spentBase, planBase)
}

private fun planSavings(
    accounts: List<AccountWithBalance>,
    txs: List<TransactionEntity>,
    month: YearMonth,
    monthStart: Int,
    stored: List<BudgetEntity>,
    rates: List<ExchangeRateEntity>,
    hasPlan: Boolean,
): BuiltPlan {
    val lines = mutableListOf<PlanLineUi>()
    val extras = mutableListOf<BudgetChipUi>()
    var spentBase = 0L
    var planBase = 0L
    accounts.forEach { item ->
        val deposited = Ledger.accountFlow(item.account.id, txs, month, monthStart).coerceAtLeast(0L)
        val row = stored.firstOrNull { it.accountId == item.account.id }
        if (row != null) {
            val left = row.expectedAmountMinor - deposited
            spentBase += Rates.toBase(deposited, item.account.currency, rates)
            planBase += Rates.toBase(row.expectedAmountMinor, row.currency, rates)
            lines += PlanLineUi(
                id = item.account.id,
                kind = "account",
                name = item.account.name,
                spentText = CurrencyFormat.format(deposited, item.account.currency),
                budgetText = CurrencyFormat.format(row.expectedAmountMinor, row.currency),
                leftText = CurrencyFormat.format(abs(left), item.account.currency),
                overspent = left < 0L,
                colorHex = item.account.colorHex,
                iconKey = item.account.iconKey,
                currency = item.account.currency,
            )
        } else if (hasPlan) {
            extras += BudgetChipUi(
                item.account.id,
                item.account.name,
                CurrencyFormat.format(deposited, item.account.currency),
                item.account.colorHex,
                item.account.iconKey,
                false,
            )
        }
    }
    return BuiltPlan(lines, extras, spentBase, planBase)
}
