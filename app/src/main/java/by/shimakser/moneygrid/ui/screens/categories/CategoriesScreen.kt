package by.shimakser.moneygrid.ui.screens.categories

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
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
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeoutOrNull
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
    /** Remainder of the month plan. Null when this month has no plan. */
    val planText: String? = null,
    val planOver: Boolean = false,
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

private data class CategoryPeriod(val month: YearMonth, val window: LongRange?)

class CategoriesViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val mode = MutableStateFlow(CategoryType.EXPENSE)
    private val period = MutableStateFlow(CategoryPeriod(YearMonth.now(), Period.days(YearMonth.now())))

    val uiState: StateFlow<CategoriesUiState> = combine(
        repository.observeCategories(),
        repository.observeTransactions(),
        repository.observeRates(),
        combine(mode, period, repository.observeBudgets()) { selected, held, budgets ->
            Triple(selected, held, budgets)
        },
        ServiceLocator.settings.settings,
    ) { categories, txs, rates, extra, settings ->
        val (selected, held, budgets) = extra
        val base = settings.baseCurrency
        fun show(byn: Long) = CurrencyFormat.format(Rates.fromBase(byn, base, rates), base)
        val expense = Ledger.total(txs, held.window, TransactionType.EXPENSE, rates)
        val income = Ledger.total(txs, held.window, TransactionType.INCOME, rates)
        val type = if (selected == CategoryType.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME
        val totals = Ledger.totalsByCategory(txs, categories, held.window, type, rates)
        val parents = categories
            .filter { it.parentId == null && it.type == selected && !it.archived }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val counts = parents.associate { parent ->
            parent.id to Ledger.countFor(txs, categories, held.window, parent.id)
        }
        val planKey = Period.key(held.month)
        fun budgetMinor(categoryId: Long): Long? {
            val rows = budgets.filter {
                it.categoryId == categoryId && (it.periodYearMonth == planKey || it.periodYearMonth == null)
            }
            val row = rows.firstOrNull { it.periodYearMonth == planKey } ?: rows.firstOrNull()
            return row?.expectedAmountMinor?.let { Rates.toBase(it, row.currency, rates) }
        }
        val monthHasPlan = parents.any { (budgetMinor(it.id) ?: 0L) > 0L }
        CategoriesUiState(
            mode = selected,
            slices = parents.map { category ->
                val amount = totals[category.id] ?: 0L
                val planned = budgetMinor(category.id)
                val left = if (planned != null && planned > 0L) planned - amount else if (monthHasPlan) 0L else null
                SliceUi(
                    id = category.id,
                    name = category.name,
                    totalMinor = amount,
                    totalText = show(amount),
                    colorHex = category.colorHex,
                    iconKey = category.iconKey,
                    planText = left?.let { show(kotlin.math.abs(it)) },
                    planOver = left != null && left < 0L,
                )
            },
            expenseMinor = expense,
            incomeMinor = income,
            expenseText = show(expense),
            incomeText = show(income),
            categories = categories,
            totals = totals,
            month = held.month,
            operationCounts = counts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun setPeriod(month: YearMonth, window: LongRange?) {
        period.value = CategoryPeriod(month, window)
    }
    fun setMode(value: CategoryType) { mode.value = value }
    fun toggleMode() {
        mode.value = if (mode.value == CategoryType.EXPENSE) CategoryType.INCOME else CategoryType.EXPENSE
    }

    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repository.reorderCategories(ids) }
    }

    fun addCategory(draft: CategoryEntity, children: List<Pair<String, String>> = emptyList()) {
        if (draft.name.isBlank()) return
        viewModelScope.launch {
            val existing = repository.observeCategories().first()
            val order = existing.count { it.parentId == null && it.type == draft.type }
            val id = repository.addCategory(
                draft.copy(name = draft.name.trim(), parentId = null, sortOrder = order),
            )
            children.forEach { (child, icon) ->
                if (child.isBlank()) return@forEach
                repository.addCategory(
                    CategoryEntity(
                        name = child.trim(),
                        type = draft.type,
                        parentId = id,
                        iconKey = icon.ifBlank { draft.iconKey },
                        colorHex = draft.colorHex,
                        currency = draft.currency,
                    ),
                )
            }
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
            repository.upsertCategoryBudget(categoryId, Period.key(period.value.month), amount, category?.currency ?: Money.BASE_CURRENCY)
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
    window: LongRange?,
    editing: Boolean,
    onExitEdit: () -> Unit,
    onAddTransaction: (Long, TransactionType) -> Unit,
    onShowOperations: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var editorId by remember { mutableStateOf<Long?>(null) }
    var budgetId by remember { mutableStateOf<Long?>(null) }
    var creating by remember { mutableStateOf(false) }
    var arranged by remember { mutableStateOf<List<SliceUi>?>(null) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var cellWidth by remember { mutableStateOf(1f) }
    var cellHeight by remember { mutableStateOf(1f) }
    LaunchedEffect(month, window) { viewModel.setPeriod(month, window) }
    LaunchedEffect(state.mode, state.slices) {
        if (draggingId == null) arranged = null
    }
    BackHandler(editing && editorId == null && budgetId == null && selectedId == null) { onExitEdit() }
    BackHandler(editorId != null) { editorId = null }
    val entryType = if (state.mode == CategoryType.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME
    val shown = arranged?.takeIf { editing && sameIds(it, state.slices) } ?: state.slices
    val shownState = rememberUpdatedState(shown)

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (editing) {
            EditModeTabs(state.mode, english, viewModel::setMode)
        }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            DonutChart(
                slices = state.slices.filter { it.totalMinor > 0 }.map { Visuals.color(it.colorHex) to it.totalMinor.toFloat() },
                modifier = Modifier.size(220.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { viewModel.toggleMode() }) {
                val primaryIsExpense = state.mode == CategoryType.EXPENSE
                Text(
                    if (primaryIsExpense) tr(english, "Расходы", "Expenses") else tr(english, "Доходы", "Income"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
        (shown + listOf(null)).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                row.forEach { slice ->
                    if (slice == null) {
                        CategoryAddCell(Modifier.weight(1f), english) { creating = true }
                    } else {
                        val dragging = draggingId == slice.id
                        CategoryCell(
                            slice,
                            state.mode,
                            Modifier
                                .weight(1f)
                                .onSizeChanged {
                                    cellWidth = it.width.toFloat().coerceAtLeast(1f)
                                    cellHeight = it.height.toFloat().coerceAtLeast(1f)
                                }
                                .zIndex(if (dragging) 1f else 0f)
                                .graphicsLayer {
                                    translationX = if (dragging) dragOffset.x else 0f
                                    translationY = if (dragging) dragOffset.y else 0f
                                }
                                .then(
                                    rememberEditGestures(
                                        enabled = editing,
                                        onTap = { editorId = slice.id },
                                        onDragStart = {
                                            draggingId = slice.id
                                            dragOffset = Offset.Zero
                                        },
                                        onDrag = { dragOffset = it },
                                        onDragEnd = { total ->
                                            val slicesNow = shownState.value
                                            val from = slicesNow.indexOfFirst { it.id == slice.id }
                                            if (from >= 0) {
                                                val dx = (total.x / cellWidth).roundToInt()
                                                val dy = (total.y / cellHeight).roundToInt()
                                                val column = (from % 4 + dx).coerceIn(0, 3)
                                                val rowIndex = (from / 4 + dy).coerceAtLeast(0)
                                                val to = (rowIndex * 4 + column).coerceIn(0, slicesNow.lastIndex)
                                                if (to != from) {
                                                    val next = slicesNow.toMutableList()
                                                    next.add(to, next.removeAt(from))
                                                    arranged = next
                                                    viewModel.reorder(next.map { it.id })
                                                }
                                            }
                                            draggingId = null
                                            dragOffset = Offset.Zero
                                        },
                                        onDragCancel = {
                                            draggingId = null
                                            dragOffset = Offset.Zero
                                        },
                                    ),
                                ),
                            onClick = { onAddTransaction(slice.id, entryType) },
                            onLongClick = { selectedId = slice.id },
                            handleClicks = !editing,
                        )
                    }
                }
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        val archived = state.categories.filter { it.parentId == null && it.type == state.mode && it.archived }
        if (archived.isNotEmpty()) {
            Text(
                tr(english, "Архив", "Archive"),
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
        CategoryEditor(
            category = CategoryEntity(name = "", type = state.mode),
            children = emptyList(),
            onBack = { creating = false },
            onChange = {},
            onCreate = { draft, childNames ->
                viewModel.addCategory(draft, childNames)
                creating = false
            },
            onAddChild = {},
            onConvert = {},
            onMerge = { _, _ -> },
            onDelete = {},
        )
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
    handleClicks: Boolean,
) {
    val clicks = if (handleClicks) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier
    }
    Column(
        modifier.then(clicks).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(slice.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
        if (slice.planText != null) {
            val planColor = if (mode == CategoryType.EXPENSE) ExpenseRed else IncomeGreen
            if (slice.planOver) {
                Text(
                    slice.planText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(planColor)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            } else {
                Text(slice.planText, color = planColor, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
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
private fun CategoryAddCell(modifier: Modifier, english: Boolean, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(" ", style = MaterialTheme.typography.labelMedium)
        val outline = MaterialTheme.colorScheme.onSurfaceVariant
        Box(
            Modifier
                .padding(vertical = 4.dp)
                .size(48.dp)
                .drawBehind {
                    drawCircle(
                        color = outline,
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = tr(english, "Новая категория", "New category"), tint = outline)
        }
    }
}

@Composable
private fun EditModeTabs(mode: CategoryType, english: Boolean, onSelect: (CategoryType) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
        EditModeTab(
            Icons.Filled.ArrowDownward,
            tr(english, "Расходы", "Expenses"),
            mode == CategoryType.EXPENSE,
        ) { onSelect(CategoryType.EXPENSE) }
        EditModeTab(
            Icons.Filled.ArrowUpward,
            tr(english, "Доходы", "Income"),
            mode == CategoryType.INCOME,
        ) { onSelect(CategoryType.INCOME) }
    }
}

@Composable
private fun EditModeTab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Text(label, modifier = Modifier.padding(start = 8.dp), color = tint, fontWeight = FontWeight.SemiBold)
        }
        Box(
            Modifier.padding(top = 6.dp).size(width = 88.dp, height = 2.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}

@Composable
private fun rememberEditGestures(
    enabled: Boolean,
    onTap: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    val tap = rememberUpdatedState(onTap)
    val start = rememberUpdatedState(onDragStart)
    val move = rememberUpdatedState(onDrag)
    val end = rememberUpdatedState(onDragEnd)
    val cancel = rememberUpdatedState(onDragCancel)
    if (!enabled) return Modifier
    return Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                waitForUpOrCancellation()
            }
            if (up != null) {
                tap.value()
            } else {
                start.value()
                var total = Offset.Zero
                val completed = drag(down.id) { change ->
                    total += change.position - change.previousPosition
                    change.consume()
                    move.value(total)
                }
                if (completed) end.value(total) else cancel.value()
            }
        }
    }
}

private fun sameIds(arranged: List<SliceUi>, slices: List<SliceUi>): Boolean {
    if (arranged.size != slices.size) return false
    val ids = slices.map { it.id }.toSet()
    return arranged.all { it.id in ids }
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
                SheetAction(Icons.Outlined.Edit, tr(english, "Изменить", "Edit"), Color(0xFFE0A106), onEdit)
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
