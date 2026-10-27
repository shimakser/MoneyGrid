package by.shimakser.moneygrid.ui.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.components.AmountDialog
import by.shimakser.moneygrid.ui.components.DonutChart
import by.shimakser.moneygrid.ui.components.NameDialog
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

data class SliceUi(
    val id: Long,
    val name: String,
    val totalMinor: Long,
    val totalText: String,
    val colorHex: String,
    val iconKey: String,
)

data class CategoriesUiState(
    val mode: CategoryType = CategoryType.EXPENSE,
    val slices: List<SliceUi> = emptyList(),
    val expenseMinor: Long = 0,
    val incomeMinor: Long = 0,
    val expenseText: String = "",
    val incomeText: String = "",
    val categories: List<CategoryEntity> = emptyList(),
    val totals: Map<Long, Long> = emptyMap(),
    val month: YearMonth = YearMonth.now(),
    val operationCounts: Map<Long, Int> = emptyMap(),
)

class CategoriesViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val mode = MutableStateFlow(CategoryType.EXPENSE)
    private val month = MutableStateFlow(YearMonth.now())

    val uiState: StateFlow<CategoriesUiState> = combine(
        repository.observeCategories(),
        repository.observeTransactions(),
        repository.observeRates(),
        combine(mode, month) { selected, period -> selected to period },
        ServiceLocator.settings.settings,
    ) { categories, txs, rates, extra, settings ->
        val (selected, period) = extra
        val start = settings.monthStartDay
        val base = settings.baseCurrency
        fun show(byn: Long) = CurrencyFormat.format(Rates.fromBase(byn, base, rates), base)
        val expense = Ledger.total(txs, period, TransactionType.EXPENSE, rates, start)
        val income = Ledger.total(txs, period, TransactionType.INCOME, rates, start)
        val type = if (selected == CategoryType.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME
        val totals = Ledger.totalsByCategory(txs, categories, period, type, rates, start)
        val parents = categories.filter { it.parentId == null && it.type == selected }
        val counts = parents.associate { parent ->
            parent.id to Ledger.countFor(txs, categories, period, parent.id, start)
        }
        CategoriesUiState(
            mode = selected,
            slices = parents.map { category ->
                val amount = totals[category.id] ?: 0L
                SliceUi(
                    id = category.id,
                    name = category.name,
                    totalMinor = amount,
                    totalText = show(amount),
                    colorHex = category.colorHex,
                    iconKey = category.iconKey,
                )
            },
            expenseMinor = expense,
            incomeMinor = income,
            expenseText = show(expense),
            incomeText = show(income),
            categories = categories,
            totals = totals,
            month = period,
            operationCounts = counts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun setMonth(value: YearMonth) { month.value = value }
    fun toggleMode() {
        mode.value = if (mode.value == CategoryType.EXPENSE) CategoryType.INCOME else CategoryType.EXPENSE
    }

    fun addCategory(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val selected = mode.value
            val existing = repository.observeCategories().first()
            val order = existing.count { it.parentId == null && it.type == selected }
            repository.addCategory(
                CategoryEntity(
                    name = name.trim(),
                    type = selected,
                    iconKey = "tag",
                    colorHex = Visuals.palette[order % Visuals.palette.size],
                    sortOrder = order,
                ),
            )
        }
    }

    fun addSubcategory(parentId: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val parent = repository.observeCategories().first().firstOrNull { it.id == parentId } ?: return@launch
            repository.addCategory(
                CategoryEntity(
                    name = name.trim(),
                    type = parent.type,
                    parentId = parent.id,
                    iconKey = parent.iconKey,
                    colorHex = parent.colorHex,
                ),
            )
        }
    }

    fun rename(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val category = repository.observeCategories().first().firstOrNull { it.id == id } ?: return@launch
            repository.updateCategory(category.copy(name = name.trim()))
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            val category = repository.observeCategories().first().firstOrNull { it.id == id } ?: return@launch
            repository.deleteCategory(category)
        }
    }

    fun setBudget(categoryId: Long, text: String) {
        val amount = Money.toMinorOrNull(text) ?: 0L
        viewModelScope.launch {
            repository.upsertCategoryBudget(categoryId, Period.key(month.value), amount, Money.BASE_CURRENCY)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    month: YearMonth,
    onAddTransaction: (Long) -> Unit,
    onShowOperations: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var budgeting by remember { mutableStateOf(false) }
    var addingChild by remember { mutableStateOf(false) }
    LaunchedEffect(month) { viewModel.setMonth(month) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            DonutChart(
                slices = state.slices.filter { it.totalMinor > 0 }.map { Visuals.color(it.colorHex) to it.totalMinor.toFloat() },
                modifier = Modifier.size(220.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { viewModel.toggleMode() }) {
                val primaryIsExpense = state.mode == CategoryType.EXPENSE
                Text(if (primaryIsExpense) "Расходы" else "Доходы", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (primaryIsExpense) state.expenseText else state.incomeText,
                    color = if (primaryIsExpense) ExpenseRed else IncomeGreen,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    if (primaryIsExpense) state.incomeText else state.expenseText,
                    color = if (primaryIsExpense) IncomeGreen else ExpenseRed,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        state.slices.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                row.forEach { slice ->
                    CategoryCell(slice, state.mode, Modifier.weight(1f)) { selectedId = slice.id }
                }
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp)) {
            CategoryAddCell(Modifier.weight(1f)) { creating = true }
            repeat(3) { Box(Modifier.weight(1f)) }
        }
    }

    val selected = state.slices.firstOrNull { it.id == selectedId }
    if (selected != null) {
        CategoryDetailSheet(
            state = state,
            slice = selected,
            onDismiss = { selectedId = null },
            onEdit = { renaming = true },
            onBudget = { budgeting = true },
            onOperations = {
                onShowOperations(selected.id)
                selectedId = null
            },
            onAddOperation = {
                onAddTransaction(selected.id)
                selectedId = null
            },
            onAddChild = { addingChild = true },
            onDelete = {
                viewModel.delete(selected.id)
                selectedId = null
            },
        )
    }
    if (creating) {
        NameDialog("Новая категория", "", "Создать", { creating = false }) {
            viewModel.addCategory(it)
            creating = false
        }
    }
    if (renaming && selectedId != null) {
        val name = state.categories.firstOrNull { it.id == selectedId }?.name.orEmpty()
        NameDialog("Изменить", name, "Сохранить", { renaming = false }) {
            viewModel.rename(selectedId!!, it)
            renaming = false
        }
    }
    if (budgeting && selectedId != null) {
        AmountDialog("Бюджет на месяц", "", { budgeting = false }) {
            viewModel.setBudget(selectedId!!, it)
            budgeting = false
        }
    }
    if (addingChild && selectedId != null) {
        NameDialog("Подкатегория", "", "Добавить", { addingChild = false }) {
            viewModel.addSubcategory(selectedId!!, it)
            addingChild = false
        }
    }
}

@Composable
private fun CategoryCell(slice: SliceUi, mode: CategoryType, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(slice.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
        Box(
            Modifier.padding(vertical = 4.dp).size(48.dp).clip(CircleShape).background(Visuals.color(slice.colorHex)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Visuals.icon(slice.iconKey), contentDescription = null, tint = Color.White)
        }
        Text(
            slice.totalText,
            color = if (slice.totalMinor == 0L) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else if (mode == CategoryType.EXPENSE) {
                ExpenseRed
            } else {
                IncomeGreen
            },
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@Composable
private fun CategoryAddCell(modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(" ", style = MaterialTheme.typography.labelMedium)
        Box(
            Modifier.padding(vertical = 4.dp).size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Новая категория")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDetailSheet(
    state: CategoriesUiState,
    slice: SliceUi,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onBudget: () -> Unit,
    onOperations: () -> Unit,
    onAddOperation: () -> Unit,
    onAddChild: () -> Unit,
    onDelete: () -> Unit,
) {
    val total = if (state.mode == CategoryType.EXPENSE) state.expenseMinor else state.incomeMinor
    val percent = if (total > 0) (slice.totalMinor * 100 / total).toInt() else 0
    val count = state.operationCounts[slice.id] ?: 0
    val children = state.categories.filter { it.parentId == slice.id }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Visuals.color(slice.colorHex)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Visuals.icon(slice.iconKey), contentDescription = null, tint = Color.White)
                }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(slice.name, style = MaterialTheme.typography.titleLarge)
                    Text("$count операций · $percent%", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(slice.totalText, fontWeight = FontWeight.SemiBold)
            }
            Text(
                "${UiDates.monthLabel(state.month)} · всего ${if (state.mode == CategoryType.EXPENSE) state.expenseText else state.incomeText}",
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            children.forEach { child ->
                val amount = state.totals[child.id] ?: 0L
                val share = if (slice.totalMinor > 0) amount.toFloat() / slice.totalMinor else 0f
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Visuals.iconFor(child), contentDescription = null, tint = Visuals.color(child.colorHex))
                    Column(Modifier.padding(horizontal = 8.dp).weight(1f)) {
                        Text(child.name)
                        LinearProgressIndicator(
                            progress = { share },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            color = Visuals.color(child.colorHex),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                    Text(CurrencyFormat.format(amount, Money.BASE_CURRENCY))
                }
            }
            TextButton(onClick = onAddChild) { Text("Добавить подкатегорию") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = onEdit) { Text("Изменить") }
                TextButton(onClick = onBudget) { Text("Бюджет") }
                TextButton(onClick = onOperations) { Text("Операции") }
            }
            TextButton(onClick = onAddOperation, modifier = Modifier.fillMaxWidth()) { Text("Добавить операцию") }
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Text("Удалить", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
