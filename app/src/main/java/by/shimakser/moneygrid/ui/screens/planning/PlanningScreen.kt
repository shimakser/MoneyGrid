package by.shimakser.moneygrid.ui.screens.planning

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.PlanEntity
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

data class PlanRowUi(
    val id: Long,
    val title: String,
    val amountText: String,
    val category: String?,
    val income: Boolean,
    val done: Boolean,
)

data class PlanningUiState(
    val expenseText: String = "",
    val incomeText: String = "",
    val balanceText: String = "",
    val balancePositive: Boolean = true,
    val rows: List<PlanRowUi> = emptyList(),
    val english: Boolean = false,
    val currency: String = "BYN",
    val categories: List<Pair<Long, String>> = emptyList(),
)

class PlanningViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val month = MutableStateFlow(YearMonth.now())

    val uiState = combine(
        repository.observePlans(),
        repository.observeCategories(),
        repository.observeRates(),
        month,
        ServiceLocator.settings.settings,
    ) { plans, categories, rates, period, settings ->
        val key = Period.key(period)
        val mine = plans.filter { it.periodKey == key }
        fun shown(plan: PlanEntity) = Rates.convert(plan.amountMinor, plan.currency, settings.baseCurrency, rates)
        val expense = mine.filter { it.type == TransactionType.EXPENSE && !it.done }.sumOf(::shown)
        val income = mine.filter { it.type == TransactionType.INCOME && !it.done }.sumOf(::shown)
        val balance = income - expense
        PlanningUiState(
            expenseText = CurrencyFormat.format(expense, settings.baseCurrency),
            incomeText = CurrencyFormat.format(income, settings.baseCurrency),
            balanceText = CurrencyFormat.format(balance, settings.baseCurrency),
            balancePositive = balance >= 0,
            english = settings.english,
            currency = settings.baseCurrency,
            categories = categories.filter { it.parentId == null }.map { it.id to it.name },
            rows = mine.map { plan ->
                val category = categories.firstOrNull { it.id == plan.categoryId }
                PlanRowUi(
                    id = plan.id,
                    title = plan.title,
                    amountText = CurrencyFormat.format(plan.amountMinor, plan.currency),
                    category = category?.name,
                    income = plan.type == TransactionType.INCOME,
                    done = plan.done,
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanningUiState())

    fun setMonth(value: YearMonth) { month.value = value }

    fun add(title: String, amountText: String, income: Boolean, categoryId: Long?) {
        val amount = Money.toMinorOrNull(amountText) ?: return
        if (title.isBlank() || amount <= 0L) return
        viewModelScope.launch {
            val currency = ServiceLocator.settings.current.baseCurrency
            repository.addPlan(
                PlanEntity(
                    type = if (income) TransactionType.INCOME else TransactionType.EXPENSE,
                    title = title.trim(),
                    amountMinor = amount,
                    currency = currency,
                    categoryId = categoryId,
                    periodKey = Period.key(month.value),
                ),
            )
        }
    }

    fun toggleDone(rowId: Long) {
        viewModelScope.launch {
            val plan = repository.observePlans().first().firstOrNull { it.id == rowId } ?: return@launch
            repository.updatePlan(plan.copy(done = !plan.done))
        }
    }

    fun delete(rowId: Long) {
        viewModelScope.launch {
            val plan = repository.observePlans().first().firstOrNull { it.id == rowId } ?: return@launch
            repository.deletePlan(plan)
        }
    }
}

@Composable
fun PlanningScreen(
    month: YearMonth,
    createToken: Int,
    modifier: Modifier = Modifier,
    viewModel: PlanningViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var editor by remember { mutableStateOf(false) }
    var seenToken by remember { mutableIntStateOf(createToken) }
    LaunchedEffect(month) { viewModel.setMonth(month) }
    LaunchedEffect(createToken) {
        if (createToken != seenToken) {
            seenToken = createToken
            editor = true
        }
    }
    val english = state.english
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            tr(english, "План на месяц. Отмеченное не входит в итог.", "Month plan. Checked items stay out of the total."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlanCard(tr(english, "Расходы", "Expenses"), state.expenseText, ExpenseRed, Modifier.weight(1f))
            PlanCard(tr(english, "Доходы", "Income"), state.incomeText, IncomeGreen, Modifier.weight(1f))
        }
        PlanCard(
            tr(english, "Разница", "Difference"),
            state.balanceText,
            if (state.balancePositive) IncomeGreen else ExpenseRed,
            Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        if (state.rows.isEmpty()) {
            Text(
                tr(english, "Пока ничего не запланировано. Нажмите + сверху.", "Nothing planned yet. Use + above."),
                modifier = Modifier.padding(top = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = row.done, onCheckedChange = { viewModel.toggleDone(row.id) })
                Column(Modifier.weight(1f).clickable { viewModel.toggleDone(row.id) }) {
                    Text(
                        row.title,
                        textDecoration = if (row.done) TextDecoration.LineThrough else null,
                        fontWeight = FontWeight.Medium,
                    )
                    if (row.category != null) {
                        Text(row.category, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(row.amountText, color = if (row.income) IncomeGreen else ExpenseRed)
                TextButton(onClick = { viewModel.delete(row.id) }) {
                    androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = tr(english, "Удалить", "Delete"))
                }
            }
        }
    }
    if (editor) {
        PlanEditor(
            english = english,
            categories = state.categories,
            onDismiss = { editor = false },
            onSave = { title, amount, income, categoryId ->
                viewModel.add(title, amount, income, categoryId)
                editor = false
            },
        )
    }
}

@Composable
private fun PlanCard(title: String, amount: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(12.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text(amount, color = color, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun PlanEditor(
    english: Boolean,
    categories: List<Pair<Long, String>>,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, Long?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var income by remember { mutableStateOf(false) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(english, "План", "Plan")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { income = false }) {
                        Text(tr(english, "Расход", "Expense"), color = if (!income) ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { income = true }) {
                        Text(tr(english, "Доход", "Income"), color = if (income) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedTextField(title, { title = it }, label = { Text(tr(english, "Название", "Title")) }, singleLine = true)
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text(tr(english, "Сумма", "Amount")) },
                    singleLine = true,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(tr(english, "Категория", "Category"), modifier = Modifier.padding(top = 8.dp))
                categories.forEach { (id, name) ->
                    Text(
                        name,
                        modifier = Modifier.fillMaxWidth().clickable { categoryId = id }.padding(vertical = 6.dp),
                        color = if (categoryId == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, amount, income, categoryId) }) { Text(tr(english, "Сохранить", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Отмена", "Cancel")) } },
    )
}
