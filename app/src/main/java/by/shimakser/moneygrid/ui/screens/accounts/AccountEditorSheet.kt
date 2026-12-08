package by.shimakser.moneygrid.ui.screens.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.components.AmountDialog
import by.shimakser.moneygrid.ui.components.IconColorPicker
import by.shimakser.moneygrid.ui.entry.AmountExpression
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.GridBlue
import by.shimakser.moneygrid.ui.theme.IncomeGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorSheet(
    pickingType: Boolean,
    formType: AccountType?,
    initial: AccountDraft,
    onDismiss: () -> Unit,
    onPickType: (AccountType) -> Unit,
    onSave: (AccountDraft) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (pickingType && initial.id == null && formType == null) {
        ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
            TypePicker(onPickType)
        }
    } else {
        val seed = if (initial.id == null) {
            blankDraft(formType ?: initial.type, initial.sortOrder)
        } else {
            initial
        }
        AccountForm(seed = seed, onDismiss = onDismiss, onSave = onSave, onDelete = onDelete)
    }
}

@Composable
private fun TypePicker(onPick: (AccountType) -> Unit) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            tr(english, "Новый счёт", "New account"),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 8.dp).align(Alignment.CenterHorizontally),
        )
        TypeRow(Icons.Filled.AccountBalanceWallet, tr(english, "Обычный", "Regular"), tr(english, "Наличные, карта, ...", "Cash, card, ..."), AccountType.REGULAR, onPick)
        TypeRow(Icons.Filled.CreditCard, tr(english, "Долговой", "Debt"), tr(english, "Кредит, ипотека, ...", "Credit, mortgage, ..."), AccountType.DEBT, onPick)
        TypeRow(Icons.Filled.Savings, tr(english, "Накопительный", "Savings"), tr(english, "Сбережения, цель, ...", "Savings, goal, ..."), AccountType.SAVINGS, onPick)
    }
}

@Composable
private fun TypeRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    type: AccountType,
    onPick: (AccountType) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onPick(type) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AccountForm(
    seed: AccountDraft,
    onDismiss: () -> Unit,
    onSave: (AccountDraft) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var name by rememberSaveable { mutableStateOf(seed.name) }
    var type by rememberSaveable { mutableStateOf(seed.type.name) }
    var currency by rememberSaveable { mutableStateOf(seed.currency) }
    var balance by rememberSaveable { mutableStateOf(seed.initialBalanceText) }
    var credit by rememberSaveable { mutableStateOf(seed.creditLimitText) }
    var owed by rememberSaveable { mutableStateOf(seed.owedText) }
    var debt by rememberSaveable { mutableStateOf(seed.debtText) }
    var goal by rememberSaveable { mutableStateOf(seed.goalText) }
    var note by rememberSaveable { mutableStateOf(seed.note) }
    var include by rememberSaveable { mutableStateOf(seed.includeInTotal) }
    var countExpense by rememberSaveable { mutableStateOf(seed.countAsExpense) }
    var iOwe by rememberSaveable { mutableStateOf(seed.iOwe) }
    var debtPad by rememberSaveable { mutableStateOf(seed.id == null && seed.type == AccountType.DEBT) }
    var expression by rememberSaveable { mutableStateOf(seed.initialBalanceText.ifBlank { "0" }) }
    var padOwe by rememberSaveable { mutableStateOf(seed.iOwe) }
    var iconKey by rememberSaveable { mutableStateOf(seed.iconKey) }
    var colorHex by rememberSaveable { mutableStateOf(seed.colorHex) }
    var archived by rememberSaveable { mutableStateOf(seed.archived) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingLook by rememberSaveable { mutableStateOf(false) }
    var pickingCurrency by rememberSaveable { mutableStateOf(false) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    var amountTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingAccountType by rememberSaveable { mutableStateOf(false) }
    val accountType = runCatching { AccountType.valueOf(type) }.getOrDefault(seed.type)
    val title = if (seed.id == null) tr(english, "Новый счёт", "New account") else seed.name.ifBlank { tr(english, "Счёт", "Account") }
    fun commitDebt() {
        val evaluated = AmountExpression.evaluate(expression)
        val minor = if (evaluated != null) Money.toMinor(evaluated) else 0L
        balance = CurrencyFormat.plain(minor)
        iOwe = padOwe
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            if (pickingLook) {
                IconColorPicker(
                    iconKey = iconKey,
                    colorHex = colorHex,
                    english = english,
                    title = tr(english, "Значок счёта", "Account icon"),
                    onDismiss = { pickingLook = false },
                    onDone = { nextIcon, nextColor ->
                        iconKey = nextIcon
                        colorHex = nextColor
                        pickingLook = false
                    },
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = tr(english, "Закрыть", "Close")) }
                        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        Button(onClick = {
                            if (name.isBlank()) {
                                error = tr(english, "Введите название", "Enter a name")
                                return@Button
                            }
                            if (accountType == AccountType.DEBT) commitDebt()
                            onSave(
                                seed.copy(
                                    name = name.trim(),
                                    type = accountType,
                                    currency = currency,
                                    initialBalanceText = balance,
                                    iconKey = iconKey,
                                    colorHex = colorHex,
                                    archived = archived,
                                    note = note,
                                    includeInTotal = include,
                                    creditLimitText = credit,
                                    owedText = owed,
                                    debtText = debt,
                                    goalText = goal,
                                    countAsExpense = countExpense,
                                    iOwe = iOwe,
                                ),
                            )
                        }, shape = RoundedCornerShape(50)) {
                            Text(tr(english, "Готово", "Done"))
                        }
                    }
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(tr(english, "Название", "Name")) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                Modifier
                                    .padding(start = 12.dp)
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Visuals.color(colorHex))
                                    .clickable { pickingLook = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Visuals.icon(iconKey), contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                        }
                        SectionLabel(tr(english, "Счёт", "Account"))
                        InfoRow(
                            icon = typeIcon(accountType),
                            title = tr(english, "Тип", "Type"),
                            value = typeLabel(accountType, english),
                            onClick = { pickingAccountType = true },
                        )
                        InfoRow(
                            icon = Icons.Filled.AccountBalance,
                            title = tr(english, "Валюта счёта", "Account currency"),
                            value = currencyLabel(currency, english),
                            onClick = { if (seed.id == null) pickingCurrency = true },
                        )
                        InfoRow(
                            icon = Icons.Filled.Description,
                            title = tr(english, "Описание", "Description"),
                            value = note,
                            onClick = { editingNote = true },
                        )
                        SectionLabel(tr(english, "Баланс", "Balance"))
                        when (accountType) {
                            AccountType.DEBT -> {
                                val label = if (iOwe) tr(english, "Я должен", "I owe") else tr(english, "Мне должны", "I am owed")
                                AmountRow(label, balance, currency, if (iOwe) ExpenseRed else IncomeGreen) {
                                    expression = balance.ifBlank { "0" }
                                    padOwe = iOwe
                                    debtPad = true
                                }
                            }
                            AccountType.SAVINGS -> {
                                AmountRow(tr(english, "Баланс счёта", "Account balance"), balance, currency) { amountTarget = "balance" }
                                AmountRow(tr(english, "Цель", "Goal"), goal, currency) { amountTarget = "goal" }
                            }
                            AccountType.REGULAR -> {
                                AmountRow(tr(english, "Баланс счёта", "Account balance"), balance, currency) { amountTarget = "balance" }
                                AmountRow(tr(english, "Кредитный лимит", "Credit limit"), credit, currency) { amountTarget = "credit" }
                            }
                        }
                        SwitchRow(tr(english, "Учитывать в общем балансе", "Include in total balance"), include) { include = it }
                        if (accountType == AccountType.DEBT) {
                            SwitchRow(tr(english, "Показывать в расходах", "Display in expenses"), countExpense) { countExpense = it }
                        }
                        if (seed.id != null) {
                            SwitchRow(tr(english, "В архиве", "Archived"), archived) { archived = it }
                            TextButton(onClick = { onDelete(seed.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text(tr(english, "Удалить счёт", "Delete account"), color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (error != null) {
                            Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
                    if (debtPad && accountType == AccountType.DEBT) {
                        DebtKeypad(
                            english = english,
                            currency = currency,
                            expression = expression,
                            iOwe = padOwe,
                            onExpression = { expression = it },
                            onDirection = { padOwe = it },
                            onConfirm = {
                                commitDebt()
                                debtPad = false
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
    if (pickingCurrency) {
        CurrencyDialog(english, currency, { pickingCurrency = false }) {
            currency = it
            pickingCurrency = false
        }
    }
    if (editingNote) {
        NoteDialog(english, note, { editingNote = false }) {
            note = it
            editingNote = false
        }
    }
    if (pickingAccountType) {
        TypeDialog(english, { pickingAccountType = false }) {
            type = it.name
            pickingAccountType = false
        }
    }
    val target = amountTarget
    if (target != null) {
        val initialText = when (target) {
            "credit" -> credit
            "owed" -> owed
            "debt" -> debt
            "goal" -> goal
            else -> balance
        }
        AmountDialog(amountTitle(target, english), initialText, { amountTarget = null }) { text ->
            when (target) {
                "credit" -> credit = text
                "owed" -> owed = text
                "debt" -> debt = text
                "goal" -> goal = text
                else -> balance = text
            }
            amountTarget = null
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title)
            if (value.isNotBlank()) {
                Text(value, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AmountRow(label: String, text: String, currency: String, valueColor: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    val minor = Money.toMinorOrNull(text) ?: 0L
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), color = valueColor)
        Text(CurrencyFormat.format(minor, currency), color = valueColor)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun NoteDialog(english: Boolean, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(english, "Описание", "Description")) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onSave(text.trim()) }) { Text(tr(english, "Готово", "Done")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Отмена", "Cancel")) } },
    )
}

@Composable
private fun CurrencyDialog(english: Boolean, selected: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(english, "Валюта счёта", "Account currency")) },
        text = {
            Column {
                CurrencyFormat.choices.forEach { code ->
                    Text(
                        currencyLabel(code, english),
                        modifier = Modifier.fillMaxWidth().clickable { onPick(code) }.padding(vertical = 10.dp),
                        color = if (code == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Закрыть", "Close")) } },
    )
}

@Composable
private fun TypeDialog(english: Boolean, onDismiss: () -> Unit, onPick: (AccountType) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(english, "Тип", "Type")) },
        text = {
            Column {
                AccountType.entries.forEach { type ->
                    Text(
                        typeLabel(type, english),
                        modifier = Modifier.fillMaxWidth().clickable { onPick(type) }.padding(vertical = 10.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Закрыть", "Close")) } },
    )
}

private fun typeIcon(type: AccountType): ImageVector = when (type) {
    AccountType.REGULAR -> Icons.Filled.AccountBalanceWallet
    AccountType.DEBT -> Icons.Filled.CreditCard
    AccountType.SAVINGS -> Icons.Filled.Savings
}

private fun typeLabel(type: AccountType, english: Boolean): String = when (type) {
    AccountType.REGULAR -> tr(english, "Обычный", "Regular")
    AccountType.DEBT -> tr(english, "Долговой", "Debt")
    AccountType.SAVINGS -> tr(english, "Накопительный", "Savings")
}

private fun amountTitle(target: String, english: Boolean): String = when (target) {
    "credit" -> tr(english, "Кредитный лимит", "Credit limit")
    "owed" -> tr(english, "Мне должны", "I am owed")
    "debt" -> tr(english, "Общий долг", "Total debt")
    "goal" -> tr(english, "Цель", "Goal")
    else -> tr(english, "Баланс счёта", "Account balance")
}

private fun currencyLabel(code: String, english: Boolean): String {
    val name = when (code) {
        "BYN" -> tr(english, "Белорусский рубль", "Belarusian rouble")
        "USD" -> tr(english, "Доллар США", "US dollar")
        "EUR" -> tr(english, "Евро", "Euro")
        "RUB" -> tr(english, "Российский рубль", "Russian rouble")
        "GEL" -> tr(english, "Лари", "Lari")
        else -> code
    }
    return "$name – ${CurrencyFormat.symbol(code)}"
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

@Composable
private fun DebtKeypad(
    english: Boolean,
    currency: String,
    expression: String,
    iOwe: Boolean,
    onExpression: (String) -> Unit,
    onDirection: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (iOwe) ExpenseRed else IncomeGreen
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        Text(
            if (iOwe) tr(english, "Я должен", "I owe") else tr(english, "Мне должны", "I am owed"),
            color = tint,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Text(
            "${CurrencyFormat.symbol(currency)} ${AmountExpression.display(expression)}",
            color = tint,
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DirectionButton(tr(english, "Я ДОЛЖЕН", "I OWE"), selected = iOwe, color = ExpenseRed, Modifier.weight(1f)) { onDirection(true) }
            DirectionButton(tr(english, "МНЕ ДОЛЖНЫ", "I AM OWED"), selected = !iOwe, color = IncomeGreen, Modifier.weight(1f)) { onDirection(false) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(280.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(3f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PadRow {
                    PadKey("÷") { onExpression(AmountExpression.onOperator(expression, '/')) }
                    PadKey("7") { onExpression(AmountExpression.onDigit(expression, '7')) }
                    PadKey("8") { onExpression(AmountExpression.onDigit(expression, '8')) }
                    PadKey("9") { onExpression(AmountExpression.onDigit(expression, '9')) }
                }
                PadRow {
                    PadKey("×") { onExpression(AmountExpression.onOperator(expression, '*')) }
                    PadKey("4") { onExpression(AmountExpression.onDigit(expression, '4')) }
                    PadKey("5") { onExpression(AmountExpression.onDigit(expression, '5')) }
                    PadKey("6") { onExpression(AmountExpression.onDigit(expression, '6')) }
                }
                PadRow {
                    PadKey("−") { onExpression(AmountExpression.onOperator(expression, '-')) }
                    PadKey("1") { onExpression(AmountExpression.onDigit(expression, '1')) }
                    PadKey("2") { onExpression(AmountExpression.onDigit(expression, '2')) }
                    PadKey("3") { onExpression(AmountExpression.onDigit(expression, '3')) }
                }
                PadRow {
                    PadKey("+") { onExpression(AmountExpression.onOperator(expression, '+')) }
                    PadKey("0") { onExpression(AmountExpression.onDigit(expression, '0')) }
                    PadKey(".") { onExpression(AmountExpression.onDot(expression)) }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onExpression(AmountExpression.backspace(expression)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = tr(english, "Стереть", "Backspace"))
                }
                Box(
                    Modifier
                        .weight(3f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GridBlue)
                        .clickable(onClick = onConfirm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", color = Color.White, fontSize = 28.sp)
                }
            }
        }
    }
}

@Composable
private fun DirectionButton(label: String, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) color else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.PadRow(
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.PadKey(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 22.sp)
    }
}
