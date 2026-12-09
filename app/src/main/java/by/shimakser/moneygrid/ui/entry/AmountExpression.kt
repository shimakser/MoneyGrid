package by.shimakser.moneygrid.ui.entry

import java.math.BigDecimal
import java.math.RoundingMode

/** Left-to-right calculator used by the quick-entry keypad. */
object AmountExpression {

    private const val OPS = "+-*/"

    fun onDigit(current: String, digit: Char): String {
        val number = trailingNumber(current)
        if (number == "0") return current.dropLast(1) + digit
        if (number.count { it.isDigit() } >= 12) return current
        val decimals = number.substringAfter('.', "")
        if ('.' in number && decimals.length >= 2) return current
        return current + digit
    }

    fun onDot(current: String): String {
        val number = trailingNumber(current)
        if ('.' in number) return current
        return if (number.isEmpty()) current + "0." else "$current."
    }

    fun onOperator(current: String, op: Char): String {
        if (current.isEmpty()) return current
        val last = current.last()
        if (last == '.') return current
        if (last in OPS) return current.dropLast(1) + op
        return current + op
    }

    fun backspace(current: String): String = current.dropLast(1)

    fun display(current: String): String {
        if (current.isEmpty()) return "0"
        return current.replace('*', '×').replace('/', '÷').replace('-', '−')
    }

    fun evaluate(raw: String, allowNonPositive: Boolean = false): BigDecimal? {
        var expr = raw.trim()
        if (expr.isEmpty()) return null
        while (expr.isNotEmpty() && (expr.last() in OPS || expr.last() == '.')) {
            expr = expr.dropLast(1)
        }
        if (expr.isEmpty()) return null

        val tokens = tokenize(expr) ?: return null
        var acc = tokens.first() as? BigDecimal ?: return null
        var index = 1
        while (index < tokens.size) {
            val op = tokens[index] as? Char ?: return null
            val rhs = tokens.getOrNull(index + 1) as? BigDecimal ?: return null
            acc = when (op) {
                '+' -> acc.add(rhs)
                '-' -> acc.subtract(rhs)
                '*' -> acc.multiply(rhs)
                '/' -> {
                    if (rhs.compareTo(BigDecimal.ZERO) == 0) return null
                    acc.divide(rhs, 8, RoundingMode.HALF_UP)
                }
                else -> return null
            }
            index += 2
        }
        val scaled = acc.setScale(2, RoundingMode.HALF_UP)
        if (!allowNonPositive && scaled.signum() <= 0) return null
        return scaled
    }

    private fun tokenize(expr: String): List<Any>? {
        val tokens = mutableListOf<Any>()
        var number = StringBuilder()
        fun flush(): Boolean {
            if (number.isEmpty()) return false
            val value = number.toString().toBigDecimalOrNull() ?: return false
            tokens += value
            number = StringBuilder()
            return true
        }
        for (ch in expr) {
            if (ch.isDigit() || ch == '.') {
                number.append(ch)
            } else if (ch == '-' && number.isEmpty() && tokens.isEmpty()) {
                number.append(ch)
            } else if (ch in OPS) {
                if (!flush()) return null
                tokens += ch
            } else {
                return null
            }
        }
        if (!flush()) return null
        return tokens
    }

    private fun trailingNumber(current: String): String {
        val index = current.indexOfLast { it in OPS }
        return if (index == -1) current else current.substring(index + 1)
    }

    private fun String.toBigDecimalOrNull(): BigDecimal? = try {
        BigDecimal(this)
    } catch (_: NumberFormatException) {
        null
    }
}
