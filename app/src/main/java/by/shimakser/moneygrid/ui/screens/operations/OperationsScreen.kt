package by.shimakser.moneygrid.ui.screens.operations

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.data.settings.AppSettings
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class OperationSearch(
    val note: String = "",
    val types: Set<TransactionType> = emptySet(),
    val accountIds: Set<Long> = emptySet(),
    val categoryIds: Set<Long> = emptySet(),
) {
    val active: Boolean
        get() = note.isNotBlank() || types.isNotEmpty() || accountIds.isNotEmpty() || categoryIds.isNotEmpty()
}

data class OperationItemUi(
    val id: Long,
    val title: String,
    val subtitle: String,
    val note: String?,
    val primary: String,
    val secondary: String?,
    val type: TransactionType,
    val iconKey: String,
    val iconName: String,
    val colorHex: String,
)

data class OperationDayUi(
    val epochDay: Long,
    val dayNumber: String,
    val relative: String,
    val dateLine: String,
    val netText: String,
    val positive: Boolean,
    val items: List<OperationItemUi>,
)

data class OperationsUiState(
    val days: List<OperationDayUi> = emptyList(),
    val filterName: String? = null,
    val accountName: String? = null,
    val accountIcon: String = "card",
    val accountColor: String = "#607D8B",
    val accountCount: Int = 0,
    val accountTotal: String = "",
    val accountPositive: Boolean = true,
    val openingText: String = "",
    val closingText: String = "",
    val openingPositive: Boolean = true,
    val closingPositive: Boolean = true,
    val searchActive: Boolean = false,
    val english: Boolean = false,
)

private data class OperationQuery(
    val month: YearMonth,
    val window: LongRange?,
    val categoryId: Long?,
    val accountId: Long?,
    val search: OperationSearch,
    val settings: AppSettings,
)

class OperationsViewModel : ViewModel() {
    private val repository = ServiceLocator.repository
    private val month = MutableStateFlow(YearMonth.now())
    private val window = MutableStateFlow<LongRange?>(Period.days(YearMonth.now()))
    private val filter = MutableStateFlow<Long?>(null)
    private val accountFilter = MutableStateFlow<Long?>(null)
    private val search = MutableStateFlow(OperationSearch())

    val searchState: StateFlow<OperationSearch> = search

    val uiState: StateFlow<OperationsUiState> = combine(
        repository.observeTransactions(),
        repository.observeAccounts(),
        repository.observeCategories(),
        repository.observeRates(),
        combine(
            combine(month, window) { selected, win -> selected to win },
            combine(filter, accountFilter) { categoryId, accountId -> categoryId to accountId },
            search,
            ServiceLocator.settings.settings,
        ) { period, filters, query, settings ->
            OperationQuery(period.first, period.second, filters.first, filters.second, query, settings)
        },
    ) { txs, accounts, categories, rates, query ->
        build(txs, accounts, categories, rates, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OperationsUiState())

    fun setMonth(value: YearMonth) { month.value = value }
    fun setWindow(value: LongRange?) { window.value = value }
    fun setFilter(categoryId: Long?) { filter.value = categoryId }
    fun setAccountFilter(accountId: Long?) { accountFilter.value = accountId }
    fun setSearch(value: OperationSearch) { search.value = value }

    private fun build(
        txs: List<TransactionEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        rates: List<ExchangeRateEntity>,
        query: OperationQuery,
    ): OperationsUiState {
        val settings = query.settings
        val range = query.window
        val filtered = txs.filter { tx ->
            Ledger.inWindow(tx, range) &&
                Ledger.matchesCategory(tx, query.categoryId, categories) &&
                matchesAccount(tx, query.accountId) &&
                matchesSearch(tx, query.search, categories)
        }
        val today = LocalDate.now()
        val days = filtered.groupBy { it.dateEpochDay }
            .toSortedMap(compareByDescending { it })
            .map { (epoch, items) ->
                val date = LocalDate.ofEpochDay(epoch)
                val (relative, line) = UiDates.dayHeading(date, today, settings.english)
                val net = items.sumOf { tx ->
                    when (tx.type) {
                        TransactionType.INCOME -> shown(tx, rates, settings.baseCurrency)
                        TransactionType.EXPENSE -> -shown(tx, rates, settings.baseCurrency)
                        TransactionType.TRANSFER -> 0L
                    }
                }
                OperationDayUi(
                    epochDay = epoch,
                    dayNumber = date.dayOfMonth.toString(),
                    relative = relative,
                    dateLine = line,
                    netText = CurrencyFormat.format(net, settings.baseCurrency),
                    positive = net >= 0,
                    items = items.sortedByDescending { it.id }.map { tx ->
                        toItem(tx, accounts, categories, rates, settings)
                    },
                )
            }
        val opening = balanceBefore(accounts, txs, rates, settings.baseCurrency, range?.first ?: Long.MIN_VALUE)
        val closing = balanceBefore(accounts, txs, rates, settings.baseCurrency, (range?.last ?: Long.MAX_VALUE - 1) + 1)
        val account = query.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
        val accountNet = if (account == null) 0L else filtered.sumOf { tx ->
            Rates.convert(accountDelta(account.id, tx), account.currency, settings.baseCurrency, rates)
        }
        return OperationsUiState(
            days = days,
            filterName = query.categoryId?.let { id -> categories.firstOrNull { it.id == id }?.name },
            accountName = account?.name,
            accountIcon = account?.iconKey ?: "card",
            accountColor = account?.colorHex ?: "#607D8B",
            accountCount = if (account == null) 0 else filtered.size,
            accountTotal = if (account == null) "" else CurrencyFormat.format(accountNet, settings.baseCurrency),
            accountPositive = accountNet >= 0,
            openingText = CurrencyFormat.format(opening, settings.baseCurrency),
            closingText = CurrencyFormat.format(closing, settings.baseCurrency),
            openingPositive = opening >= 0,
            closingPositive = closing >= 0,
            searchActive = query.search.active,
            english = settings.english,
        )
    }

    private fun shown(tx: TransactionEntity, rates: List<ExchangeRateEntity>, currency: String): Long =
        Rates.fromBase(Ledger.baseMagnitude(tx, rates), currency, rates)

    private fun matchesSearch(
        tx: TransactionEntity,
        search: OperationSearch,
        categories: List<CategoryEntity>,
    ): Boolean {
        if (search.note.isNotBlank()) {
            val note = tx.note?.lowercase().orEmpty()
            if (search.note.trim().lowercase() !in note) return false
        }
        if (search.types.isNotEmpty() && tx.type !in search.types) return false
        if (search.accountIds.isNotEmpty() &&
            tx.accountId !in search.accountIds &&
            tx.toAccountId !in search.accountIds
        ) {
            return false
        }
        if (search.categoryIds.isNotEmpty()) {
            val id = tx.categoryId
            val parent = categories.firstOrNull { it.id == id }?.parentId
            if (id == null || (id !in search.categoryIds && parent !in search.categoryIds)) return false
        }
        return true
    }

    private fun balanceBefore(
        accounts: List<AccountEntity>,
        txs: List<TransactionEntity>,
        rates: List<ExchangeRateEntity>,
        currency: String,
        beforeEpoch: Long,
    ): Long = accounts
        .filter { !it.archived && it.includeInTotal }
        .sumOf { account ->
            var balance = account.initialBalanceMinor
            txs.forEach { tx ->
                if (tx.dateEpochDay < beforeEpoch) balance += delta(account.id, tx)
            }
            Rates.convert(balance, account.currency, currency, rates)
        }

    private fun matchesAccount(tx: TransactionEntity, accountId: Long?): Boolean {
        if (accountId == null) return true
        return tx.accountId == accountId || tx.toAccountId == accountId
    }

    private fun accountDelta(accountId: Long, tx: TransactionEntity): Long = delta(accountId, tx)

    private fun delta(accountId: Long, tx: TransactionEntity): Long = when (tx.type) {
        TransactionType.INCOME -> if (tx.accountId == accountId) tx.amountMinor else 0L
        TransactionType.EXPENSE -> if (tx.accountId == accountId) -tx.amountMinor else 0L
        TransactionType.TRANSFER -> when (accountId) {
            tx.accountId -> -tx.amountMinor
            tx.toAccountId -> tx.amount2Minor ?: tx.amountMinor
            else -> 0L
        }
    }

    private fun toItem(
        tx: TransactionEntity,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        rates: List<ExchangeRateEntity>,
        settings: AppSettings,
    ): OperationItemUi {
        val account = accounts.firstOrNull { it.id == tx.accountId }
        val category = categories.firstOrNull { it.id == tx.categoryId }
        val parent = category?.parentId?.let { id -> categories.firstOrNull { it.id == id } }
        val english = settings.english
        return when (tx.type) {
            TransactionType.TRANSFER -> {
                val to = accounts.firstOrNull { it.id == tx.toAccountId }
                OperationItemUi(
                    id = tx.id,
                    title = to?.name ?: tr(english, "Перевод", "Transfer"),
                    subtitle = account?.name.orEmpty(),
                    note = tx.note,
                    primary = CurrencyFormat.format(tx.amount2Minor ?: tx.amountMinor, tx.currency2 ?: tx.currency),
                    secondary = CurrencyFormat.format(tx.amountMinor, tx.currency),
                    type = tx.type,
                    iconKey = to?.iconKey ?: "card",
                    iconName = "",
                    colorHex = to?.colorHex ?: "#607D8B",
                )
            }
            else -> {
                val title = when {
                    category == null -> if (tx.type == TransactionType.INCOME) {
                        tr(english, "Доход", "Income")
                    } else {
                        tr(english, "Расход", "Expense")
                    }
                    parent != null -> "${parent.name} (${category.name})"
                    else -> category.name
                }
                val base = shown(tx, rates, settings.baseCurrency)
                val showOriginal = tx.currency != settings.baseCurrency
                OperationItemUi(
                    id = tx.id,
                    title = title,
                    subtitle = account?.name.orEmpty(),
                    note = tx.note,
                    primary = CurrencyFormat.format(base, settings.baseCurrency),
                    secondary = if (showOriginal) CurrencyFormat.format(tx.amountMinor, tx.currency) else null,
                    type = tx.type,
                    iconKey = category?.iconKey ?: "tag",
                    iconName = category?.name.orEmpty(),
                    colorHex = category?.colorHex ?: "#607D8B",
                )
            }
        }
    }
}

@Composable
fun OperationsScreen(
    month: YearMonth,
    window: LongRange?,
    categoryFilter: Long?,
    accountFilter: Long?,
    onClearFilter: () -> Unit,
    onClearAccount: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OperationsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(month) { viewModel.setMonth(month) }
    LaunchedEffect(window) { viewModel.setWindow(window) }
    LaunchedEffect(categoryFilter) { viewModel.setFilter(categoryFilter) }
    LaunchedEffect(accountFilter) { viewModel.setAccountFilter(accountFilter) }
    val english = state.english

    Box(modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize()) {
            val accountName = state.accountName
            if (accountName != null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Visuals.color(state.accountColor))
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Visuals.icon(state.accountIcon), contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(accountName, color = Color.White, modifier = Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = onClearAccount) {
                                Icon(Icons.Filled.Close, contentDescription = tr(english, "Сбросить", "Clear"), tint = Color.White)
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                operationCount(state.accountCount, english),
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                state.accountTotal,
                                color = if (state.accountPositive) IncomeGreen else ExpenseRed,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            } else {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BalanceCard(
                        tr(english, "Начальный баланс", "Opening balance"),
                        state.openingText,
                        state.openingPositive,
                        Modifier.weight(1f),
                    )
                    BalanceCard(
                        tr(english, "Конечный баланс", "Closing balance"),
                        state.closingText,
                        state.closingPositive,
                        Modifier.weight(1f),
                    )
                }
            }
            }
            if (state.filterName != null || state.searchActive) {
                item {
                    Row(
                        Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            when {
                                state.filterName != null -> tr(english, "Категория: ${state.filterName}", "Category: ${state.filterName}")
                                else -> tr(english, "Поиск включён", "Search is on")
                            },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            if (state.filterName != null) onClearFilter() else onClearSearch()
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = tr(english, "Сбросить", "Clear"))
                        }
                    }
                }
            }
            if (state.days.isEmpty()) {
                item {
                    Text(
                        tr(english, "В этом периоде операций нет", "No operations in this period"),
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.days.forEach { day ->
                item(key = "d-${day.epochDay}") { DayHeader(day) }
                items(day.items, key = { it.id }) { item ->
                    OperationRow(item) { onEdit(item.id) }
                }
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.secondary,
        ) {
            Icon(Icons.Filled.Add, contentDescription = tr(english, "Новая операция", "New operation"), tint = Color.White)
        }
    }
}

@Composable
private fun BalanceCard(title: String, amount: String, positive: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            amount,
            color = if (positive) IncomeGreen else ExpenseRed,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun DayHeader(day: OperationDayUi) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(day.dayNumber, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Column(Modifier.padding(start = 8.dp).weight(1f)) {
            Text(day.relative, style = MaterialTheme.typography.labelMedium)
            Text(day.dateLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            day.netText,
            color = if (day.positive) IncomeGreen else ExpenseRed,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun OperationRow(item: OperationItemUi, onClick: () -> Unit) {
    val amountColor = when (item.type) {
        TransactionType.EXPENSE -> ExpenseRed
        TransactionType.INCOME -> IncomeGreen
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Visuals.color(item.colorHex)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Visuals.iconForName(item.iconName, item.iconKey), contentDescription = null, tint = Color.White)
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            if (item.subtitle.isNotBlank()) {
                Text(item.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            if (!item.note.isNullOrBlank()) {
                Text(item.note, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(item.primary, color = amountColor, fontWeight = FontWeight.SemiBold)
            if (item.secondary != null && item.secondary != item.primary) {
                Text(item.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun operationCount(count: Int, english: Boolean): String {
    if (english) return if (count == 1) "1 transaction" else "$count transactions"
    val word = when {
        count % 100 in 11..14 -> "операций"
        count % 10 == 1 -> "операция"
        count % 10 in 2..4 -> "операции"
        else -> "операций"
    }
    return "$count $word"
}
