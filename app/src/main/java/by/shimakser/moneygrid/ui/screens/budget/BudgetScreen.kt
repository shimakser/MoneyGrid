package by.shimakser.moneygrid.ui.screens.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Period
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
    val promptIncome: Boolean = true,
)

private data class BudgetTarget(val kind: String, val id: Long, val currency: String, val title: String)

class BudgetViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val month = MutableStateFlow(YearMonth.now())

    val uiState: StateFlow<BudgetUiState> = combine(
        repository.observeAccountsWithBalance(),
        repository.observeCategories(),
        repository.observeTransactions(),
        repository.observeBudgets(),
        combine(repository.observeRates(), month, ServiceLocator.settings.settings) { rates, period, settings ->
            Triple(rates, period, settings)
        },
    ) { accounts, categories, txs, budgets, extra ->
        val (rates, period, settings) = extra
        val start = settings.monthStartDay
        val base = settings.baseCurrency
        fun show(byn: Long) = CurrencyFormat.format(Rates.fromBase(byn, base, rates), base)
        val key = Period.key(period)
        val monthBudgets = budgets.filter { it.periodYearMonth == null || it.periodYearMonth == key }
        val expenseTotals = Ledger.totalsByCategory(txs, categories, period, TransactionType.EXPENSE, rates, start)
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
        val expenseSpent = Ledger.total(txs, period, TransactionType.EXPENSE, rates, start)
        val expenseBudget = monthBudgets.filter { it.categoryId != null }.sumOf { budget ->
            val category = categories.firstOrNull { it.id == budget.categoryId }
            if (category?.type == CategoryType.EXPENSE) Rates.toBase(budget.expectedAmountMinor, budget.currency, rates) else 0L
        }
        val savingsAccounts = accounts.filter { !it.account.archived && it.account.type == AccountType.SAVINGS }
        val savingsRows = savingsAccounts.map { item ->
            val flow = Ledger.accountFlow(item.account.id, txs, period, start)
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
            Rates.toBase(Ledger.accountFlow(item.account.id, txs, period, start), item.account.currency, rates)
        }
        val savingsBudget = monthBudgets.filter { it.accountId != null }.sumOf {
            Rates.toBase(it.expectedAmountMinor, it.currency, rates)
        }
        val incomeTotals = Ledger.totalsByCategory(txs, categories, period, TransactionType.INCOME, rates, start)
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
        val incomeReceived = Ledger.total(txs, period, TransactionType.INCOME, rates, start)
        val incomeBudget = monthBudgets.filter { it.categoryId != null }.sumOf { budget ->
            val category = categories.firstOrNull { it.id == budget.categoryId }
            if (category?.type == CategoryType.INCOME) Rates.toBase(budget.expectedAmountMinor, budget.currency, rates) else 0L
        }
        BudgetUiState(
            expenseSpentText = show(expenseSpent),
            expenseBudgetText = show(expenseBudget),
            chips = chips,
            savingsFlowText = show(savingsBase),
            savingsBudgetText = show(savingsBudget),
            savings = savingsRows,
            incomeReceivedText = show(incomeReceived),
            incomeBudgetText = show(incomeBudget),
            incomes = incomeRows,
            promptIncome = incomeBudget == 0L,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetUiState())

    fun setMonth(value: YearMonth) { month.value = value }

    fun setCategoryBudget(categoryId: Long, text: String) = save(categoryId, text, account = false, currency = Money.BASE_CURRENCY)
    fun setAccountBudget(accountId: Long, text: String, currency: String) = save(accountId, text, account = true, currency = currency)

    private fun save(id: Long, text: String, account: Boolean, currency: String) {
        val amount = Money.toMinorOrNull(text) ?: 0L
        viewModelScope.launch {
            val key = Period.key(month.value)
            if (account) repository.upsertAccountBudget(id, key, amount, currency)
            else repository.upsertCategoryBudget(id, key, amount, currency)
        }
    }
}

private enum class BudgetPage { PLAN, ANALYSIS }

@Composable
fun BudgetScreen(
    month: YearMonth,
    modifier: Modifier = Modifier,
    viewModel: BudgetViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var page by rememberSaveable { mutableStateOf(BudgetPage.PLAN) }
    var target by remember { mutableStateOf<BudgetTarget?>(null) }
    var showOthers by remember { mutableStateOf(false) }
    LaunchedEffect(month) { viewModel.setMonth(month) }

    Column(modifier.fillMaxSize()) {
        BudgetPages(page, english) { page = it }
        if (page == BudgetPage.ANALYSIS) {
            AnalysisScreen(month = month, modifier = Modifier.weight(1f))
        } else {
            BudgetPlan(state, english, Modifier.weight(1f), onChip = { chip ->
                if (chip.isOther) showOthers = true else if (chip.id != null) {
                    target = BudgetTarget("category", chip.id, Money.BASE_CURRENCY, chip.name)
                }
            }, onIncome = { row ->
                target = BudgetTarget("category", row.categoryId, Money.BASE_CURRENCY, row.name)
            }, onSavings = { row ->
                target = BudgetTarget("account", row.accountId, row.currency, row.name)
            })
        }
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
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SectionHeader(
            tr(english, "Расходы", "Expenses"),
            tr(english, "расход ${state.expenseSpentText}", "spent ${state.expenseSpentText}"),
            tr(english, "бюджет ${state.expenseBudgetText}", "budget ${state.expenseBudgetText}"),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            state.chips.forEach { chip -> MiniChip(chip, ExpenseRed) { onChip(chip) } }
        }
        SectionHeader(
            tr(english, "Доходы", "Income"),
            tr(english, "доход ${state.incomeReceivedText}", "income ${state.incomeReceivedText}"),
            tr(english, "бюджет ${state.incomeBudgetText}", "budget ${state.incomeBudgetText}"),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            state.incomes.forEach { row ->
                Column(Modifier.clickable { onIncome(row) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Visuals.color(row.colorHex)), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Icon(Visuals.icon(row.iconKey), contentDescription = null, tint = Color.White)
                    }
                    Text(row.name, style = MaterialTheme.typography.labelMedium)
                    Text(row.amountText, style = MaterialTheme.typography.labelMedium, color = IncomeGreen)
                }
            }
        }
        if (state.promptIncome) {
            Text(
                tr(english, "Введите ожидаемую сумму дохода", "Enter the expected income"),
                modifier = Modifier.fillMaxWidth().clickable {
                    val first = state.incomes.firstOrNull() ?: return@clickable
                    onIncome(first)
                }.background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        SectionHeader(
            tr(english, "Сбережения", "Savings"),
            tr(english, "отложено ${state.savingsFlowText}", "saved ${state.savingsFlowText}"),
            tr(english, "бюджет ${state.savingsBudgetText}", "budget ${state.savingsBudgetText}"),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            state.savings.forEach { row ->
                Column(Modifier.clickable { onSavings(row) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Visuals.color(row.colorHex)), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Icon(Visuals.icon(row.iconKey), null, tint = Color.White)
                    }
                    Text(row.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    Text(row.flowText, color = if (row.positive) IncomeGreen else ExpenseRed, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, left: String, right: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth()) {
            Text(left, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text(right, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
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
