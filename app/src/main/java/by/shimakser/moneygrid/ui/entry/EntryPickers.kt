package by.shimakser.moneygrid.ui.entry

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Ledger
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import java.time.YearMonth
import kotlin.math.roundToInt

private val PickerOrange = Color(0xFFE8A23C)

@Composable
fun AccountSourcePicker(
    title: String,
    selectedId: Long?,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val settings by ServiceLocator.settings.settings.collectAsState()
    val balances by ServiceLocator.repository.observeAccountsWithBalance().collectAsState(initial = emptyList())
    val rates by ServiceLocator.repository.observeRates().collectAsState(initial = emptyList())
    val visible = balances.filter { !it.account.archived || it.account.id == selectedId }
    val selected = visible.firstOrNull { it.account.id == selectedId }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                if (selected != null) {
                    val card = Visuals.color(selected.account.colorHex)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                            .background(card)
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Visuals.icon(selected.account.iconKey), contentDescription = null, tint = Color.White)
                            }
                            Text(
                                selected.account.name,
                                modifier = Modifier.padding(start = 12.dp).weight(1f),
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White)
                        }
                        Text(
                            tr(english, "Баланс счёта", "Account balance"),
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            CurrencyFormat.format(selected.balanceMinor, selected.account.currency),
                            modifier = Modifier.fillMaxWidth(),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        title,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary)
                Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                    AccountGroup(
                        title = tr(english, "Счета", "Accounts"),
                        items = visible.filter { it.account.type == AccountType.REGULAR },
                        base = settings.baseCurrency,
                        rates = rates,
                        onPick = onPick,
                    )
                    AccountGroup(
                        title = tr(english, "Сбережения", "Savings"),
                        items = visible.filter { it.account.type == AccountType.SAVINGS },
                        base = settings.baseCurrency,
                        rates = rates,
                        onPick = onPick,
                    )
                    AccountGroup(
                        title = tr(english, "Долги", "Debts"),
                        items = visible.filter { it.account.type == AccountType.DEBT },
                        base = settings.baseCurrency,
                        rates = rates,
                        onPick = onPick,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountGroup(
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
        val savingsGoal = item.account.type == AccountType.SAVINGS && goal > 0L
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
            if (savingsGoal) {
                val percent = (item.balanceMinor.coerceAtLeast(0L).toDouble() / goal * 100.0).roundToInt()
                PickerGoalRing(percent)
            }
        }
    }
}

@Composable
internal fun PickerGoalRing(percent: Int) {
    val reached = percent > 0
    val color = if (reached) PickerOrange else ExpenseRed
    val track = if (reached) MaterialTheme.colorScheme.outline else color.copy(alpha = 0.85f)
    val sweep = (percent.coerceAtLeast(0).toFloat() / 100f).coerceIn(0f, 1f) * 360f
    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
            val topLeft = Offset(inset, inset)
            drawArc(track, -90f, 360f, false, topLeft, arcSize, style = stroke)
            if (sweep > 0f) drawArc(color, -90f, sweep, false, topLeft, arcSize, style = stroke)
        }
        Text(
            percent.toString(),
            color = color,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (percent >= 100) 11.sp else 13.sp,
        )
    }
}

@Composable
fun CategoryTargetPicker(
    type: TransactionType,
    selectedId: Long?,
    month: YearMonth,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val settings by ServiceLocator.settings.settings.collectAsState()
    val categories by ServiceLocator.repository.observeCategories().collectAsState(initial = emptyList())
    val txs by ServiceLocator.repository.observeTransactions().collectAsState(initial = emptyList())
    val rates by ServiceLocator.repository.observeRates().collectAsState(initial = emptyList())
    val kind = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val txType = if (type == TransactionType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
    val totals = Ledger.totalsByCategory(txs, categories, month, txType, rates, settings.monthStartDay)
    val parents = categories.filter { it.parentId == null && it.type == kind && (!it.archived || it.id == selectedId) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = tr(english, "Закрыть", "Close"))
                    }
                    Text(
                        if (kind == CategoryType.INCOME) tr(english, "Доход", "Income") else tr(english, "Расход", "Expense"),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.size(48.dp))
                }
                Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                    parents.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                            row.forEach { category ->
                                val amount = Rates.fromBase(totals[category.id] ?: 0L, settings.baseCurrency, rates)
                                Column(
                                    Modifier.weight(1f).clickable { onPick(category.id) }.padding(horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        category.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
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
                }
            }
        }
    }
}
