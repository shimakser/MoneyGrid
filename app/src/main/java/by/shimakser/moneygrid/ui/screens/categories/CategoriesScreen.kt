package by.shimakser.moneygrid.ui.screens.categories

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Speed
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
import by.shimakser.moneygrid.ui.common.tr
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
        val parents = categories.filter { it.parentId == null && it.type == selected && !it.archived }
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
                    currency = parent.currency,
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
            val category = repository.observeCategories().first().firstOrNull { it.id == categoryId }
            repository.upsertCategoryBudget(categoryId, Period.key(month.value), amount, category?.currency ?: Money.BASE_CURRENCY)
        }
    }

    fun update(category: CategoryEntity) {
        viewModelScope.launch { repository.updateCategory(category) }
    }

    fun convertToCategory(id: Long) {
        viewModelScope.launch {
            val all = repository.observeCategories().first()
            val category = all.firstOrNull { it.id == id } ?: return@launch
            val order = all.count { it.parentId == null && it.type == category.type }
            repository.updateCategory(category.copy(parentId = null, sortOrder = order))
        }
    }

    fun merge(sourceId: Long, targetId: Long) {
        viewModelScope.launch { repository.mergeCategory(sourceId, targetId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    month: YearMonth,
    onAddTransaction: (Long, TransactionType) -> Unit,
    onShowOperations: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var editorId by remember { mutableStateOf<Long?>(null) }
    var budgetId by remember { mutableStateOf<Long?>(null) }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(month) { viewModel.setMonth(month) }
    val entryType = if (state.mode == CategoryType.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME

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
                    CategoryCell(
                        slice,
                        state.mode,
                        Modifier.weight(1f),
                        onClick = { onAddTransaction(slice.id, entryType) },
                        onLongClick = { selectedId = slice.id },
                    )
                }
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp)) {
            CategoryAddCell(Modifier.weight(1f)) { creating = true }
            repeat(3) { Box(Modifier.weight(1f)) }
        }
        val archived = state.categories.filter { it.parentId == null && it.type == state.mode && it.archived }
        if (archived.isNotEmpty()) {
            Text(
                tr(ServiceLocator.settings.settings.collectAsState().value.english, "Архив", "Archive"),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            archived.forEach { category ->
                Text(
                    category.name,
                    modifier = Modifier.fillMaxWidth().clickable { editorId = category.id }.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    val selected = state.slices.firstOrNull { it.id == selectedId }
    if (selected != null) {
        CategoryDetailSheet(
            state = state,
            slice = selected,
            onDismiss = { selectedId = null },
            onEdit = {
                editorId = selected.id
                selectedId = null
            },
            onBudget = {
                budgetId = selected.id
                selectedId = null
            },
            onOperations = {
                onShowOperations(selected.id)
                selectedId = null
            },
        )
    }
    val edited = state.categories.firstOrNull { it.id == editorId }
    if (edited != null) {
        CategoryEditor(
            category = edited,
            children = state.categories.filter { it.parentId == edited.id },
            onBack = { editorId = null },
            onChange = viewModel::update,
            onAddChild = { viewModel.addSubcategory(edited.id, it) },
            onConvert = viewModel::convertToCategory,
            onMerge = viewModel::merge,
            onDelete = {
                viewModel.delete(it)
                if (it == edited.id) editorId = null
            },
        )
    }
    val budgeted = state.categories.firstOrNull { it.id == budgetId }
    val budgetSlice = state.slices.firstOrNull { it.id == budgetId }
    if (budgeted != null && budgetSlice != null) {
        CategoryBudgetSheet(
            category = budgeted,
            spentText = budgetSlice.totalText,
            month = state.month,
            onDismiss = { budgetId = null },
            onSave = {
                viewModel.setBudget(budgeted.id, it)
                budgetId = null
            },
        )
    }
    if (creating) {
        NameDialog("Новая категория", "", "Создать", { creating = false }) {
            viewModel.addCategory(it)
            creating = false
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CategoryCell(
    slice: SliceUi,
    mode: CategoryType,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(4.dp),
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
) {
    val total = if (state.mode == CategoryType.EXPENSE) state.expenseMinor else state.incomeMinor
    val percent = if (total > 0) (slice.totalMinor * 100 / total).toInt() else 0
    val count = state.operationCounts[slice.id] ?: 0
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val countText = when {
        count == 0 -> tr(english, "Нет операций", "No transactions")
        count == 1 -> tr(english, "1 операция", "1 transaction")
        else -> tr(english, "$count операций", "$count transactions")
    }
    val color = Visuals.color(slice.colorHex)
    val totalText = if (state.mode == CategoryType.EXPENSE) state.expenseText else state.incomeText
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 28.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .background(color)
                        .padding(16.dp),
                ) {
                    Text(slice.name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "$countText · $percent%",
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.35f),
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                        Text(UiDates.monthLabel(state.month), color = Color.White, modifier = Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(slice.totalText, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(totalText, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 16.dp)
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Visuals.icon(slice.iconKey), contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                SheetAction(Icons.Filled.Home, tr(english, "Изменить", "Edit"), Color(0xFFE0A106), onEdit)
                SheetAction(Icons.Filled.Speed, tr(english, "Бюджет", "Budget"), MaterialTheme.colorScheme.onSurfaceVariant, onBudget)
                SheetAction(Icons.AutoMirrored.Filled.ReceiptLong, tr(english, "Операции", "Transactions"), IncomeGreen, onOperations)
            }
        }
    }
}

@Composable
private fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(8.dp)) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint)
        }
        Text(label, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium)
    }
}
