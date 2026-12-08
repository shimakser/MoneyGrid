package by.shimakser.moneygrid.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickEntrySheet(
    request: EntryRequest,
    onDismiss: () -> Unit,
) {
    val viewModel: EntryViewModel = viewModel(
        key = request.key.toString(),
        factory = EntryViewModel.factory(request),
    )
    val state by viewModel.uiState.collectAsState()
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var showDate by remember { mutableStateOf(false) }
    var showDayPicker by remember { mutableStateOf(false) }
    var editingAmount by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val existingEntry = state.editingId != null && state.type != TransactionType.TRANSFER
    val review = existingEntry && !editingAmount

    ModalBottomSheet(
        onDismissRequest = {
            if (existingEntry && AmountExpression.evaluate(state.expression) != null) {
                viewModel.save(onDone = onDismiss)
            } else {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        if (!state.ready) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(tr(english, "Загрузка…", "Loading…"))
            }
            return@ModalBottomSheet
        }
        val confirmColor = confirmColor(state)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            SelectorRow(state, viewModel)
            SubcategoryRow(state, viewModel::setSubcategory)
            if (state.type != TransactionType.TRANSFER && categoryCurrenciesDiffer(state)) {
                DualAmount(state, english, viewModel)
            } else {
                Text(
                    text = typeLabel(state.type, english),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = amountLabel(state),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = review || showDate) {
                            if (showDate) showDate = false else editingAmount = true
                        },
                    textAlign = TextAlign.Center,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = when (state.type) {
                        TransactionType.EXPENSE -> ExpenseRed
                        TransactionType.INCOME -> IncomeGreen
                        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            if (state.type == TransactionType.TRANSFER && currenciesDiffer(state)) {
                OutlinedTextField(
                    value = state.secondaryText,
                    onValueChange = viewModel::setSecondary,
                    label = { Text(tr(english, "Сумма зачисления, ${toCurrency(state)}", "Amount received, ${toCurrency(state)}")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::setNote,
                placeholder = { Text(tr(english, "Заметки…", "Notes…")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            if (state.error != null) {
                Text(state.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
            }
            if (showDate) {
                DatePanel(
                    date = state.date,
                    english = english,
                    onYesterday = { viewModel.setDate(LocalDate.now().minusDays(1)) },
                    onToday = { viewModel.setDate(LocalDate.now()) },
                    onSelectDay = { showDayPicker = true },
                )
            } else {
                if (!review) {
                    Keypad(
                        currency = keypadCurrency(state),
                        onDigit = viewModel::onDigit,
                        onDot = viewModel::onDot,
                        onOperator = viewModel::onOperator,
                        onBackspace = viewModel::onBackspace,
                        onDate = { showDate = true },
                        onConfirm = { viewModel.save(onDone = onDismiss) },
                        confirmColor = confirmColor,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Text(
                    text = UiDates.entryDate(state.date, LocalDate.now(), english),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    textAlign = TextAlign.Center,
                    color = confirmColor,
                )
                if (review) {
                    EditActions(
                        english = english,
                        onDelete = { viewModel.delete(onDone = onDismiss) },
                        onDate = { showDate = true },
                        onDuplicate = { viewModel.duplicate(onDone = onDismiss) },
                    )
                } else if (state.editingId != null) {
                    TextButton(onClick = { viewModel.delete(onDone = onDismiss) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr(english, "Удалить операцию", "Delete operation"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showDayPicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = state.date.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showDayPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        viewModel.setDate(LocalDate.ofEpochDay(millis / 86_400_000L))
                    }
                    showDayPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDayPicker = false }) { Text(tr(english, "Отмена", "Cancel")) } },
        ) { DatePicker(state = dateState) }
    }
}

@Composable
private fun EditActions(
    english: Boolean,
    onDelete: () -> Unit,
    onDate: () -> Unit,
    onDuplicate: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        SheetAction(Icons.Filled.Delete, ExpenseRed, tr(english, "Удалить", "Delete"), onDelete)
        SheetAction(Icons.Outlined.CalendarMonth, MaterialTheme.colorScheme.onSurface, tr(english, "Дата", "Date"), onDate)
        SheetAction(Icons.Filled.ContentCopy, Color(0xFFB388FF), tr(english, "Дублировать", "Duplicate"), onDuplicate)
    }
}

@Composable
private fun SheetAction(icon: ImageVector, tint: Color, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(8.dp),
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint)
        }
        Text(label, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun DatePanel(
    date: LocalDate,
    english: Boolean,
    onYesterday: () -> Unit,
    onToday: () -> Unit,
    onSelectDay: () -> Unit,
) {
    val today = LocalDate.now()
    val yesterday = today.minusDays(1)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp)) {
        Text(
            tr(english, "Дата", "Date"),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onSelectDay)
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr(english, "Выбрать день", "Select day"), modifier = Modifier.padding(top = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChoice(
                Icons.Filled.DarkMode,
                tr(english, "Вчера", "Yesterday"),
                choiceDate(yesterday, english),
                date == yesterday,
                Modifier.weight(1f),
                onYesterday,
            )
            DayChoice(
                Icons.Filled.WbSunny,
                tr(english, "Сегодня", "Today"),
                choiceDate(today, english),
                date == today,
                Modifier.weight(1f),
                onToday,
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChoice(
                Icons.Filled.Sync,
                tr(english, "Повтор", "Recurrence"),
                tr(english, "Нет", "None"),
                false,
                Modifier.weight(1f),
                {},
            )
            DayChoice(
                Icons.Filled.Notifications,
                tr(english, "Напоминание", "Reminder"),
                tr(english, "Нет", "None"),
                false,
                Modifier.weight(1f),
                {},
            )
        }
    }
}

@Composable
private fun DayChoice(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color(0xFF3E4A6B) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

private fun choiceDate(date: LocalDate, english: Boolean): String {
    val pattern = if (english) "MMMM d" else "d MMMM"
    val locale = if (english) Locale.ENGLISH else Locale("ru")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

private enum class PickTarget { ACCOUNT, TO_ACCOUNT, CATEGORY }

@Composable
private fun TypeSwitch(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            TransactionType.EXPENSE to tr(english, "Расход", "Expense"),
            TransactionType.INCOME to tr(english, "Доход", "Income"),
            TransactionType.TRANSFER to tr(english, "Перевод", "Transfer"),
        ).forEach { (type, label) ->
            val active = selected == type
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(type) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun SelectorRow(state: EntryUiState, viewModel: EntryViewModel) {
    var picking by remember { mutableStateOf<PickTarget?>(null) }
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val account = state.accounts.firstOrNull { it.id == state.accountId }
    val category = state.categories.firstOrNull { it.id == state.categoryId }
    val toAccount = state.accounts.firstOrNull { it.id == state.toAccountId }
    val categoryOnLeft = state.type == TransactionType.INCOME
    val accountChip = Triple(
        tr(english, if (categoryOnLeft) "На счёт" else "Со счёта", if (categoryOnLeft) "To account" else "From account"),
        account?.name ?: tr(english, "Счёт", "Account"),
        PickTarget.ACCOUNT,
    )
    val categoryChip = Triple(
        tr(english, if (categoryOnLeft) "Из категории" else "На категорию", if (categoryOnLeft) "From category" else "To category"),
        category?.name ?: tr(english, "Категория", "Category"),
        PickTarget.CATEGORY,
    )
    val left = if (categoryOnLeft) categoryChip else accountChip
    val right = when {
        state.type == TransactionType.TRANSFER -> Triple(
            tr(english, "На счёт", "To account"),
            toAccount?.name ?: tr(english, "Счёт", "Account"),
            PickTarget.TO_ACCOUNT,
        )
        categoryOnLeft -> accountChip
        else -> categoryChip
    }
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(left, right).forEach { (caption, title, target) ->
            val color = when (target) {
                PickTarget.ACCOUNT -> account?.let { Visuals.color(it.colorHex) }
                PickTarget.TO_ACCOUNT -> toAccount?.let { Visuals.color(it.colorHex) }
                PickTarget.CATEGORY -> category?.let { Visuals.color(it.colorHex) }
            } ?: MaterialTheme.colorScheme.surfaceVariant
            SelectorChip(caption, title, color, Modifier.weight(1f)) { picking = target }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        listOf(left, right).forEach { (_, _, target) ->
            val key = when (target) {
                PickTarget.ACCOUNT -> account?.iconKey ?: "wallet"
                PickTarget.TO_ACCOUNT -> toAccount?.iconKey ?: "card"
                PickTarget.CATEGORY -> category?.iconKey ?: "tag"
            }
            val color = when (target) {
                PickTarget.ACCOUNT -> account?.let { Visuals.color(it.colorHex) }
                PickTarget.TO_ACCOUNT -> toAccount?.let { Visuals.color(it.colorHex) }
                PickTarget.CATEGORY -> category?.let { Visuals.color(it.colorHex) }
            } ?: MaterialTheme.colorScheme.primary
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Bubble(key, color) { picking = target }
            }
        }
    }
    }
    if (picking != null) {
        PickerDialog(
            target = picking!!,
            accounts = state.accounts,
            categories = parentCategories(state),
            onDismiss = { picking = null },
            onAccount = {
                if (picking == PickTarget.TO_ACCOUNT) viewModel.setToAccount(it) else viewModel.setAccount(it)
                picking = null
            },
            onCategory = {
                viewModel.setCategory(it)
                picking = null
            },
        )
    }
}

@Composable
private fun Bubble(iconKey: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Visuals.icon(iconKey), contentDescription = null, tint = tint)
    }
}

@Composable
private fun SelectorChip(caption: String, title: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(caption, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SubcategoryRow(state: EntryUiState, onSelect: (Long?) -> Unit) {
    val children = state.categories.filter { it.parentId == state.categoryId && (!it.archived || it.id == state.subcategoryId) }
    if (state.type == TransactionType.TRANSFER || children.isEmpty()) return
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
    ) {
        children.forEach { child ->
            val selected = state.subcategoryId == child.id
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Visuals.color(child.colorHex) else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(child.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(child.name, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun Keypad(
    currency: String,
    onDigit: (Char) -> Unit,
    onDot: () -> Unit,
    onOperator: (Char) -> Unit,
    onBackspace: () -> Unit,
    onDate: () -> Unit,
    onConfirm: () -> Unit,
    confirmColor: Color,
    modifier: Modifier = Modifier,
) {
    val symbol = by.shimakser.moneygrid.data.model.CurrencyFormat.symbol(currency)
    Row(
        modifier.height(280.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.weight(3f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyRow {
                Key("÷") { onOperator('/') }
                Key("7") { onDigit('7') }
                Key("8") { onDigit('8') }
                Key("9") { onDigit('9') }
            }
            KeyRow {
                Key("×") { onOperator('*') }
                Key("4") { onDigit('4') }
                Key("5") { onDigit('5') }
                Key("6") { onDigit('6') }
            }
            KeyRow {
                Key("−") { onOperator('-') }
                Key("1") { onDigit('1') }
                Key("2") { onDigit('2') }
                Key("3") { onDigit('3') }
            }
            KeyRow {
                Key("+") { onOperator('+') }
                Key(symbol) {}
                Key("0") { onDigit('0') }
                Key(".") { onDot() }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyIcon(Modifier.weight(1f), backspace = true, onClick = onBackspace)
            KeyIcon(Modifier.weight(1f), backspace = false, onClick = onDate)
            Box(
                modifier = Modifier
                    .weight(2f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(confirmColor)
                    .clickable(onClick = onConfirm),
                contentAlignment = Alignment.Center,
            ) {
                Text("✓", fontSize = 28.sp, color = Color.White)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.KeyRow(
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Key(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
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

@Composable
private fun KeyIcon(modifier: Modifier, backspace: Boolean, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (backspace) {
            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
        } else {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = "Date")
        }
    }
}

@Composable
private fun PickerDialog(
    target: PickTarget,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onAccount: (Long) -> Unit,
    onCategory: (Long) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (target == PickTarget.CATEGORY) tr(english, "Категория", "Category") else tr(english, "Счёт", "Account")) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (target == PickTarget.CATEGORY) {
                    categories.forEach { category -> PickLine(category.name) { onCategory(category.id) } }
                } else {
                    accounts.forEach { account -> PickLine(account.name) { onAccount(account.id) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Закрыть", "Close")) } },
    )
}

@Composable
private fun PickLine(title: String, onClick: () -> Unit) {
    Text(
        text = title,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        style = MaterialTheme.typography.titleMedium,
    )
}

private fun parentCategories(state: EntryUiState): List<CategoryEntity> {
    val kind = if (state.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    return state.categories.filter {
        it.parentId == null && it.type == kind && (!it.archived || it.id == state.categoryId)
    }
}

@Composable
private fun DualAmount(state: EntryUiState, english: Boolean, viewModel: EntryViewModel) {
    val category = state.categories.firstOrNull { it.id == state.categoryId }
    val account = state.accounts.firstOrNull { it.id == state.accountId }
    val income = state.type == TransactionType.INCOME
    val leftLabel = tr(english, if (income) "Доход" else "Расход", if (income) "Income" else "Expense")
    val rightLabel = tr(english, if (income) "Зачисление" else "Списание", if (income) "Deposit" else "Withdrawal")
    val tint = if (income) IncomeGreen else ExpenseRed
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AmountCard(
            leftLabel,
            "${CurrencyFormat.symbol(category?.currency ?: "BYN")} ${AmountExpression.display(state.expression)}",
            tint,
            selected = !state.focusSecondary,
            modifier = Modifier.weight(1f),
            onClick = viewModel::focusPrimary,
        )
        AmountCard(
            rightLabel,
            "${CurrencyFormat.symbol(account?.currency ?: "BYN")} ${state.secondaryText.ifBlank { "0" }}",
            tint,
            selected = state.focusSecondary,
            modifier = Modifier.weight(1f),
            onClick = viewModel::focusSecondaryField,
        )
    }
}

@Composable
private fun AmountCard(
    label: String,
    value: String,
    tint: Color,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) tint.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Text(value, color = tint, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleLarge)
    }
}

private fun categoryCurrenciesDiffer(state: EntryUiState): Boolean {
    if (state.type == TransactionType.TRANSFER) return false
    val account = state.accounts.firstOrNull { it.id == state.accountId }?.currency ?: return false
    val category = state.categories.firstOrNull { it.id == state.categoryId }?.currency ?: return false
    return account != category
}

private fun keypadCurrency(state: EntryUiState): String {
    val account = state.accounts.firstOrNull { it.id == state.accountId }?.currency ?: "BYN"
    val category = state.categories.firstOrNull { it.id == state.categoryId }?.currency ?: account
    return if (categoryCurrenciesDiffer(state) && !state.focusSecondary) category else account
}

private fun typeLabel(type: TransactionType, english: Boolean): String = when (type) {
    TransactionType.EXPENSE -> tr(english, "Расход", "Expense")
    TransactionType.INCOME -> tr(english, "Доход", "Income")
    TransactionType.TRANSFER -> tr(english, "Перевод", "Transfer")
}

private fun amountLabel(state: EntryUiState): String {
    val symbol = by.shimakser.moneygrid.data.model.CurrencyFormat.symbol(
        state.accounts.firstOrNull { it.id == state.accountId }?.currency ?: "BYN",
    )
    return "$symbol ${AmountExpression.display(state.expression)}"
}

private fun currenciesDiffer(state: EntryUiState): Boolean {
    val from = state.accounts.firstOrNull { it.id == state.accountId }?.currency
    val to = state.accounts.firstOrNull { it.id == state.toAccountId }?.currency
    return from != null && to != null && from != to
}

private fun toCurrency(state: EntryUiState): String =
    state.accounts.firstOrNull { it.id == state.toAccountId }?.currency ?: ""

private fun confirmColor(state: EntryUiState): Color {
    val category = state.categories.firstOrNull { it.id == state.categoryId }
    val account = state.accounts.firstOrNull { it.id == state.accountId }
    val hex = when (state.type) {
        TransactionType.TRANSFER -> account?.colorHex
        else -> category?.colorHex ?: account?.colorHex
    }
    return hex?.let(Visuals::color) ?: ExpenseRed
}
