package by.shimakser.moneygrid.data.model

import java.math.RoundingMode
import kotlin.math.abs

enum class MoneyFormatStyle {
    /** −р. 1,234.56 */
    SIGN_SYMBOL_AMOUNT,
    /** р. −1,234.56 */
    SYMBOL_SIGN_AMOUNT,
    /** −1,234.56 р. */
    SIGN_AMOUNT_SYMBOL,
}

/** Display helpers. BYN is shown as "р.", matching the way the app is used. */
object CurrencyFormat {

    val choices: List<String> = listOf("BYN", "USD", "EUR", "RUB", "GEL")

    /** Updated by [by.shimakser.moneygrid.data.settings.SettingsStore] whenever settings change. */
    var activeStyle: MoneyFormatStyle = MoneyFormatStyle.SIGN_SYMBOL_AMOUNT

    fun symbol(code: String): String = when (code) {
        "BYN" -> "р."
        "USD" -> "$"
        "EUR" -> "€"
        "RUB" -> "₽"
        "GEL" -> "GEL"
        else -> code
    }

    /** Grouped amount with the active sign/symbol order. */
    fun format(minor: Long, currency: String): String {
        val body = Money.format(abs(minor))
        val sign = symbol(currency)
        if (minor >= 0) {
            return when (activeStyle) {
                MoneyFormatStyle.SIGN_AMOUNT_SYMBOL -> "$body $sign"
                else -> "$sign $body"
            }
        }
        val minus = "−"
        return when (activeStyle) {
            MoneyFormatStyle.SIGN_SYMBOL_AMOUNT -> "$minus$sign $body"
            MoneyFormatStyle.SYMBOL_SIGN_AMOUNT -> "$sign $minus$body"
            MoneyFormatStyle.SIGN_AMOUNT_SYMBOL -> "$minus$body $sign"
        }
    }

    /** Plain decimal for the calculator, without grouping. "83.42", "50". */
    fun plain(minor: Long): String {
        val text = Money.toMajor(minor).setScale(Money.SCALE, RoundingMode.HALF_UP).toPlainString()
        return if ('.' in text) text.trimEnd('0').trimEnd('.') else text
    }
}
