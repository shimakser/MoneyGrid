package by.shimakser.moneygrid.data.settings

import by.shimakser.moneygrid.data.model.MoneyFormatStyle

enum class AppLanguage { RU, EN }

enum class AppTheme { DARK, LIGHT, SYSTEM }

data class AppSettings(
    val language: AppLanguage = AppLanguage.RU,
    val theme: AppTheme = AppTheme.DARK,
    val startScreen: String = "accounts",
    val budgetEnabled: Boolean = true,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val notificationsEnabled: Boolean = false,
    val notificationMinutes: Int = 20 * 60,
    val baseCurrency: String = "BYN",
    val formatStyle: MoneyFormatStyle = MoneyFormatStyle.SIGN_SYMBOL_AMOUNT,
    val weekStartsOnSunday: Boolean = false,
    val monthStartDay: Int = 1,
) {
    val english: Boolean get() = language == AppLanguage.EN
}
