package by.shimakser.moneygrid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import by.shimakser.moneygrid.ui.common.Visuals
import by.shimakser.moneygrid.ui.common.tr

@Composable
fun IconColorPicker(
    iconKey: String,
    colorHex: String,
    english: Boolean,
    title: String,
    onDismiss: () -> Unit,
    onDone: (String, String) -> Unit,
) {
    var icon by rememberSaveable { mutableStateOf(iconKey) }
    var color by rememberSaveable { mutableStateOf(colorHex) }
    var iconsTab by rememberSaveable { mutableStateOf(true) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = tr(english, "Закрыть", "Close")) }
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Button(onClick = { onDone(icon, color) }, shape = RoundedCornerShape(50)) { Text(tr(english, "Готово", "Done")) }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(84.dp).clip(RoundedCornerShape(18.dp)).background(Visuals.color(color)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Visuals.icon(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            LookTab(Icons.Filled.Star, tr(english, "Значок", "Icon"), iconsTab) { iconsTab = true }
            LookTab(Icons.Filled.Palette, tr(english, "Цвет", "Color"), !iconsTab) { iconsTab = false }
        }
        HorizontalDivider()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
            if (iconsTab) {
                Visuals.accountPickerIcons.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { key ->
                            val selected = key == icon
                            Box(
                                Modifier
                                    .padding(6.dp)
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) Color(0xFFB7BDF2) else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { icon = key },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Visuals.icon(key),
                                    contentDescription = null,
                                    tint = if (selected) Color(0xFF2A2E55) else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            } else {
                Visuals.accountColors.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { hex ->
                            val selected = hex.equals(color, ignoreCase = true)
                            Box(Modifier.padding(6.dp).size(44.dp), contentAlignment = Alignment.Center) {
                                if (selected) {
                                    Box(Modifier.size(44.dp).border(2.dp, Color.White, CircleShape))
                                }
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Visuals.color(hex))
                                        .clickable { color = hex },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LookTab(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, modifier = Modifier.padding(start = 6.dp), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            Modifier.padding(top = 6.dp).size(width = 72.dp, height = 2.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}
