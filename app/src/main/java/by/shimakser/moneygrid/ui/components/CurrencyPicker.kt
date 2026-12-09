package by.shimakser.moneygrid.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import by.shimakser.moneygrid.data.model.CurrencyCatalog
import by.shimakser.moneygrid.data.model.CurrencyOption
import by.shimakser.moneygrid.ui.common.tr

enum class CurrencyPickerPage { MAIN, OTHER }

@Composable
fun CurrencyPickerDialog(
    english: Boolean,
    selected: String,
    title: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        CurrencyPickerScreen(
            english = english,
            selected = selected,
            title = title,
            initialPage = if (CurrencyCatalog.isMain(selected)) CurrencyPickerPage.MAIN else CurrencyPickerPage.OTHER,
            onClose = onDismiss,
            onPick = onPick,
        )
    }
}

@Composable
fun CurrencyPickerScreen(
    english: Boolean,
    selected: String,
    title: String,
    initialPage: CurrencyPickerPage,
    onClose: (() -> Unit)?,
    onPick: (String) -> Unit,
) {
    var showOther by rememberSaveable { mutableStateOf(initialPage == CurrencyPickerPage.OTHER) }
    BackHandler { onClose?.invoke() }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onClose != null) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = tr(english, "Закрыть", "Close"))
                }
            }
            Text(
                title,
                modifier = Modifier.padding(start = if (onClose == null) 20.dp else 4.dp, end = 16.dp),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            PageTab(
                mark = "$",
                label = tr(english, "Основные валюты", "Main currencies"),
                selected = !showOther,
                onClick = { showOther = false },
                modifier = Modifier.weight(1f),
            )
            PageTab(
                mark = "¥",
                label = tr(english, "Другие валюты", "Other currencies"),
                selected = showOther,
                onClick = { showOther = true },
                modifier = Modifier.weight(1f),
            )
        }
        val items = if (showOther) CurrencyCatalog.other else CurrencyCatalog.main
        Column(Modifier.verticalScroll(rememberScrollState())) {
            items.forEach { item ->
                CurrencyRow(item, english, item.code == selected) { onPick(item.code) }
            }
        }
    }
    }
}

@Composable
private fun PageTab(mark: String, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clickable(onClick = onClick).padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).border(1.dp, color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(mark, color = color, fontWeight = FontWeight.Medium)
        }
        Text(
            label,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(
            Modifier
                .padding(top = 8.dp)
                .height(2.dp)
                .fillMaxWidth()
                .background(if (selected) color else Color.Transparent),
        )
    }
}

@Composable
private fun CurrencyRow(item: CurrencyOption, english: Boolean, selected: Boolean, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPick).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onPick,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary),
        )
        Text(
            CurrencyCatalog.name(item.code, english),
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            item.symbol,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
