package by.shimakser.moneygrid.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import by.shimakser.moneygrid.data.backup.DataTools
import by.shimakser.moneygrid.data.model.CurrencyCatalog
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.MoneyFormatStyle
import by.shimakser.moneygrid.data.settings.AppLanguage
import by.shimakser.moneygrid.data.settings.AppSettings
import by.shimakser.moneygrid.data.settings.AppTheme
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.reminder.ReminderScheduler
import by.shimakser.moneygrid.ui.common.UiDates
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.components.CurrencyPickerPage
import by.shimakser.moneygrid.ui.components.CurrencyPickerScreen
import by.shimakser.moneygrid.ui.navigation.TopLevelDestination
import by.shimakser.moneygrid.ui.theme.GridBlue
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun AppDrawer(
    onSettings: () -> Unit,
    onData: () -> Unit,
    onAbout: () -> Unit,
) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    ModalDrawerSheet(
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(44.dp).clip(CircleShape).background(
                    Brush.linearGradient(listOf(Color(0xFF7C86FF), Color(0xFFE5486D))),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Text("M", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text("MoneyGrid", modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleLarge)
        }
        HorizontalDivider()
        DrawerRow(Icons.Filled.Settings, tr(english, "Настройки", "Settings"), onSettings)
        DrawerRow(Icons.Filled.Storage, tr(english, "Данные", "Data"), onData)
        DrawerRow(Icons.Filled.Info, tr(english, "О программе", "About"), onAbout)
    }
}

@Composable
private fun DrawerRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, modifier = Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val settings by ServiceLocator.settings.settings.collectAsState()
    val english = settings.english
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }
    var pinMode by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            ServiceLocator.settings.update { it.copy(notificationsEnabled = true) }
            ReminderScheduler.apply(context, ServiceLocator.settings.current)
        }
    }
    if (dialog == "currency") {
        CurrencyPickerScreen(
            english = english,
            selected = settings.baseCurrency,
            title = tr(english, "Валюта по умолчанию", "Default currency"),
            initialPage = if (CurrencyCatalog.isMain(settings.baseCurrency)) CurrencyPickerPage.MAIN else CurrencyPickerPage.OTHER,
            onClose = { dialog = null },
            onPick = { code ->
                ServiceLocator.settings.update { it.copy(baseCurrency = code) }
                dialog = null
            },
        )
        return
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenBar(tr(english, "Настройки", "Settings"), onBack)
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SettingRow(Icons.Filled.Language, tr(english, "Язык", "Language"), if (english) "English" else "Русский") {
                dialog = "language"
            }
            SettingRow(
                Icons.Filled.Palette,
                tr(english, "Тема", "Theme"),
                when (settings.theme) {
                    AppTheme.DARK -> tr(english, "Тёмная", "Dark")
                    AppTheme.LIGHT -> tr(english, "Светлая", "Light")
                    AppTheme.SYSTEM -> tr(english, "Как в системе", "System")
                },
            ) { dialog = "theme" }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SettingRow(
                Icons.Filled.Home,
                tr(english, "Начальный экран", "Start screen"),
                TopLevelDestination.fromRoute(settings.startScreen).title(english),
            ) { dialog = "start" }
            ToggleRow(
                Icons.Filled.Speed,
                tr(english, "Бюджет", "Budget"),
                null,
                settings.budgetEnabled,
            ) { enabled -> ServiceLocator.settings.update { it.copy(budgetEnabled = enabled) } }
            ToggleRow(
                Icons.Filled.EditCalendar,
                tr(english, "Цели", "Goals"),
                null,
                settings.planningEnabled,
            ) { enabled -> ServiceLocator.settings.update { it.copy(planningEnabled = enabled) } }
            ToggleRow(
                Icons.Filled.Fingerprint,
                tr(english, "Пароль", "Password"),
                tr(english, "Через 30 секунд", "After 30 seconds"),
                settings.pinEnabled,
            ) { enabled ->
                if (enabled && settings.pinHash.isBlank()) pinMode = "create" else {
                    ServiceLocator.settings.update { it.copy(pinEnabled = enabled) }
                    if (enabled) ServiceLocator.settings.markUnlocked()
                }
            }
            ToggleRow(
                Icons.Filled.Notifications,
                tr(english, "Уведомления", "Notifications"),
                "%02d:%02d".format(settings.notificationMinutes / 60, settings.notificationMinutes % 60),
                settings.notificationsEnabled,
            ) { enabled ->
                if (!enabled) {
                    ServiceLocator.settings.update { it.copy(notificationsEnabled = false) }
                    ReminderScheduler.apply(context, ServiceLocator.settings.current)
                } else if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    ServiceLocator.settings.update { it.copy(notificationsEnabled = true) }
                    ReminderScheduler.apply(context, ServiceLocator.settings.current)
                    dialog = "time"
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SettingRow(
                Icons.Outlined.Payments,
                tr(english, "Основная валюта", "Base currency"),
                CurrencyCatalog.label(settings.baseCurrency, english),
            ) { dialog = "currency" }
            SettingRow(
                Icons.Filled.Description,
                tr(english, "Формат валюты", "Currency format"),
                formatSample(settings),
            ) { dialog = "format" }
            SettingRow(
                Icons.Outlined.CalendarMonth,
                tr(english, "Начало недели", "Week starts"),
                if (settings.weekStartsOnSunday) tr(english, "Воскресенье", "Sunday") else tr(english, "Понедельник", "Monday"),
            ) { dialog = "week" }
            SettingRow(
                Icons.Outlined.CalendarMonth,
                tr(english, "Начало месяца", "Month starts"),
                settings.monthStartDay.toString(),
            ) { dialog = "month" }
        }
    }
    }
    when (dialog) {
        "language" -> ChoiceDialog(tr(english, "Язык", "Language"), listOf("RU" to "Русский", "EN" to "English"), settings.language.name, { dialog = null }) {
            ServiceLocator.settings.update { current -> current.copy(language = if (it == "EN") AppLanguage.EN else AppLanguage.RU) }
        }
        "theme" -> ChoiceDialog(
            tr(english, "Тема", "Theme"),
            listOf(
                "DARK" to tr(english, "Тёмная", "Dark"),
                "LIGHT" to tr(english, "Светлая", "Light"),
                "SYSTEM" to tr(english, "Как в системе", "System"),
            ),
            settings.theme.name,
            { dialog = null },
        ) { value -> ServiceLocator.settings.update { it.copy(theme = AppTheme.valueOf(value)) } }
        "start" -> ChoiceDialog(
            tr(english, "Начальный экран", "Start screen"),
            TopLevelDestination.entries
                .filter { destination ->
                    (settings.budgetEnabled || destination != TopLevelDestination.Budget) &&
                        (settings.planningEnabled || destination != TopLevelDestination.Planning)
                }
                .map { it.route to it.title(english) },
            settings.startScreen,
            { dialog = null },
        ) { value -> ServiceLocator.settings.update { it.copy(startScreen = value) } }
        "format" -> ChoiceDialog(
            tr(english, "Формат валюты", "Currency format"),
            MoneyFormatStyle.entries.map { style ->
                val previous = CurrencyFormat.activeStyle
                CurrencyFormat.activeStyle = style
                val sample = CurrencyFormat.format(-123456790, settings.baseCurrency)
                CurrencyFormat.activeStyle = previous
                style.name to sample
            },
            settings.formatStyle.name,
            { dialog = null },
        ) { value -> ServiceLocator.settings.update { it.copy(formatStyle = MoneyFormatStyle.valueOf(value)) } }
        "week" -> ChoiceDialog(
            tr(english, "Начало недели", "Week starts"),
            listOf("mon" to tr(english, "Понедельник", "Monday"), "sun" to tr(english, "Воскресенье", "Sunday")),
            if (settings.weekStartsOnSunday) "sun" else "mon",
            { dialog = null },
        ) { value -> ServiceLocator.settings.update { it.copy(weekStartsOnSunday = value == "sun") } }
        "month" -> ChoiceDialog(
            tr(english, "Начало месяца", "Month starts"),
            (1..28).map { it.toString() to it.toString() },
            settings.monthStartDay.toString(),
            { dialog = null },
        ) { value -> ServiceLocator.settings.update { it.copy(monthStartDay = value.toInt()) } }
        "time" -> TimeDialog(settings.notificationMinutes, { dialog = null }) { minutes ->
            ServiceLocator.settings.update { it.copy(notificationMinutes = minutes, notificationsEnabled = true) }
            ReminderScheduler.apply(context, ServiceLocator.settings.current)
            dialog = null
        }
    }
    if (pinMode != null) {
        PinSetupDialog(english, onDismiss = { pinMode = null }) { pin ->
            ServiceLocator.settings.setPin(pin)
            pinMode = null
        }
    }
}

@Composable
fun DataScreen(onBack: () -> Unit) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf<java.io.File?>(null) }
    val backups = remember(revision) { DataTools.listBackups(context) }
    val exportDb = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) DataTools.exportDatabase(context, uri)
    }
    val importDb = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) DataTools.importDatabase(context, uri)
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { DataTools.exportCsv(context, uri) }
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenBar(tr(english, "Данные", "Data"), onBack)
        Column(Modifier.verticalScroll(rememberScrollState())) {
            DataRow(Icons.Filled.Storage, tr(english, "Export – Save Database", "Export – Save Database")) {
                exportDb.launch("moneygrid.db")
            }
            DataRow(Icons.Filled.Storage, tr(english, "Import – Load Database", "Import – Load Database")) {
                importDb.launch(arrayOf("*/*"))
            }
            HorizontalDivider()
            DataRow(Icons.Filled.Description, tr(english, "Экспорт данных в CSV", "Export data to CSV")) {
                exportCsv.launch("moneygrid.csv")
            }
            HorizontalDivider()
            DataRow(Icons.Filled.Delete, tr(english, "Удалить все данные", "Delete all data")) { confirmDelete = true }
            Text(
                tr(english, "Резервирование данных", "Backups"),
                color = GridBlue,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 8.dp),
            )
            DataRow(Icons.Filled.Add, tr(english, "Создать резервную копию", "Create a backup"), GridBlue) {
                DataTools.createBackup(context, daily = false)
                revision += 1
            }
            backups.forEach { file ->
                val time = LocalDateTime.ofInstant(Instant.ofEpochMilli(file.lastModified()), ZoneId.systemDefault())
                Row(
                    Modifier.fillMaxWidth().clickable { restore = file }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, tint = GridBlue)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(
                            if (file.name.startsWith("daily")) {
                                tr(english, "Ежедневная резервная копия", "Daily backup")
                            } else {
                                tr(english, "Резервная копия", "Backup")
                            },
                            color = GridBlue,
                        )
                        Text(UiDates.backupStamp(time, english), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr(english, "Удалить все данные?", "Delete all data?")) },
            text = { Text(tr(english, "Счета, операции и планы будут удалены. Категории и курсы создадутся заново.", "Accounts, operations and plans will be removed. Categories and rates will be created again.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { DataTools.deleteAll() }
                }) { Text(tr(english, "Удалить", "Delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr(english, "Отмена", "Cancel")) } },
        )
    }
    val file = restore
    if (file != null) {
        AlertDialog(
            onDismissRequest = { restore = null },
            title = { Text(tr(english, "Восстановить копию?", "Restore backup?")) },
            text = { Text(tr(english, "Текущие данные будут заменены, приложение перезапустится.", "Current data will be replaced and the app will restart.")) },
            confirmButton = {
                TextButton(onClick = { DataTools.restoreBackup(context, file) }) { Text(tr(english, "Восстановить", "Restore")) }
            },
            dismissButton = { TextButton(onClick = { restore = null }) { Text(tr(english, "Отмена", "Cancel")) } },
        )
    }
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MoneyGrid") },
        text = { Text(tr(english, "Версия $version. Личный учёт денег: счета, операции, категории, бюджет и план.", "Version $version. Personal money tracking: accounts, operations, categories, budget and planning.")) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Закрыть", "Close")) } },
    )
}

@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val english = ServiceLocator.settings.settings.collectAsState().value.english
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("MoneyGrid", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 48.dp))
        Text(tr(english, "Введите пароль", "Enter password"), modifier = Modifier.padding(top = 8.dp))
        Text(
            "•".repeat(pin.length).padEnd(4, '◦'),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(vertical = 24.dp),
        )
        if (error) Text(tr(english, "Неверный пароль", "Wrong password"), color = MaterialTheme.colorScheme.error)
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
        keys.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly) {
                row.forEach { key ->
                    TextButton(
                        onClick = {
                            when (key) {
                                "" -> Unit
                                "⌫" -> {
                                    pin = pin.dropLast(1)
                                    error = false
                                }
                                else -> {
                                    val next = (pin + key).take(4)
                                    pin = next
                                    if (next.length == 4) {
                                        if (ServiceLocator.settings.checkPin(next)) onUnlocked() else {
                                            pin = ""
                                            error = true
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.size(72.dp),
                    ) { Text(key, style = MaterialTheme.typography.headlineSmall) }
                }
            }
        }
    }
    }
}

@Composable
private fun ScreenBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.padding(start = 16.dp)) {
            Text(title)
            Text(value, color = GridBlue, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.padding(start = 16.dp).weight(1f)) {
            Text(title)
            if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun DataRow(icon: ImageVector, title: String, tint: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(title, modifier = Modifier.padding(start = 16.dp), color = tint)
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (id, label) ->
                    Text(
                        label,
                        modifier = Modifier.fillMaxWidth().clickable {
                            onPick(id)
                            onDismiss()
                        }.padding(vertical = 12.dp),
                        color = if (id == selected) GridBlue else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (id == selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("20:00") },
        text = { TimePicker(state) },
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

@Composable
private fun PinSetupDialog(english: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var stage by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf(false) }
    val current = if (stage == 0) first else second
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (stage == 0) tr(english, "Новый пароль", "New password") else tr(english, "Повторите пароль", "Repeat password")) },
        text = {
            Column {
                Text("•".repeat(current.length).padEnd(4, '◦'), style = MaterialTheme.typography.headlineSmall)
                if (error) Text(tr(english, "Пароли не совпали", "Passwords do not match"), color = MaterialTheme.colorScheme.error)
                val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
                keys.chunked(3).forEach { row ->
                    Row {
                        row.forEach { key ->
                            TextButton(onClick = {
                                error = false
                                val value = if (stage == 0) first else second
                                val next = when (key) {
                                    "" -> value
                                    "⌫" -> value.dropLast(1)
                                    else -> (value + key).take(4)
                                }
                                if (stage == 0) first = next else second = next
                                if (key != "⌫" && next.length == 4) {
                                    if (stage == 0) stage = 1 else if (next == first) onSave(next) else {
                                        error = true
                                        second = ""
                                        stage = 0
                                        first = ""
                                    }
                                }
                            }) { Text(key.ifBlank { " " }) }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(english, "Отмена", "Cancel")) } },
    )
}

private fun formatSample(settings: AppSettings): String {
    val previous = CurrencyFormat.activeStyle
    CurrencyFormat.activeStyle = settings.formatStyle
    val sample = CurrencyFormat.format(-123456790, settings.baseCurrency)
    CurrencyFormat.activeStyle = previous
    return sample
}
