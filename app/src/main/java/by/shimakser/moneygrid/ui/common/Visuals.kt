package by.shimakser.moneygrid.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Train
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import by.shimakser.moneygrid.data.local.entity.CategoryEntity

object Visuals {

    val palette: List<String> = listOf(
        "#FFCA28", "#26A69A", "#00ACC1", "#42A5F5", "#7E57C2", "#EC407A",
        "#EF5350", "#8D6E63", "#78909C", "#9CCC65", "#FFA726", "#5C6BC0",
    )

    val accountIcons: List<String> = listOf("card", "wallet", "safe", "cash", "bank")

    val categoryIcons: List<String> = listOf(
        "flask", "cart", "restaurant", "bus", "health", "leisure", "gift", "candy",
        "hobby", "subscriptions", "home", "percent", "vacation", "salary", "wallet", "card",
    )

    fun color(hex: String): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: IllegalArgumentException) {
        Color(0xFF607D8B)
    }

    fun icon(key: String): ImageVector = when (key) {
        "flask" -> Icons.Filled.Science
        "cart" -> Icons.Filled.ShoppingCart
        "restaurant" -> Icons.Filled.Restaurant
        "bus" -> Icons.Filled.DirectionsBus
        "health" -> Icons.Filled.LocalHospital
        "leisure" -> Icons.Filled.SportsEsports
        "gift" -> Icons.Filled.CardGiftcard
        "candy" -> Icons.Filled.Cake
        "hobby" -> Icons.Filled.FitnessCenter
        "subscriptions" -> Icons.Filled.Subscriptions
        "home" -> Icons.Filled.Home
        "percent" -> Icons.Filled.Percent
        "vacation" -> Icons.Filled.Flight
        "salary" -> Icons.Filled.Payments
        "wallet", "cash" -> Icons.Filled.AccountBalanceWallet
        "card" -> Icons.Filled.CreditCard
        "safe" -> Icons.Filled.Savings
        "bank" -> Icons.Filled.AccountBalance
        "taxi" -> Icons.Filled.LocalTaxi
        "train" -> Icons.Filled.Train
        else -> Icons.AutoMirrored.Filled.Label
    }

    fun iconFor(category: CategoryEntity): ImageVector = iconForName(category.name, category.iconKey)

    fun iconForName(name: String, iconKey: String): ImageVector = when (name) {
        "Такси" -> Icons.Filled.LocalTaxi
        "Общ" -> Icons.Filled.DirectionsBus
        "Самокат" -> Icons.Filled.DirectionsBus
        "Трансфер" -> Icons.Filled.Train
        else -> icon(iconKey)
    }
}
