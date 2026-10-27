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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import java.time.LocalDate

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
    var showDate by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        if (!state.ready) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("Загрузка…")
            }
            return@ModalBottomSheet
        }
        val english = ServiceLocator.settings.settings.collectAsState().value.english
        val confirmColor = confirmColor(state)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            SelectorRow(state, viewModel)
            SubcategoryRow(state, viewModel::setSubcategory)
            Text(
                text = typeLabel(state.type),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = amountLabel(state),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 36.sp,
                fontWeight = FontWeight.SemiBold,
                color = when (state.type) {
                    TransactionType.EXPENSE -> ExpenseRed
                    TransactionType.INCOME -> IncomeGreen
                    TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (state.type == TransactionType.TRANSFER && currenciesDiffer(state)) {
                OutlinedTextField(
                    value = state.secondaryText,
                    onValueChange = viewModel::setSecondary,
                    label = { Text("Сумма зачисления, ${toCurrency(state)}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::setNote,
                placeholder = { Text("Заметки…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            if (state.error != null) {
                Text(state.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
            }
            Keypad(
                currency = state.accounts.firstOrNull { it.id == state.accountId }?.currency ?: "BYN",
                onDigit = viewModel::onDigit,
                onDot = viewModel::onDot,
                onOperator = viewModel::onOperator,
                onBackspace = viewModel::onBackspace,
                onDate = { showDate = true },
                onConfirm = { viewModel.save(onDone = onDismiss) },
                confirmColor = confirmColor,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = UiDates.entryDate(state.date, LocalDate.now(), english),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                textAlign = TextAlign.Center,
                color = confirmColor,
            )
            if (state.editingId != null) {
                TextButton(onClick = { viewModel.delete(onDone = onDismiss) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Удалить операцию", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showDate) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = state.date.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        viewModel.setDate(LocalDate.ofEpochDay(millis / 86_400_000L))
                    }
                    showDate = false
                }) { Text("Ок") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Отмена") } },
        ) { DatePicker(state = dateState) }
    }
}

private enum class PickTarget { ACCOUNT, TO_ACCOUNT, CATEGORY }

@Composable
private fun TypeSwitch(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            TransactionType.EXPENSE to "Расход",
            TransactionType.INCOME to "Доход",
            TransactionType.TRANSFER to "Перевод",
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
    val account = state.accounts.firstOrNull { it.id == state.accountId }
    val category = state.categories.firstOrNull { it.id == state.categoryId }
    val toAccount = state.accounts.firstOrNull { it.id == state.toAccountId }
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectorChip(
            caption = "Со счёта",
            title = account?.name ?: "Счёт",
            color = account?.let { Visuals.color(it.colorHex) } ?: MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.weight(1f),
            onClick = { picking = PickTarget.ACCOUNT },
        )
        if (state.type == TransactionType.TRANSFER) {
            SelectorChip(
                caption = "На счёт",
                title = toAccount?.name ?: "Счёт",
                color = toAccount?.let { Visuals.color(it.colorHex) } ?: MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f),
                onClick = { picking = PickTarget.TO_ACCOUNT },
            )
        } else {
            SelectorChip(
                caption = "На категорию",
                title = category?.name ?: "Категория",
                color = category?.let { Visuals.color(it.colorHex) } ?: MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f),
                onClick = { picking = PickTarget.CATEGORY },
            )
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Bubble(account?.iconKey ?: "wallet", account?.let { Visuals.color(it.colorHex) } ?: MaterialTheme.colorScheme.primary) {
                picking = PickTarget.ACCOUNT
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val rightKey = if (state.type == TransactionType.TRANSFER) toAccount?.iconKey ?: "card" else category?.iconKey ?: "tag"
            val rightColor = if (state.type == TransactionType.TRANSFER) {
                toAccount?.let { Visuals.color(it.colorHex) }
            } else {
                category?.let { Visuals.color(it.colorHex) }
            } ?: MaterialTheme.colorScheme.primary
            Bubble(rightKey, rightColor) {
                picking = if (state.type == TransactionType.TRANSFER) PickTarget.TO_ACCOUNT else PickTarget.CATEGORY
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
    val children = state.categories.filter { it.parentId == state.categoryId }
    if (state.type == TransactionType.TRANSFER || children.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Стереть")
        } else {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = "Дата")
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
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (target == PickTarget.CATEGORY) "Категория" else "Счёт") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (target == PickTarget.CATEGORY) {
                    categories.forEach { category -> PickLine(category.name) { onCategory(category.id) } }
                } else {
                    accounts.forEach { account -> PickLine(account.name) { onAccount(account.id) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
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
    return state.categories.filter { it.parentId == null && it.type == kind }
}

private fun typeLabel(type: TransactionType): String = when (type) {
    TransactionType.EXPENSE -> "Расход"
    TransactionType.INCOME -> "Доход"
    TransactionType.TRANSFER -> "Перевод"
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
