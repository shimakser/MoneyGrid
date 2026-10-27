package by.shimakser.moneygrid.ui.screens.operations

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.GridBlue
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OperationSearchSheet(
    initial: OperationSearch,
    onDismiss: () -> Unit,
    onApply: (OperationSearch) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val accounts by ServiceLocator.repository.observeAccountsWithBalance().collectAsState(initial = emptyList())
    val categories by ServiceLocator.repository.observeCategories().collectAsState(initial = emptyList())
    var draft by remember { mutableStateOf(initial) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = tr(english, "Закрыть", "Close"))
                }
                Text(
                    tr(english, "Поиск", "Search"),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = { onApply(draft) },
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFD6D8F5),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF2A2C55))
                        Text(
                            tr(english, "Готово", "Done"),
                            modifier = Modifier.padding(start = 6.dp),
                            color = Color(0xFF2A2C55),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            SectionTitle(tr(english, "Заметки", "Notes"))
            OutlinedTextField(
                value = draft.note,
                onValueChange = { draft = draft.copy(note = it) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text(tr(english, "Заметки…", "Notes…")) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null) },
                singleLine = true,
            )
            SectionTitle(tr(english, "Тип операции", "Operation type"))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TypeChip(TransactionType.EXPENSE, tr(english, "Расход", "Expense"), Icons.Filled.ArrowDownward, ExpenseRed, draft, Modifier.weight(1f)) {
                    draft = toggleType(draft, TransactionType.EXPENSE)
                }
                TypeChip(TransactionType.INCOME, tr(english, "Доход", "Income"), Icons.Filled.ArrowUpward, IncomeGreen, draft, Modifier.weight(1f)) {
                    draft = toggleType(draft, TransactionType.INCOME)
                }
                TypeChip(TransactionType.TRANSFER, tr(english, "Перевод", "Transfer"), Icons.AutoMirrored.Filled.CompareArrows, MaterialTheme.colorScheme.onSurface, draft, Modifier.weight(1f)) {
                    draft = toggleType(draft, TransactionType.TRANSFER)
                }
            }
            SectionTitle(tr(english, "Счета", "Accounts"))
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                accounts.filter { !it.account.archived }.forEach { item ->
                    val selected = item.account.id in draft.accountIds
                    val color = Visuals.color(item.account.colorHex)
                    Surface(
                        onClick = {
                            draft = draft.copy(accountIds = toggle(draft.accountIds, item.account.id))
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (selected) color else color.copy(alpha = 0.7f)),
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Visuals.icon(item.account.iconKey), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                                Text(item.account.name, modifier = Modifier.padding(start = 6.dp), color = color)
                            }
                            Text(
                                CurrencyFormat.format(item.balanceMinor, item.account.currency),
                                color = if (item.balanceMinor >= 0) IncomeGreen else ExpenseRed,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            CategoryBlock(
                title = tr(english, "Расходы", "Expenses"),
                items = categories.filter { it.parentId == null && it.type == CategoryType.EXPENSE },
                selected = draft.categoryIds,
                onToggle = { draft = draft.copy(categoryIds = toggle(draft.categoryIds, it)) },
            )
            CategoryBlock(
                title = tr(english, "Доходы", "Income"),
                items = categories.filter { it.parentId == null && it.type == CategoryType.INCOME },
                selected = draft.categoryIds,
                onToggle = { draft = draft.copy(categoryIds = toggle(draft.categoryIds, it)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationPickerSheet(
    month: YearMonth,
    onDismiss: () -> Unit,
    onCategory: (TransactionType, Long) -> Unit,
    onAccount: (Long) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val settings by ServiceLocator.settings.settings.collectAsState()
    val balances by ServiceLocator.repository.observeAccountsWithBalance().collectAsState(initial = emptyList())
    val categories by ServiceLocator.repository.observeCategories().collectAsState(initial = emptyList())
    val txs by ServiceLocator.repository.observeTransactions().collectAsState(initial = emptyList())
    val rates by ServiceLocator.repository.observeRates().collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf(TransactionType.EXPENSE) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val kind = if (tab == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val totals = Ledger.totalsByCategory(txs, categories, month, tab, rates, settings.monthStartDay)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            PickerTab(tr(english, "Доход", "Income"), Icons.Filled.ArrowUpward, tab == TransactionType.INCOME, Modifier.weight(1f)) {
                tab = TransactionType.INCOME
            }
            PickerTab(tr(english, "Расход", "Expense"), Icons.Filled.ArrowDownward, tab == TransactionType.EXPENSE, Modifier.weight(1f)) {
                tab = TransactionType.EXPENSE
            }
            PickerTab(tr(english, "Перевод", "Transfer"), Icons.AutoMirrored.Filled.CompareArrows, tab == TransactionType.TRANSFER, Modifier.weight(1f)) {
                tab = TransactionType.TRANSFER
            }
        }
        if (tab == TransactionType.TRANSFER) {
            TransferList(balances, rates, settings.baseCurrency, english, onAccount)
        } else {
            CategoryGrid(categories, kind, totals, settings.baseCurrency, rates) { onCategory(tab, it) }
        }
    }
}

@Composable
private fun CategoryGrid(
    categories: List<by.shimakser.moneygrid.data.local.entity.CategoryEntity>,
    kind: CategoryType,
    totals: Map<Long, Long>,
    base: String,
    rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
    onPick: (Long) -> Unit,
) {
    val parents = categories.filter { it.parentId == null && it.type == kind }
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        parents.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                row.forEach { category ->
                    val amount = Rates.fromBase(totals[category.id] ?: 0L, base, rates)
                    Column(
                        Modifier.weight(1f).clickable { onPick(category.id) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape).background(Visuals.color(category.colorHex)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Visuals.icon(category.iconKey), contentDescription = null, tint = Color.White)
                        }
                        Text(category.name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                        Text(
                            CurrencyFormat.format(amount, base),
                            color = if (kind == CategoryType.INCOME) IncomeGreen else ExpenseRed,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TransferList(
    accounts: List<by.shimakser.moneygrid.data.model.AccountWithBalance>,
    rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
    base: String,
    english: Boolean,
    onAccount: (Long) -> Unit,
) {
    val visible = accounts.filter { !it.account.archived }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        AccountGroup(
            tr(english, "Счета", "Accounts"),
            visible.filter { it.account.type != AccountType.SAVINGS },
            rates,
            base,
            onAccount,
        )
        AccountGroup(
            tr(english, "Сбережения", "Savings"),
            visible.filter { it.account.type == AccountType.SAVINGS },
            rates,
            base,
            onAccount,
        )
    }
}

@Composable
private fun AccountGroup(
    title: String,
    items: List<by.shimakser.moneygrid.data.model.AccountWithBalance>,
    rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
    base: String,
    onAccount: (Long) -> Unit,
) {
    if (items.isEmpty()) return
    val total = items.sumOf { Rates.convert(it.balanceMinor, it.account.currency, base, rates) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Text(CurrencyFormat.format(total, base), color = IncomeGreen)
    }
    items.forEach { item -> AccountLine(item.account, item.balanceMinor) { onAccount(item.account.id) } }
}

@Composable
private fun AccountLine(account: AccountEntity, balance: Long, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Visuals.color(account.colorHex)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Visuals.icon(account.iconKey), contentDescription = null, tint = Color.White)
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(account.name)
            Text(
                CurrencyFormat.format(balance, account.currency),
                color = if (balance >= 0) IncomeGreen else ExpenseRed,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PickerTab(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (selected) GridBlue else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                label,
                modifier = Modifier.padding(start = 6.dp),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            Modifier.padding(top = 6.dp).fillMaxWidth().height(2.dp).background(if (selected) GridBlue else Color.Transparent),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryBlock(
    title: String,
    items: List<by.shimakser.moneygrid.data.local.entity.CategoryEntity>,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
) {
    if (items.isEmpty()) return
    SectionTitle(title)
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { category ->
            val on = category.id in selected
            val color = Visuals.color(category.colorHex)
            Surface(
                onClick = { onToggle(category.id) },
                shape = RoundedCornerShape(50),
                color = if (on) color.copy(alpha = 0.2f) else Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(1.dp, color),
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Visuals.icon(category.iconKey), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                    Text(category.name, modifier = Modifier.padding(start = 6.dp), color = color)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun TypeChip(
    type: TransactionType,
    label: String,
    icon: ImageVector,
    color: Color,
    draft: OperationSearch,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val selected = type in draft.types
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, color),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = color)
            Text(label, color = color, textAlign = TextAlign.Center)
        }
    }
}

private fun toggleType(search: OperationSearch, type: TransactionType): OperationSearch {
    val next = search.types.toMutableSet()
    if (!next.add(type)) next.remove(type)
    return search.copy(types = next)
}

private fun toggle(ids: Set<Long>, id: Long): Set<Long> {
    val next = ids.toMutableSet()
    if (!next.add(id)) next.remove(id)
    return next
}
