package by.shimakser.moneygrid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.ui.graphics.vector.ImageVector
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.tr
import by.shimakser.moneygrid.ui.theme.ExpenseRed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun EditCategoriesBar(english: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(topInsets)
            .consumeWindowInsets(topInsets),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = tr(english, "Назад", "Back"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = tr(english, "Изменить категории", "Edit categories"),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun MoneyGridTopBar(
    scopeTitle: String,
    totalText: String,
    showMonthSelector: Boolean,
    monthText: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onMonthClick: () -> Unit,
    highlightMonth: Boolean,
    canShift: Boolean = true,
    trailingIcon: ImageVector?,
    trailingDescription: String,
    onMenuClick: () -> Unit,
    onTrailingClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(topInsets)
            .consumeWindowInsets(topInsets),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onMenuClick) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = tr(ServiceLocator.settings.settings.collectAsState().value.english, "Меню", "Menu"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = scopeTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = totalText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (trailingIcon != null) {
                    IconButton(onClick = onTrailingClick) {
                        Icon(
                            imageVector = trailingIcon,
                            contentDescription = trailingDescription,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Box(Modifier.size(48.dp))
                }
            }

            if (showMonthSelector) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    IconButton(onClick = onPreviousMonth, enabled = canShift) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardDoubleArrowLeft,
                            contentDescription = tr(ServiceLocator.settings.settings.collectAsState().value.english, "Предыдущий период", "Previous period"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (canShift) 1f else 0.35f),
                        )
                    }
                    val pillColor = if (highlightMonth) ExpenseRed else MaterialTheme.colorScheme.surfaceVariant
                    val pillContent = if (highlightMonth) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
                    Surface(
                        onClick = onMonthClick,
                        color = pillColor,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = pillContent,
                                modifier = Modifier.padding(end = 6.dp).size(16.dp),
                            )
                            Text(
                                text = monthText,
                                style = MaterialTheme.typography.labelLarge,
                                color = pillContent,
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = pillContent,
                            )
                        }
                    }
                    IconButton(onClick = onNextMonth, enabled = canShift) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardDoubleArrowRight,
                            contentDescription = tr(ServiceLocator.settings.settings.collectAsState().value.english, "Следующий период", "Next period"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (canShift) 1f else 0.35f),
                        )
                    }
                }
            }
        }
    }
}
