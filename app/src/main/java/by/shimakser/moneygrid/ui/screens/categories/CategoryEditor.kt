package by.shimakser.moneygrid.ui.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.components.IconColorPicker
import by.shimakser.moneygrid.ui.entry.AmountExpression
import java.time.YearMonth

@Composable
fun CategoryEditor(
    category: CategoryEntity,
    children: List<CategoryEntity>,
    onBack: () -> Unit,
    onChange: (CategoryEntity) -> Unit,
    onAddChild: (String) -> Unit,
    onConvert: (Long) -> Unit,
    onMerge: (Long, Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var name by remember(category.id, category.name) { mutableStateOf(category.name) }
    var menuFor by remember { mutableStateOf<Long?>(null) }
    var mergeSource by remember { mutableStateOf<Long?>(null) }
    var adding by remember { mutableStateOf(false) }
    var pickingIcon by remember { mutableStateOf(false) }
    var pickingCurrency by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (name.isNotBlank() && name != category.name) onChange(category.copy(name = name.trim()))
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Text(tr(english, "Категория", "Category"), style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Text(tr(english, "Название", "Name"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.CenterEnd) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Visuals.color(category.colorHex))
                            .clickable { pickingIcon = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Visuals.icon(category.iconKey), contentDescription = null, tint = Color.White)
                    }
                }
                Text(
                    tr(english, "Настройки", "Settings"),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
                Row(
                    Modifier.fillMaxWidth().clickable { pickingCurrency = true }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(english, "Валюта категории", "Category currency"))
                        Text(
                            currencyLabel(category.currency),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(
                    tr(english, "Подкатегории", "Subcategories"),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                children.forEach { child ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Visuals.icon(child.iconKey), contentDescription = null, tint = Visuals.color(child.colorHex))
                        Text(
                            child.name,
                            modifier = Modifier.padding(start = 12.dp).weight(1f),
                            color = if (child.archived) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        Box {
                            IconButton(onClick = { menuFor = child.id }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = null)
                            }
                            DropdownMenu(expanded = menuFor == child.id, onDismissRequest = { menuFor = null }) {
                                DropdownMenuItem(
                                    text = { Text(tr(english, "Сделать категорией", "Convert to category")) },
                                    onClick = {
                                        menuFor = null
                                        onConvert(child.id)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr(english, "Объединить с подкатегорией", "Merge with subcategory")) },
                                    onClick = {
                                        menuFor = null
                                        mergeSource = child.id
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (child.archived) tr(english, "Вернуть", "Unarchive") else tr(english, "В архив", "Archive")) },
                                    onClick = {
                                        menuFor = null
                                        onChange(child.copy(archived = !child.archived))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr(english, "Удалить", "Delete"), color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menuFor = null
                                        onDelete(child.id)
                                    },
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = { adding = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(tr(english, "Добавить подкатегорию", "Add subcategory"), modifier = Modifier.padding(start = 8.dp))
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr(english, "Архивная категория", "Archive category"), modifier = Modifier.padding(start = 12.dp).weight(1f))
                    Switch(checked = category.archived, onCheckedChange = { onChange(category.copy(name = name.trim().ifBlank { category.name }, archived = it)) })
                }
                TextButton(onClick = { onDelete(category.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(tr(english, "Удалить категорию", "Delete category"), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
    if (adding) {
        by.shimakser.moneygrid.ui.components.NameDialog(
            tr(english, "Подкатегория", "Subcategory"),
            "",
            tr(english, "Добавить", "Add"),
            { adding = false },
        ) {
            onAddChild(it)
            adding = false
        }
    }
    if (pickingIcon) {
        Dialog(
            onDismissRequest = { pickingIcon = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            IconColorPicker(
                iconKey = category.iconKey,
                colorHex = category.colorHex,
                english = english,
                title = tr(english, "Значок категории", "Category icon"),
                onDismiss = { pickingIcon = false },
                onDone = { icon, color ->
                    onChange(
                        category.copy(
                            name = name.trim().ifBlank { category.name },
                            iconKey = icon,
                            colorHex = color,
                        ),
                    )
                    pickingIcon = false
                },
            )
        }
    }
    if (pickingCurrency) {
        AlertDialog(
            onDismissRequest = { pickingCurrency = false },
            title = { Text(tr(english, "Валюта категории", "Category currency")) },
            text = {
                Column {
                    CurrencyFormat.choices.forEach { code ->
                        Text(
                            currencyLabel(code),
                            modifier = Modifier.fillMaxWidth().clickable {
                                onChange(category.copy(name = name.trim().ifBlank { category.name }, currency = code))
                                pickingCurrency = false
                            }.padding(vertical = 10.dp),
                            color = if (code == category.currency) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingCurrency = false }) { Text("OK") } },
        )
    }
    val source = mergeSource
    if (source != null) {
        val others = children.filter { it.id != source && !it.archived }
        AlertDialog(
            onDismissRequest = { mergeSource = null },
            title = { Text(tr(english, "Объединить с", "Merge with")) },
            text = {
                Column {
                    if (others.isEmpty()) {
                        Text(tr(english, "Других подкатегорий нет.", "There is no other subcategory."))
                    }
                    others.forEach { other ->
                        Text(
                            other.name,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onMerge(source, other.id)
                                mergeSource = null
                            }.padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { mergeSource = null }) { Text(tr(english, "Закрыть", "Close")) } },
        )
    }
}

private fun currencyLabel(code: String): String = "${CurrencyFormat.symbol(code)}  $code"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBudgetSheet(
    category: CategoryEntity,
    spentText: String,
    month: YearMonth,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val budgets by ServiceLocator.repository.observeBudgets().collectAsState(initial = emptyList())
    val key = Period.key(month)
    val current = budgets.firstOrNull { it.categoryId == category.id && (it.periodYearMonth == null || it.periodYearMonth == key) }
    val budgeted = current?.let { CurrencyFormat.format(it.expectedAmountMinor, it.currency) } ?: CurrencyFormat.format(0, category.currency)
    var expression by remember { mutableStateOf("") }
    val color = Visuals.color(category.colorHex)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(color, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(category.name, color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text(UiDates.monthLabel(month), color = Color.White, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        tr(english, "потрачено $spentText", "spent $spentText"),
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Text(tr(english, "бюджет $budgeted", "budgeted $budgeted"), color = Color.White)
                }
            }
            Text(
                tr(english, "Бюджет на месяц", "Budget for the month"),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                "${CurrencyFormat.symbol(category.currency)} ${AmountExpression.display(expression)}",
                modifier = Modifier.fillMaxWidth(),
                color = color,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            BudgetKeys(
                onDigit = { expression = AmountExpression.onDigit(expression, it) },
                onDot = { expression = AmountExpression.onDot(expression) },
                onOperator = { expression = AmountExpression.onOperator(expression, it) },
                onBackspace = { expression = AmountExpression.backspace(expression) },
                onConfirm = {
                    val value = AmountExpression.evaluate(expression)
                    onSave(if (value == null) "0" else CurrencyFormat.plain(by.shimakser.moneygrid.data.model.Money.toMinor(value)))
                },
                confirm = color,
            )
        }
    }
}

@Composable
private fun BudgetKeys(
    onDigit: (Char) -> Unit,
    onDot: () -> Unit,
    onOperator: (Char) -> Unit,
    onBackspace: () -> Unit,
    onConfirm: () -> Unit,
    confirm: Color,
) {
    val rows = listOf(
        listOf("÷", "7", "8", "9"),
        listOf("×", "4", "5", "6"),
        listOf("−", "1", "2", "3"),
        listOf("+", "0", "."),
    )
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { index, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val action: () -> Unit = when (key) {
                        "." -> onDot
                        "÷" -> ({ onOperator('/') })
                        "×" -> ({ onOperator('*') })
                        "−" -> ({ onOperator('-') })
                        "+" -> ({ onOperator('+') })
                        else -> ({ onDigit(key[0]) })
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.surfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .clickable(onClick = action)
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(key, style = MaterialTheme.typography.titleLarge)
                    }
                }
                if (index == 0) KeyButton("⌫", Modifier.weight(1f), onBackspace)
                if (index == 3) {
                    Box(
                        Modifier
                            .weight(1f)
                            .background(confirm, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .clickable(onClick = onConfirm)
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("✓", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge)
    }
}
