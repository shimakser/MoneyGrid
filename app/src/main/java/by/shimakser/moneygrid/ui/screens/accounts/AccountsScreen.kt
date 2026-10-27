package by.shimakser.moneygrid.ui.screens.accounts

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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class AccountsPage { LIST, FINANCES }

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

data class AccountsUiState(
    val groups: List<AccountGroupUi> = emptyList(),
    val financeLines: List<FinanceLineUi> = emptyList(),
    val netText: String = "р. 0.00",
    val accounts: List<AccountWithBalance> = emptyList(),
)

class AccountsViewModel : ViewModel() {
    private val repository = ServiceLocator.repository

    val uiState: StateFlow<AccountsUiState> = combine(
        repository.observeAccountsWithBalance(),
        repository.observeRates(),
    ) { accounts, rates ->
        AccountsUiState(
            groups = buildGroups(accounts, rates),
            financeLines = buildFinance(accounts, rates).first,
            netText = buildFinance(accounts, rates).second,
            accounts = accounts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsUiState())

    fun save(draft: AccountDraft) {
        val entered = by.shimakser.moneygrid.data.model.Money.toMinorOrNull(draft.initialBalanceText) ?: 0L
        val stored = if (draft.type == AccountType.DEBT) -abs(entered) else entered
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
        )
        viewModelScope.launch {
            if (draft.id == null) repository.addAccount(entity) else repository.updateAccount(entity)
        }
    }

    fun delete(id: Long) {
        val account = uiState.value.accounts.firstOrNull { it.account.id == id }?.account ?: return
        viewModelScope.launch { repository.deleteAccount(account) }
    }

    private fun buildGroups(accounts: List<AccountWithBalance>, rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>): List<AccountGroupUi> {
        val active = accounts.filter { !it.account.archived }
        val archived = accounts.filter { it.account.archived }
        val groups = mutableListOf<AccountGroupUi>()
        groups += group("Счета", active.filter { it.account.type != AccountType.SAVINGS }, rates, collapsible = false)
        groups += group("Сбережения", active.filter { it.account.type == AccountType.SAVINGS }, rates, collapsible = false)
        if (archived.isNotEmpty()) {
            groups += group("Архив", archived, rates, collapsible = true)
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
    modifier: Modifier = Modifier,
    viewModel: AccountsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var page by rememberSaveable { mutableStateOf(AccountsPage.LIST) }
    var archiveOpen by rememberSaveable { mutableStateOf(false) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(createToken) {
        if (createToken > 0) {
            editor = "pick"
            editingId = null
        }
    }

    Column(modifier.fillMaxSize()) {
        PageSwitch(page = page, onSelect = { page = it })
        if (page == AccountsPage.LIST) {
            LazyColumn(Modifier.fillMaxSize()) {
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
                                editingId = row.id
                                editor = "form"
                            }
                        }
                    }
                }
            }
        } else {
            FinancesTable(lines = state.financeLines, netText = state.netText)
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
            },
            onDelete = { id ->
                pendingDelete = id
            },
        )
    }

    if (pendingDelete != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить счёт?") },
            text = { Text("Операции этого счёта тоже будут удалены.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.delete(pendingDelete!!)
                    pendingDelete = null
                    editor = null
                }) { Text("Удалить") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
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
    iconKey = if (type == AccountType.SAVINGS) "safe" else "card",
    colorHex = when (type) {
        AccountType.REGULAR -> "#FFCA28"
        AccountType.DEBT -> "#EF5350"
        AccountType.SAVINGS -> "#33691E"
    },
    archived = false,
    sortOrder = sortOrder,
)

private fun AccountEntity.toDraft() = AccountDraft(
    id = id,
    name = name,
    type = type,
    currency = currency,
    initialBalanceText = CurrencyFormat.plain(if (type == AccountType.DEBT) abs(initialBalanceMinor) else initialBalanceMinor),
    iconKey = iconKey,
    colorHex = colorHex,
    archived = archived,
    sortOrder = sortOrder,
)

@Composable
private fun PageSwitch(page: AccountsPage, onSelect: (AccountsPage) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        PageTab("Счета", page == AccountsPage.LIST) { onSelect(AccountsPage.LIST) }
        PageTab("Мои финансы", page == AccountsPage.FINANCES) { onSelect(AccountsPage.FINANCES) }
    }
}

@Composable
private fun PageTab(title: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(width = 72.dp, height = 2.dp)
                .background(if (selected) MaterialTheme.colorScheme.secondary else androidx.compose.ui.graphics.Color.Transparent),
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
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = collapsible, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(total, color = IncomeGreen, fontWeight = FontWeight.SemiBold)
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
        Column(Modifier.padding(start = 12.dp)) {
            Text(row.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = row.balanceText,
                color = if (row.balanceMinor >= 0) IncomeGreen else ExpenseRed,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun FinancesTable(lines: List<FinanceLineUi>, netText: String) {
    Column(Modifier.padding(16.dp)) {
        Text("Мои финансы", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            FinanceRow(" ", "АКТИВЫ", "ДОЛГИ", header = true)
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
