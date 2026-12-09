package by.shimakser.moneygrid.ui.screens.accounts

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class AccountsPage { LIST, DEBTS, FINANCES }

private val GoalOrange = Color(0xFFE8A23C)

data class AccountDraft(
    val id: Long?,
    val name: String,
    val type: AccountType,
    val currency: String,
    val initialBalanceText: String,
    val iconKey: String,
    val colorHex: String,
    val archived: Boolean,
    val sortOrder: Int,
    val note: String = "",
    val includeInTotal: Boolean = true,
    val creditLimitText: String = "",
    val owedText: String = "",
    val debtText: String = "",
    val goalText: String = "",
    val countAsExpense: Boolean = false,
    /** Debt direction. True stores a negative balance ("I owe"). */
    val iOwe: Boolean = false,
)

data class AccountRowUi(
    val id: Long,
    val name: String,
    val balanceMinor: Long,
    val balanceText: String,
    val currency: String,
    val iconKey: String,
    val colorHex: String,
    val account: AccountEntity,
)

data class AccountGroupUi(
    val title: String,
    val totalText: String,
    val rows: List<AccountRowUi>,
    val collapsible: Boolean,
)

data class FinanceLineUi(
    val label: String,
    val assetsText: String,
    val debtsText: String,
)

data class DebtGroupUi(
    val title: String,
    val totalText: String,
    val owe: Boolean,
    val rows: List<AccountRowUi>,
)

data class AccountsUiState(
    val groups: List<AccountGroupUi> = emptyList(),
    val debtGroups: List<DebtGroupUi> = emptyList(),
    val financeLines: List<FinanceLineUi> = emptyList(),
    val netText: String = "р. 0.00",
    val accounts: List<AccountWithBalance> = emptyList(),
)

class AccountsViewModel : ViewModel() {
    private val repository = ServiceLocator.repository

    val uiState: StateFlow<AccountsUiState> = combine(
        repository.observeAccountsWithBalance(),
        repository.observeRates(),
        ServiceLocator.settings.settings,
    ) { accounts, rates, settings ->
        AccountsUiState(
            groups = buildGroups(accounts, rates, settings.english),
            debtGroups = buildDebts(accounts, rates, settings.english),
            financeLines = buildFinance(accounts, rates).first,
            netText = buildFinance(accounts, rates).second,
            accounts = accounts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())

    fun save(draft: AccountDraft) {
        val balance = by.shimakser.moneygrid.data.model.Money.toMinorOrNull(draft.initialBalanceText) ?: 0L
        val stored = if (draft.type == AccountType.DEBT) {
            val magnitude = abs(balance)
            if (draft.iOwe) -magnitude else magnitude
        } else {
            balance
        }
        val entity = AccountEntity(
            id = draft.id ?: 0L,
            name = draft.name.trim(),
            type = draft.type,
            currency = draft.currency,
            initialBalanceMinor = stored,
            iconKey = draft.iconKey,
            colorHex = draft.colorHex,
            archived = draft.archived,
            sortOrder = draft.sortOrder,
            note = draft.note.trim(),
            includeInTotal = draft.includeInTotal,
            creditLimitMinor = by.shimakser.moneygrid.data.model.Money.toMinorOrNull(draft.creditLimitText) ?: 0L,
            owedMinor = 0L,
            goalMinor = by.shimakser.moneygrid.data.model.Money.toMinorOrNull(draft.goalText) ?: 0L,
            countAsExpense = draft.countAsExpense,
        )
        viewModelScope.launch {
            if (draft.id == null) repository.addAccount(entity) else repository.updateAccount(entity)
        }
    }

    fun delete(id: Long) {
        val account = uiState.value.accounts.firstOrNull { it.account.id == id }?.account ?: return
        viewModelScope.launch { repository.deleteAccount(account) }
    }

    fun restore(id: Long) {
        val account = uiState.value.accounts.firstOrNull { it.account.id == id }?.account ?: return
        viewModelScope.launch { repository.updateAccount(account.copy(archived = false)) }
    }

    /** Balance mode sets the live balance. Credit mode adds [credit] to it. */
    fun adjustBalance(id: Long, newBalance: Long?, credit: Long?) {
        val item = uiState.value.accounts.firstOrNull { it.account.id == id } ?: return
        val delta = when {
            newBalance != null -> newBalance - item.balanceMinor
            credit != null -> credit
            else -> return
        }
        if (delta == 0L) return
        viewModelScope.launch {
            repository.updateAccount(item.account.copy(initialBalanceMinor = item.account.initialBalanceMinor + delta))
        }
    }

    private fun buildGroups(
        accounts: List<AccountWithBalance>,
        rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
        english: Boolean,
    ): List<AccountGroupUi> {
        val active = accounts.filter { !it.account.archived }
        val archived = accounts.filter { it.account.archived }
        val groups = mutableListOf<AccountGroupUi>()
        groups += group(tr(english, "Счета", "Accounts"), active.filter { it.account.type == AccountType.REGULAR }, rates, collapsible = false)
        groups += group(tr(english, "Сбережения", "Savings"), active.filter { it.account.type == AccountType.SAVINGS }, rates, collapsible = false)
        if (archived.isNotEmpty()) {
            groups += group(tr(english, "Архив", "Archive"), archived, rates, collapsible = true)
        }
        return groups
    }

    private fun group(
        title: String,
        items: List<AccountWithBalance>,
        rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
        collapsible: Boolean,
    ): AccountGroupUi {
        val total = items.sumOf { Rates.toBase(it.balanceMinor, it.account.currency, rates) }
        return AccountGroupUi(
            title = title,
            totalText = CurrencyFormat.format(total, Money.BASE_CURRENCY),
            collapsible = collapsible,
            rows = items.map { item ->
                AccountRowUi(
                    id = item.account.id,
                    name = item.account.name,
                    balanceMinor = item.balanceMinor,
                    balanceText = CurrencyFormat.format(item.balanceMinor, item.account.currency),
                    currency = item.account.currency,
                    iconKey = item.account.iconKey,
                    colorHex = item.account.colorHex,
                    account = item.account,
                )
            },
        )
    }

    private fun buildDebts(
        accounts: List<AccountWithBalance>,
        rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
        english: Boolean,
    ): List<DebtGroupUi> {
        val debts = accounts.filter { !it.account.archived && it.account.type == AccountType.DEBT }
        val owe = debts.filter { it.balanceMinor < 0 }
        val owed = debts.filter { it.balanceMinor >= 0 }
        return listOfNotNull(
            if (owe.isNotEmpty()) debtGroup(tr(english, "Я должен", "I owe"), owe, rates, owe = true) else null,
            if (owed.isNotEmpty()) debtGroup(tr(english, "Мне должны", "I am owed"), owed, rates, owe = false) else null,
        )
    }

    private fun debtGroup(
        title: String,
        items: List<AccountWithBalance>,
        rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
        owe: Boolean,
    ): DebtGroupUi {
        val made = group(title, items, rates, collapsible = false)
        return DebtGroupUi(title = made.title, totalText = made.totalText, owe = owe, rows = made.rows)
    }

    private fun buildFinance(
        accounts: List<AccountWithBalance>,
        rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
    ): Pair<List<FinanceLineUi>, String> {
        val active = accounts.filter { !it.account.archived }
        val currencies = active.map { it.account.currency }.distinct().sortedBy { if (it == Money.BASE_CURRENCY) "" else it }
        val lines = currencies.map { currency ->
            var assets = 0L
            var debts = 0L
            active.filter { it.account.currency == currency }.forEach { item ->
                if (item.account.type == AccountType.DEBT || item.balanceMinor < 0) {
                    debts += abs(item.balanceMinor)
                } else {
                    assets += item.balanceMinor
                }
            }
            FinanceLineUi(
                label = CurrencyFormat.symbol(currency),
                assetsText = CurrencyFormat.format(assets, currency),
                debtsText = CurrencyFormat.format(debts, currency),
            )
        }
        val assetsBase = currencies.sumOf { currency ->
            val amount = active.filter { it.account.currency == currency }.sumOf { item ->
                if (item.account.type == AccountType.DEBT || item.balanceMinor < 0) 0L else item.balanceMinor
            }
            Rates.toBase(amount, currency, rates)
        }
        val debtsBase = currencies.sumOf { currency ->
            val amount = active.filter { it.account.currency == currency }.sumOf { item ->
                if (item.account.type == AccountType.DEBT || item.balanceMinor < 0) abs(item.balanceMinor) else 0L
            }
            Rates.toBase(amount, currency, rates)
        }
        val withTotal = lines + FinanceLineUi(
            label = "=",
            assetsText = CurrencyFormat.format(assetsBase, Money.BASE_CURRENCY),
            debtsText = CurrencyFormat.format(debtsBase, Money.BASE_CURRENCY),
        )
        return withTotal to CurrencyFormat.format(assetsBase - debtsBase, Money.BASE_CURRENCY)
    }
}

@Composable
fun AccountsScreen(
    createToken: Int,
    window: LongRange?,
    onTransactions: (Long) -> Unit,
    onEntry: (by.shimakser.moneygrid.ui.entry.EntryRequest) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var page by rememberSaveable { mutableStateOf(AccountsPage.LIST) }
    var archiveOpen by rememberSaveable { mutableStateOf(false) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    var actionId by rememberSaveable { mutableStateOf<Long?>(null) }

    val hasDebts = state.accounts.any { !it.account.archived && it.account.type == AccountType.DEBT }
    LaunchedEffect(createToken) {
        if (createToken > 0) {
            editor = "pick"
            editingId = null
        }
    }
    LaunchedEffect(hasDebts) {
        if (!hasDebts && page == AccountsPage.DEBTS) page = AccountsPage.LIST
    }

    Column(modifier.fillMaxSize()) {
        PageSwitch(page = page, showDebts = hasDebts, english = english, onSelect = { page = it })
        when (page) {
            AccountsPage.LIST -> LazyColumn(Modifier.fillMaxSize()) {
                state.groups.forEach { group ->
                    item(key = "h-${group.title}") {
                        GroupHeader(
                            title = group.title,
                            total = group.totalText,
                            collapsible = group.collapsible,
                            expanded = archiveOpen || !group.collapsible,
                            onToggle = { archiveOpen = !archiveOpen },
                        )
                    }
                    if (!group.collapsible || archiveOpen) {
                        items(group.rows, key = { it.id }) { row ->
                            AccountRow(row) {
                                val account = row.account
                                if (!account.archived && account.type == AccountType.DEBT) {
                                    editingId = row.id
                                    editor = "form"
                                } else {
                                    actionId = row.id
                                }
                            }
                        }
                    }
                }
            }
            AccountsPage.DEBTS -> LazyColumn(Modifier.fillMaxSize()) {
                state.debtGroups.forEach { group ->
                    item(key = "d-${group.title}") {
                        GroupHeader(
                            title = group.title,
                            total = group.totalText,
                            collapsible = false,
                            expanded = true,
                            onToggle = {},
                            totalColor = if (group.owe) ExpenseRed else IncomeGreen,
                        )
                    }
                    items(group.rows, key = { it.id }) { row ->
                        AccountRow(row) {
                            editingId = row.id
                            editor = "form"
                        }
                    }
                }
            }
            AccountsPage.FINANCES -> FinancesTable(lines = state.financeLines, netText = state.netText, english = english)
        }
    }

    val editing = state.accounts.firstOrNull { it.account.id == editingId }?.account
    if (editor != null) {
        AccountEditorSheet(
            pickingType = editor == "pick",
            initial = editing?.toDraft() ?: blankDraft(AccountType.REGULAR, state.accounts.size),
            onDismiss = { editor = null },
            onPickType = { type ->
                editingId = null
                editor = "form-$type"
            },
            formType = editor?.removePrefix("form-")?.let { runCatching { AccountType.valueOf(it) }.getOrNull() },
            onSave = { draft ->
                viewModel.save(draft)
                editor = null
                if (draft.type == AccountType.DEBT && !draft.archived) {
                    page = AccountsPage.DEBTS
                } else if (page == AccountsPage.DEBTS) {
                    page = AccountsPage.LIST
                }
            },
            onDelete = { id ->
                pendingDelete = id
            },
        )
    }

    val action = state.accounts.firstOrNull { it.account.id == actionId }
    if (action != null) {
        AccountActionSheet(
            item = action,
            window = window,
            onDismiss = { actionId = null },
            onEdit = {
                editingId = action.account.id
                editor = "form"
                actionId = null
            },
            onTransactions = {
                val id = action.account.id
                actionId = null
                onTransactions(id)
            },
            onEntry = {
                actionId = null
                onEntry(it)
            },
            onRestore = {
                viewModel.restore(action.account.id)
                actionId = null
            },
            onAdjust = { newBalance, credit ->
                viewModel.adjustBalance(action.account.id, newBalance, credit)
                actionId = null
            },
        )
    }

    if (pendingDelete != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(tr(english, "Удалить счёт?", "Delete account?")) },
            text = { Text(tr(english, "Операции этого счёта тоже будут удалены.", "Operations on this account will be deleted too.")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.delete(pendingDelete!!)
                    pendingDelete = null
                    editor = null
                }) { Text(tr(english, "Удалить", "Delete")) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingDelete = null }) { Text(tr(english, "Отмена", "Cancel")) }
            },
        )
    }
}

private fun blankDraft(type: AccountType, sortOrder: Int) = AccountDraft(
    id = null,
    name = "",
    type = type,
    currency = Money.BASE_CURRENCY,
    initialBalanceText = "",
    iconKey = when (type) {
        AccountType.SAVINGS -> "safe"
        AccountType.DEBT -> "bank"
        AccountType.REGULAR -> "card"
    },
    colorHex = "#5C6BC0",
    archived = false,
    sortOrder = sortOrder,
    includeInTotal = type == AccountType.REGULAR,
    countAsExpense = type == AccountType.DEBT,
)

private fun AccountEntity.toDraft() = AccountDraft(
    id = id,
    name = name,
    type = type,
    currency = currency,
    initialBalanceText = CurrencyFormat.plain(if (type == AccountType.DEBT) abs(initialBalanceMinor) else initialBalanceMinor),
    iOwe = type == AccountType.DEBT && initialBalanceMinor < 0,
    iconKey = iconKey,
    colorHex = colorHex,
    archived = archived,
    sortOrder = sortOrder,
    note = note,
    includeInTotal = includeInTotal,
    creditLimitText = CurrencyFormat.plain(creditLimitMinor),
    owedText = CurrencyFormat.plain(owedMinor),
    debtText = CurrencyFormat.plain((owedMinor - initialBalanceMinor).coerceAtLeast(0)),
    goalText = CurrencyFormat.plain(goalMinor),
    countAsExpense = countAsExpense,
)

@Composable
private fun PageSwitch(page: AccountsPage, showDebts: Boolean, english: Boolean, onSelect: (AccountsPage) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        PageTab(Icons.Filled.AccountBalanceWallet, tr(english, "Счета", "Accounts"), page == AccountsPage.LIST) { onSelect(AccountsPage.LIST) }
        if (showDebts) {
            PageTab(Icons.Filled.SwapVert, tr(english, "Долги", "Debts"), page == AccountsPage.DEBTS) { onSelect(AccountsPage.DEBTS) }
        }
        PageTab(Icons.Filled.PieChart, tr(english, "Мои финансы", "My finances"), page == AccountsPage.FINANCES) { onSelect(AccountsPage.FINANCES) }
    }
}

@Composable
private fun PageTab(icon: ImageVector, title: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                modifier = Modifier.padding(start = 6.dp),
                color = color,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(width = 72.dp, height = 2.dp)
                .background(if (selected) MaterialTheme.colorScheme.secondary else Color.Transparent),
        )
    }
}

@Composable
private fun GroupHeader(
    title: String,
    total: String,
    collapsible: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    totalColor: Color = IncomeGreen,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = collapsible, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(total, color = totalColor, fontWeight = FontWeight.SemiBold)
        if (collapsible) {
            androidx.compose.material3.Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AccountRow(row: AccountRowUi, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Visuals.color(row.colorHex)),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                imageVector = Visuals.icon(row.iconKey),
                contentDescription = null,
                tint = androidx.compose.ui.graphics.Color.White,
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(row.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = row.balanceText,
                color = if (row.balanceMinor >= 0) IncomeGreen else ExpenseRed,
                fontWeight = FontWeight.SemiBold,
            )
        }
        val goal = row.account.goalMinor
        if (row.account.type == AccountType.SAVINGS && goal > 0L) {
            val percent = savedPercent(row.balanceMinor, goal)
            Text(
                text = CurrencyFormat.format(goal, row.currency),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(end = 10.dp),
            )
            GoalRing(percent)
        }
    }
}

private fun savedPercent(balanceMinor: Long, goalMinor: Long): Int {
    if (goalMinor <= 0L) return 0
    return (balanceMinor.coerceAtLeast(0L).toDouble() / goalMinor * 100.0).roundToInt()
}

@Composable
private fun GoalRing(percent: Int) {
    val reached = percent > 0
    val color = if (reached) GoalOrange else ExpenseRed
    val track = if (reached) MaterialTheme.colorScheme.outline else color.copy(alpha = 0.85f)
    val sweep = (percent.coerceAtLeast(0).toFloat() / 100f).coerceIn(0f, 1f) * 360f
    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke,
            )
            if (sweep > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke,
                )
            }
        }
        Text(
            text = percent.toString(),
            color = color,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (percent >= 100) 11.sp else 13.sp,
        )
    }
}

@Composable
private fun FinancesTable(lines: List<FinanceLineUi>, netText: String, english: Boolean) {
    Column(Modifier.padding(16.dp)) {
        Text(tr(english, "Мои финансы", "My finances"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            FinanceRow(" ", tr(english, "АКТИВЫ", "ASSETS"), tr(english, "ДОЛГИ", "DEBTS"), header = true)
            lines.forEach { line ->
                FinanceRow(line.label, line.assetsText, line.debtsText, header = false)
            }
        }
        Text(
            text = netText,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            color = IncomeGreen,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun FinanceRow(label: String, assets: String, debts: String, header: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(
            text = label,
            modifier = Modifier.weight(0.6f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = assets,
            modifier = Modifier.weight(1.2f),
            color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else IncomeGreen,
            fontWeight = if (header) FontWeight.Medium else FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
        Text(
            text = debts,
            modifier = Modifier.weight(1.2f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (header) FontWeight.Medium else FontWeight.Normal,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}
