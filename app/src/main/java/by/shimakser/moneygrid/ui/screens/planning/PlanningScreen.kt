package by.shimakser.moneygrid.ui.screens.planning

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import by.shimakser.moneygrid.data.local.entity.GoalEntity
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.GoalForecast
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.IncomeGreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.Locale

data class AccountChoice(
    val id: Long,
    val name: String,
    val balanceText: String,
    val currency: String,
)

data class GoalAccountChip(
    val name: String,
    val balance: String,
)

data class ForecastLineUi(
    val contribution: String,
    val months: String,
    val years: String,
    val date: String,
)

data class GoalEditorSeed(
    val id: Long?,
    val name: String,
    val targetText: String,
    val currency: String,
    val contributionsText: String,
    val accountIds: List<Long>,
)

data class GoalCardUi(
    val id: Long,
    val name: String,
    val percentText: String,
    val progress: Float,
    val gatheredText: String,
    val targetText: String,
    val leftText: String,
    val accounts: List<GoalAccountChip>,
    val forecast: List<ForecastLineUi>,
    val seed: GoalEditorSeed,
)

data class PlanningUiState(
    val goals: List<GoalCardUi> = emptyList(),
    val choices: List<AccountChoice> = emptyList(),
    val english: Boolean = false,
)

class PlanningViewModel : ViewModel() {
    private val repository = ServiceLocator.repository

    val uiState = combine(
        repository.observeGoals(),
        repository.observeGoalLinks(),
        repository.observeAccountsWithBalance(),
        repository.observeRates(),
        ServiceLocator.settings.settings,
    ) { goals, links, accounts, rates, settings ->
        val choices = accounts.filter { !it.account.archived }.map { item ->
            AccountChoice(
                id = item.account.id,
                name = item.account.name,
                balanceText = CurrencyFormat.format(item.balanceMinor, item.account.currency),
                currency = item.account.currency,
            )
        }
        PlanningUiState(
            english = settings.english,
            choices = choices,
            goals = goals.map { goal ->
                goalCard(goal, links.map { it.goalId to it.accountId }, accounts, rates)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanningUiState())

    fun save(seed: GoalEditorSeed) {
        val target = Money.toMinorOrNull(seed.targetText) ?: return
        if (target <= 0L || seed.accountIds.isEmpty()) return
        val contributions = GoalForecast.parseContributions(seed.contributionsText)
            .ifEmpty { GoalForecast.parseContributions(GoalForecast.formatContributions(GoalEntity.DEFAULT_CONTRIBUTIONS)) }
        val names = uiState.value.choices.filter { it.id in seed.accountIds }.joinToString(" + ") { it.name }
        viewModelScope.launch {
            repository.saveGoal(
                existingId = seed.id,
                name = seed.name.trim().ifBlank { names.ifBlank { "Цель" } },
                targetMinor = target,
                currency = seed.currency,
                contributions = contributions.joinToString(","),
                accountIds = seed.accountIds,
            )
        }
    }

    fun delete(id: Long) {
        val goal = uiState.value.goals.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            repository.deleteGoal(
                GoalEntity(
                    id = goal.id,
                    name = goal.name,
                    targetMinor = 0L,
                    currency = goal.seed.currency,
                ),
            )
        }
    }
}

private fun goalCard(
    goal: GoalEntity,
    links: List<Pair<Long, Long>>,
    accounts: List<AccountWithBalance>,
    rates: List<by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity>,
): GoalCardUi {
    val ids = links.filter { it.first == goal.id }.map { it.second }
    val linked = ids.mapNotNull { id -> accounts.firstOrNull { it.account.id == id } }
    val gathered = linked.sumOf { Rates.convert(it.balanceMinor, it.account.currency, goal.currency, rates) }
    val left = (goal.targetMinor - gathered).coerceAtLeast(0L)
    val progress = if (goal.targetMinor <= 0L) 0f else (gathered.toFloat() / goal.targetMinor).coerceIn(0f, 1f)
    val percent = if (goal.targetMinor <= 0L) 0.0 else gathered * 100.0 / goal.targetMinor
    val forecast = GoalForecast.rowsFromStored(left, goal.contributions, YearMonth.now())
    return GoalCardUi(
        id = goal.id,
        name = goal.name,
        percentText = percentLabel(percent),
        progress = progress,
        gatheredText = CurrencyFormat.format(gathered, goal.currency),
        targetText = CurrencyFormat.format(goal.targetMinor, goal.currency),
        leftText = CurrencyFormat.format(left, goal.currency),
        accounts = linked.map {
            GoalAccountChip(it.account.name, CurrencyFormat.format(it.balanceMinor, it.account.currency))
        },
        forecast = forecast.map { row ->
            ForecastLineUi(
                contribution = CurrencyFormat.format(row.contributionMinor, goal.currency),
                months = GoalForecast.number(row.months, 2),
                years = GoalForecast.number(row.years, 3),
                date = GoalForecast.dateLabel(row.date),
            )
        },
        seed = GoalEditorSeed(
            id = goal.id,
            name = goal.name,
            targetText = CurrencyFormat.plain(goal.targetMinor),
            currency = goal.currency,
            contributionsText = GoalForecast.formatContributions(goal.contributions),
            accountIds = ids,
        ),
    )
}

private fun percentLabel(value: Double): String {
    val text = String.format(Locale.US, "%.1f", value).trimEnd('0').trimEnd('.')
    return "$text%"
}

@Composable
fun PlanningScreen(
    month: YearMonth,
    createToken: Int,
    modifier: Modifier = Modifier,
    viewModel: PlanningViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var editor by remember { mutableStateOf<GoalEditorSeed?>(null) }
    var pendingDelete by remember { mutableStateOf<Long?>(null) }
    var seenToken by remember { mutableIntStateOf(createToken) }
    LaunchedEffect(createToken) {
        if (createToken != seenToken) {
            seenToken = createToken
            editor = blankGoal(state.choices)
        }
    }
    val english = state.english
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (state.goals.isEmpty()) {
            Text(
                tr(english, "Целей пока нет. Нажмите + сверху.", "No goals yet. Use + above."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.goals.forEach { goal ->
            GoalCard(goal, english, onClick = { editor = goal.seed })
        }
    }
    val seed = editor
    if (seed != null) {
        GoalEditor(
            english = english,
            seed = seed,
            choices = state.choices,
            onDismiss = { editor = null },
            onSave = {
                viewModel.save(it)
                editor = null
            },
            onDelete = { pendingDelete = seed.id },
        )
    }
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(tr(english, "Удалить цель?", "Delete goal?")) },
            text = { Text(tr(english, "Счета останутся.", "The accounts stay.")) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(pendingDelete!!)
                    pendingDelete = null
                    editor = null
                }) { Text(tr(english, "Удалить", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(tr(english, "Отмена", "Cancel")) }
            },
        )
    }
    if (month.year < 0) Text("")
}

private fun blankGoal(choices: List<AccountChoice>) = GoalEditorSeed(
    id = null,
    name = "",
    targetText = "",
    currency = choices.firstOrNull { it.currency == "USD" }?.currency ?: choices.firstOrNull()?.currency ?: "USD",
    contributionsText = GoalForecast.formatContributions(GoalEntity.DEFAULT_CONTRIBUTIONS),
    accountIds = emptyList(),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCard(goal: GoalCardUi, english: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(goal.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(goal.percentText, color = IncomeGreen, fontWeight = FontWeight.SemiBold)
            }
            LinearProgressIndicator(
                progress = { goal.progress },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                color = IncomeGreen,
                trackColor = MaterialTheme.colorScheme.surface,
            )
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Metric(tr(english, "Собрано", "Saved"), goal.gatheredText, Modifier.weight(1f))
                Metric(tr(english, "Цель", "Goal"), goal.targetText, Modifier.weight(1f))
                Metric(tr(english, "Осталось", "Left"), goal.leftText, Modifier.weight(1f))
            }
            if (goal.accounts.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    goal.accounts.forEach { account ->
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(account.name, style = MaterialTheme.typography.labelMedium)
                            Text(account.balance, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            ForecastTable(goal.forecast, english)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun ForecastTable(rows: List<ForecastLineUi>, english: Boolean) {
    if (rows.isEmpty()) return
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
    ) {
        Text(
            tr(english, "При ежемесячном вкладе", "Monthly contribution"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            HeaderCell(tr(english, "Вклад", "Put"), Modifier.weight(1.3f))
            HeaderCell(tr(english, "Мес.", "Mo."), Modifier.weight(0.8f))
            HeaderCell(tr(english, "Лет", "Yrs"), Modifier.weight(0.8f))
            HeaderCell(tr(english, "Дата", "Date"), Modifier.weight(1.1f))
        }
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text(row.contribution, modifier = Modifier.weight(1.3f), style = MaterialTheme.typography.bodySmall)
                Text(row.months, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall)
                Text(row.years, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall)
                Text(row.date, modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalEditor(
    english: Boolean,
    seed: GoalEditorSeed,
    choices: List<AccountChoice>,
    onDismiss: () -> Unit,
    onSave: (GoalEditorSeed) -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember(seed.id) { mutableStateOf(seed.name) }
    var target by remember(seed.id) { mutableStateOf(seed.targetText) }
    var currency by remember(seed.id) { mutableStateOf(seed.currency) }
    var contributions by remember(seed.id) { mutableStateOf(seed.contributionsText) }
    var selected by remember(seed.id) { mutableStateOf(seed.accountIds.toSet()) }
    var error by remember { mutableStateOf(false) }
    var pickingCurrency by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf(false) }
    var targetDraft by remember(seed.id) { mutableStateOf(seed.targetText) }
    fun commit() {
        val next = seed.copy(
            name = name,
            targetText = target,
            currency = currency,
            contributionsText = contributions,
            accountIds = selected.toList(),
        )
        val amount = Money.toMinorOrNull(target)
        if (amount == null || amount <= 0L || selected.isEmpty()) {
            error = true
        } else {
            onSave(next)
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = tr(english, "Закрыть", "Close")) }
                Text(
                    tr(english, "Цель", "Goal"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                Button(onClick = { commit() }, shape = RoundedCornerShape(50)) {
                    Text(tr(english, "Готово", "Done"))
                }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr(english, "Название", "Name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                SectionLabel(tr(english, "Цель", "Goal"))
                EditorRow(Icons.Filled.Flag, tr(english, "Сумма цели", "Target"), target.ifBlank { "0" }) {
                    targetDraft = target
                    editingTarget = true
                }
                EditorRow(Icons.Filled.Savings, tr(english, "Валюта", "Currency"), currency) { pickingCurrency = true }
                SectionLabel(tr(english, "Счета", "Accounts"))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    choices.forEach { choice ->
                        val on = choice.id in selected
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    selected = if (on) selected - choice.id else selected + choice.id
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(choice.name, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                            Text(choice.balanceText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                SectionLabel(tr(english, "Прогноз", "Forecast"))
                OutlinedTextField(
                    contributions,
                    { contributions = it },
                    label = { Text(tr(english, "Вклады через запятую", "Contributions, comma separated")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error) {
                    Text(
                        tr(english, "Нужны сумма и хотя бы один счёт.", "Enter a target and pick an account."),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (seed.id != null) {
                    Row(Modifier.padding(top = 16.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDelete) {
                            Text(tr(english, "Удалить", "Delete"), color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = onDismiss) { Text(tr(english, "Отмена", "Cancel")) }
                    }
                }
            }
        }
    }
    if (pickingCurrency) {
        AlertDialog(
            onDismissRequest = { pickingCurrency = false },
            title = { Text(tr(english, "Валюта", "Currency")) },
            text = {
                Column {
                    CurrencyFormat.choices.forEach { code ->
                        TextButton(onClick = {
                            currency = code
                            pickingCurrency = false
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(code, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickingCurrency = false }) { Text(tr(english, "Отмена", "Cancel")) } },
        )
    }
    if (editingTarget) {
        AlertDialog(
            onDismissRequest = { editingTarget = false },
            title = { Text(tr(english, "Сумма цели", "Target")) },
            text = {
                OutlinedTextField(targetDraft, { targetDraft = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    target = targetDraft
                    editingTarget = false
                }) { Text(tr(english, "Готово", "Done")) }
            },
            dismissButton = { TextButton(onClick = { editingTarget = false }) { Text(tr(english, "Отмена", "Cancel")) } },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun EditorRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value.isNotBlank()) {
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    HorizontalDivider()
}
