package by.shimakser.moneygrid.data.settings

import by.shimakser.moneygrid.data.model.MoneyFormatStyle

enum class AppLanguage { RU, EN }

enum class AppTheme { DARK, LIGHT, SYSTEM }

data class AppSettings(
    val language: AppLanguage = AppLanguage.EN,
    val theme: AppTheme = AppTheme.DARK,
    val startScreen: String = "accounts",
    val budgetEnabled: Boolean = true,
    val planningEnabled: Boolean = true,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val notificationsEnabled: Boolean = false,
    val notificationMinutes: Int = 20 * 60,
    val baseCurrency: String = "BYN",
    /** False until the first-run currency screen is confirmed. */
    val currencyChosen: Boolean = false,
    /** First column of the analysis income and savings tables. */
    val analysisPrimary: String = "USD",
    /** Second column. Blank follows [baseCurrency]. */
    val analysisSecondary: String = "",
    val formatStyle: MoneyFormatStyle = MoneyFormatStyle.SIGN_SYMBOL_AMOUNT,
    val weekStartsOnSunday: Boolean = false,
    val monthStartDay: Int = 1,
) {
    val english: Boolean get() = language == AppLanguage.EN
}
