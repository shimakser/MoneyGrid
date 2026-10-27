package by.shimakser.moneygrid.ui.screens.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.ui.common.Visuals

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        if (pickingType) {
            TypePicker(onPickType)
        } else {
            val seed = if (initial.id == null) {
                blankDraft(formType ?: AccountType.REGULAR, initial.sortOrder)
            } else {
                initial
            }
            AccountForm(seed = seed, onSave = onSave, onDelete = onDelete)
        }
    }
}

@Composable
private fun TypePicker(onPick: (AccountType) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Новый счёт", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp).align(Alignment.CenterHorizontally))
        TypeRow(Icons.Filled.AccountBalanceWallet, "Обычный", "Наличные, карта, ...", AccountType.REGULAR, onPick)
        TypeRow(Icons.Filled.CreditCard, "Долговой", "Кредит, ипотека, ...", AccountType.DEBT, onPick)
        TypeRow(Icons.Filled.Savings, "Накопительный", "Сбережения, цель, ...", AccountType.SAVINGS, onPick)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountForm(
    seed: AccountDraft,
    onSave: (AccountDraft) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(seed.name) }
    var currency by rememberSaveable { mutableStateOf(seed.currency) }
    var balance by rememberSaveable { mutableStateOf(seed.initialBalanceText) }
    var iconKey by rememberSaveable { mutableStateOf(seed.iconKey) }
    var colorHex by rememberSaveable { mutableStateOf(seed.colorHex) }
    var archived by rememberSaveable { mutableStateOf(seed.archived) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val balanceLabel = if (seed.type == AccountType.DEBT) "Начальный долг" else "Начальный остаток"

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (seed.id == null) "Новый счёт" else seed.name,
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Название") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Валюта", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CurrencyFormat.choices.forEach { code ->
                FilterChip(
                    selected = currency == code,
                    onClick = { if (seed.id == null) currency = code },
                    enabled = seed.id == null,
                    label = { Text(code) },
                )
            }
        }
        OutlinedTextField(
            value = balance,
            onValueChange = { balance = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
            label = { Text(balanceLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            supportingText = { Text("До операций. Текущий остаток считается по истории.") },
        )
        Text("Иконка", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Visuals.accountIcons.forEach { key ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (iconKey == key) Visuals.color(colorHex) else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { iconKey = key },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Visuals.icon(key), contentDescription = null, tint = Color.White)
                }
            }
        }
        Text("Цвет", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Visuals.palette.forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Visuals.color(hex))
                        .border(
                            width = if (colorHex == hex) 2.dp else 0.dp,
                            color = Color.White,
                            shape = CircleShape,
                        )
                        .clickable { colorHex = hex },
                )
            }
        }
        if (seed.id != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("В архиве", modifier = Modifier.weight(1f))
                Switch(checked = archived, onCheckedChange = { archived = it })
            }
        }
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = {
                if (name.isBlank()) {
                    error = "Введите название"
                    return@Button
                }
                onSave(
                    seed.copy(
                        name = name.trim(),
                        currency = currency,
                        initialBalanceText = balance,
                        iconKey = iconKey,
                        colorHex = colorHex,
                        archived = archived,
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Сохранить") }
        if (seed.id != null) {
            TextButton(onClick = { onDelete(seed.id) }, modifier = Modifier.fillMaxWidth()) {
                Text("Удалить счёт", color = MaterialTheme.colorScheme.error)
            }
        }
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
