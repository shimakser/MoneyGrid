package by.shimakser.moneygrid.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Speed
import androidx.compose.ui.graphics.vector.ImageVector
import by.shimakser.moneygrid.ui.common.tr

enum class TopLevelDestination(
    val route: String,
    val icon: ImageVector,
) {
    Accounts("accounts", Icons.Filled.AccountBalanceWallet),
    Categories("categories", Icons.Filled.DonutLarge),
    Operations("operations", Icons.AutoMirrored.Filled.ReceiptLong),
    Overview("overview", Icons.Filled.BarChart),
    Budget("budget", Icons.Filled.Speed),
    Planning("planning", Icons.Filled.EditCalendar);

    fun title(english: Boolean): String = when (this) {
        Accounts -> tr(english, "Счета", "Accounts")
        Categories -> tr(english, "Категории", "Categories")
        Operations -> tr(english, "Операции", "Transactions")
        Overview -> tr(english, "Обзор", "Overview")
        Budget -> tr(english, "Бюджет", "Budget")
        Planning -> tr(english, "Планирование", "Planning")
    }

    companion object {
        val START = Accounts

        fun fromRoute(route: String?): TopLevelDestination =
            entries.firstOrNull { it.route == route } ?: START
    }
}
