package by.shimakser.moneygrid.ui.screens.accounts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.entry.AmountExpression
import by.shimakser.moneygrid.ui.entry.EntryRequest
import by.shimakser.moneygrid.ui.entry.PickerGoalRing
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import java.math.BigDecimal
import kotlin.math.roundToInt

private enum class ActionPage { MENU, BALANCE, MOVE }

private val WithdrawPurple = Color(0xFF9C4DCC)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountActionSheet(
    item: AccountWithBalance,
    window: LongRange?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onTransactions: () -> Unit,
    onEntry: (EntryRequest) -> Unit,
    onRestore: () -> Unit,
    onAdjust: (newBalance: Long?, credit: Long?) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val account = item.account
    var page by remember { mutableStateOf(ActionPage.MENU) }
    var incoming by remember { mutableStateOf(true) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    BackHandler(enabled = page != ActionPage.MENU) { page = ActionPage.MENU }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            AccountBanner(item, english)
            Column(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .padding(bottom = 24.dp),
            ) {
                when (page) {
                    ActionPage.MENU -> ActionMenu(
                        english = english,
                        archived = account.archived,
                        color = Visuals.color(account.colorHex),
                        onEdit = onEdit,
                        onBalance = { page = ActionPage.BALANCE },
                        onTransactions = onTransactions,
                        onRecharge = {
                            incoming = true
                            page = ActionPage.MOVE
                        },
                        onWithdraw = {
                            incoming = false
                            page = ActionPage.MOVE
                        },
                        onRestore = onRestore,
                    )
                    ActionPage.BALANCE -> BalancePad(
                        item = item,
                        english = english,
                        onApply = onAdjust,
                    )
                    ActionPage.MOVE -> MovePicker(
                        item = item,
                        incoming = incoming,
                        window = window,
                        english = english,
                        onEntry = onEntry,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountBanner(item: AccountWithBalance, english: Boolean) {
    val account = item.account
    val kind = when (account.type) {
        AccountType.SAVINGS -> tr(english, "Сбережения", "Savings")
        AccountType.DEBT -> tr(english, "Долг", "Debt")
        AccountType.REGULAR -> tr(english, "Счёт", "Account")
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Visuals.color(account.colorHex))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Visuals.icon(account.iconKey), contentDescription = null, tint = Color.White)
            }
            Text(
                account.name,
                modifier = Modifier.padding(start = 12.dp),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Text(
            kind,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
        Text(
            CurrencyFormat.format(item.balanceMinor, account.currency),
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}

@Composable
private fun ActionMenu(
    english: Boolean,
    archived: Boolean,
    color: Color,
    onEdit: () -> Unit,
    onBalance: () -> Unit,
    onTransactions: () -> Unit,
    onRecharge: () -> Unit,
    onWithdraw: () -> Unit,
    onRestore: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        ActionButton(Icons.Filled.Edit, tr(english, "Изменить", "Edit"), color, onEdit)
        if (!archived) ActionButton(Icons.Filled.Sync, tr(english, "Баланс", "Balance"), Color(0xFF5C6370), onBalance)
        ActionButton(Icons.Filled.Receipt, tr(english, "Операции", "Transactions"), color, onTransactions)
    }
    if (archived) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.Center) {
            ActionButton(Icons.Filled.ArrowUpward, tr(english, "Восстановить", "Restore"), color, onRestore)
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            ActionButton(Icons.Filled.ArrowUpward, tr(english, "Пополнить", "Recharge"), IncomeGreen, onRecharge)
            ActionButton(Icons.Filled.ArrowDownward, tr(english, "Снять", "Withdraw"), WithdrawPurple, onWithdraw)
        }
    }
}

@Composable
private fun ActionButton(icon: ImageVector, title: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).padding(8.dp)) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White)
        }
        Text(title, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun BalancePad(
    item: AccountWithBalance,
    english: Boolean,
    onApply: (Long?, Long?) -> Unit,
) {
    var balanceMode by remember { mutableStateOf(true) }
    var expression by remember(item.account.id) { mutableStateOf(CurrencyFormat.plain(item.balanceMinor)) }
    val shown = balanceText(expression, item.account.currency)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            if (balanceMode) tr(english, "Баланс счёта", "Account balance") else tr(english, "Кредит", "Credit"),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            shown,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            textAlign = TextAlign.Center,
            color = IncomeGreen,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.headlineSmall,
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeChip(tr(english, "КРЕДИТ", "CREDIT"), !balanceMode, Modifier.weight(1f)) {
                balanceMode = false
                expression = ""
            }
            ModeChip(tr(english, "БАЛАНС", "BALANCE"), balanceMode, Modifier.weight(1f)) {
                balanceMode = true
                expression = CurrencyFormat.plain(item.balanceMinor)
            }
        }
        BalanceKeys(
            currency = item.account.currency,
            confirm = Visuals.color(item.account.colorHex),
            onDigit = { expression = AmountExpression.onDigit(expression, it) },
            onDot = { expression = AmountExpression.onDot(expression) },
            onOperator = { expression = AmountExpression.onOperator(expression, it) },
            onBackspace = { expression = AmountExpression.backspace(expression) },
            onConfirm = {
                val amount = AmountExpression.evaluate(expression, allowNonPositive = balanceMode)
                    ?: if (balanceMode && expression.isEmpty()) BigDecimal.ZERO else null
                if (amount == null) return@BalanceKeys
                val minor = Money.toMinor(amount)
                if (balanceMode) onApply(minor, null) else onApply(null, minor)
            },
            modifier = Modifier.padding(top = 12.dp).height(280.dp),
        )
    }
}

@Composable
private fun ModeChip(title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, if (selected) IncomeGreen else MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .background(if (selected) IncomeGreen else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
}

private fun balanceText(expression: String, currency: String): String {
    val value = AmountExpression.evaluate(expression, allowNonPositive = true)
    return if (value != null && expression.none { it in "+*/" }) {
        CurrencyFormat.format(Money.toMinor(value), currency)
    } else {
        "${CurrencyFormat.symbol(currency)} ${AmountExpression.display(expression)}"
    }
}

@Composable
private fun BalanceKeys(
    currency: String,
    confirm: Color,
    onDigit: (Char) -> Unit,
    onDot: () -> Unit,
    onOperator: (Char) -> Unit,
    onBackspace: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val symbol = CurrencyFormat.symbol(currency)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(3f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyLine { KeyCell("÷") { onOperator('/') }; KeyCell("7") { onDigit('7') }; KeyCell("8") { onDigit('8') }; KeyCell("9") { onDigit('9') } }
            KeyLine { KeyCell("×") { onOperator('*') }; KeyCell("4") { onDigit('4') }; KeyCell("5") { onDigit('5') }; KeyCell("6") { onDigit('6') } }
            KeyLine { KeyCell("−") { onOperator('-') }; KeyCell("1") { onDigit('1') }; KeyCell("2") { onDigit('2') }; KeyCell("3") { onDigit('3') } }
            KeyLine { KeyCell("+") { onOperator('+') }; KeyCell(symbol) {}; KeyCell("0") { onDigit('0') }; KeyCell(".") { onDot() } }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onBackspace),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null)
            }
            Box(
                Modifier.weight(3f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(confirm).clickable(onClick = onConfirm),
                contentAlignment = Alignment.Center,
            ) {
                Text("✓", color = Color.White, fontSize = 28.sp)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.KeyLine(
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.KeyCell(text: String, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun MovePicker(
    item: AccountWithBalance,
    incoming: Boolean,
    window: LongRange?,
    english: Boolean,
    onEntry: (EntryRequest) -> Unit,
) {
    var fromAccount by remember { mutableStateOf(false) }
    val settings by ServiceLocator.settings.settings.collectAsState()
    val categories by ServiceLocator.repository.observeCategories().collectAsState(initial = emptyList())
    val txs by ServiceLocator.repository.observeTransactions().collectAsState(initial = emptyList())
    val rates by ServiceLocator.repository.observeRates().collectAsState(initial = emptyList())
    val balances by ServiceLocator.repository.observeAccountsWithBalance().collectAsState(initial = emptyList())
    val kind = if (incoming) CategoryType.INCOME else CategoryType.EXPENSE
    val type = if (incoming) TransactionType.INCOME else TransactionType.EXPENSE
    val totals = Ledger.totalsByCategory(txs, categories, window, type, rates)
    val parents = categories.filter { it.parentId == null && it.type == kind && !it.archived }
    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            MoveTab(
                icon = if (incoming) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                title = if (incoming) tr(english, "Доход", "Income") else tr(english, "Расход", "Expense"),
                selected = !fromAccount,
                onClick = { fromAccount = false },
                modifier = Modifier.weight(1f),
            )
            MoveTab(
                icon = Icons.Filled.Sync,
                title = if (incoming) tr(english, "Со счёта", "From account") else tr(english, "На счёт", "To account"),
                selected = fromAccount,
                onClick = { fromAccount = true },
                modifier = Modifier.weight(1f),
            )
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            if (!fromAccount) {
                parents.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                        row.forEach { category ->
                            val amount = Rates.fromBase(totals[category.id] ?: 0L, settings.baseCurrency, rates)
                            Column(
                                Modifier.weight(1f).clickable {
                                    onEntry(EntryRequest(type = type, categoryId = category.id, accountId = item.account.id))
                                }.padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(category.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                                Box(
                                    Modifier.padding(top = 6.dp).size(52.dp).clip(CircleShape).background(Visuals.color(category.colorHex)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Visuals.icon(category.iconKey), contentDescription = null, tint = Color.White)
                                }
                                Text(
                                    CurrencyFormat.format(amount, settings.baseCurrency),
                                    color = Visuals.color(category.colorHex),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                AccountChoices(balances, item.account.id, settings.baseCurrency, rates, english) { otherId ->
                    val request = if (incoming) {
                        EntryRequest(type = TransactionType.TRANSFER, accountId = otherId, toAccountId = item.account.id)
                    } else {
                        EntryRequest(type = TransactionType.TRANSFER, accountId = item.account.id, toAccountId = otherId)
                    }
                    onEntry(request)
                }
            }
        }
    }
}

@Composable
private fun MoveTab(icon: ImageVector, title: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(title, color = color, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(start = 6.dp))
        }
        HorizontalDivider(Modifier.padding(top = 8.dp), color = if (selected) color else Color.Transparent)
    }
}

@Composable
private fun AccountChoices(
    balances: List<AccountWithBalance>,
    currentId: Long,
    base: String,
    rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
    english: Boolean,
    onPick: (Long) -> Unit,
) {
    val visible = balances.filter { !it.account.archived && it.account.id != currentId }
    ChoiceGroup(tr(english, "Счета", "Accounts"), visible.filter { it.account.type == AccountType.REGULAR }, base, rates, onPick)
    ChoiceGroup(tr(english, "Сбережения", "Savings"), visible.filter { it.account.type == AccountType.SAVINGS }, base, rates, onPick)
    ChoiceGroup(tr(english, "Долги", "Debts"), visible.filter { it.account.type == AccountType.DEBT }, base, rates, onPick)
}

@Composable
private fun ChoiceGroup(
    title: String,
    items: List<AccountWithBalance>,
    base: String,
    rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
    onPick: (Long) -> Unit,
) {
    if (items.isEmpty()) return
    val total = items.sumOf { Rates.convert(it.balanceMinor, it.account.currency, base, rates) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(CurrencyFormat.format(total, base), color = IncomeGreen, fontWeight = FontWeight.SemiBold)
    }
    items.forEach { item ->
        val goal = item.account.goalMinor
        Row(
            Modifier.fillMaxWidth().clickable { onPick(item.account.id) }.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Visuals.color(item.account.colorHex)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Visuals.icon(item.account.iconKey), contentDescription = null, tint = Color.White)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(item.account.name)
                Text(
                    CurrencyFormat.format(item.balanceMinor, item.account.currency),
                    color = when {
                        item.balanceMinor > 0L -> IncomeGreen
                        item.balanceMinor < 0L -> ExpenseRed
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (item.account.type == AccountType.SAVINGS && goal > 0L) {
                val percent = (item.balanceMinor.coerceAtLeast(0L).toDouble() / goal * 100.0).roundToInt()
                PickerGoalRing(percent)
            }
        }
    }
}
