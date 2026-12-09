package by.shimakser.moneygrid.data.settings

import android.content.Context
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.MoneyFormatStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _lockTick = MutableStateFlow(0)
    val lockTick: StateFlow<Int> = _lockTick.asStateFlow()

    @Volatile private var pausedAt: Long = 0L
    @Volatile private var unlockedAt: Long = 0L

    val current: AppSettings get() = _settings.value

    init {
        CurrencyFormat.activeStyle = current.formatStyle
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(current)
        prefs.edit()
            .putString(KEY_LANGUAGE, next.language.name)
            .putString(KEY_THEME, next.theme.name)
            .putString(KEY_START, next.startScreen)
            .putBoolean(KEY_BUDGET, next.budgetEnabled)
            .putBoolean(KEY_PLANNING, next.planningEnabled)
            .putBoolean(KEY_PIN_ENABLED, next.pinEnabled)
            .putString(KEY_PIN_HASH, next.pinHash)
            .putBoolean(KEY_NOTIFICATIONS, next.notificationsEnabled)
            .putInt(KEY_NOTIFICATION_MINUTES, next.notificationMinutes)
            .putString(KEY_CURRENCY, next.baseCurrency)
            .putBoolean(KEY_CURRENCY_CHOSEN, next.currencyChosen)
            .putString(KEY_ANALYSIS_PRIMARY, next.analysisPrimary)
            .putString(KEY_ANALYSIS_SECONDARY, next.analysisSecondary)
            .putString(KEY_FORMAT, next.formatStyle.name)
            .putBoolean(KEY_WEEK_SUNDAY, next.weekStartsOnSunday)
            .putInt(KEY_MONTH_START, next.monthStartDay.coerceIn(1, 28))
            .apply()
        CurrencyFormat.activeStyle = next.formatStyle
        _settings.value = next
    }

    fun setPin(pin: String) {
        update { it.copy(pinEnabled = true, pinHash = hash(pin)) }
        markUnlocked()
    }

    fun checkPin(pin: String): Boolean = current.pinHash.isNotBlank() && current.pinHash == hash(pin)

    fun markPaused() {
        pausedAt = System.currentTimeMillis()
    }

    fun markUnlocked() {
        unlockedAt = System.currentTimeMillis()
        _lockTick.value += 1
    }

    fun bumpLockCheck() {
        _lockTick.value += 1
    }

    fun shouldLock(): Boolean {
        val settings = current
        if (!settings.pinEnabled || settings.pinHash.isBlank()) return false
        if (unlockedAt == 0L) return true
        if (pausedAt <= unlockedAt) return false
        return System.currentTimeMillis() - pausedAt >= LOCK_AFTER_MS
    }

    private fun read(): AppSettings = AppSettings(
        language = enum(prefs.getString(KEY_LANGUAGE, null), AppLanguage.EN),
        theme = enum(prefs.getString(KEY_THEME, null), AppTheme.DARK),
        startScreen = prefs.getString(KEY_START, null) ?: "accounts",
        budgetEnabled = prefs.getBoolean(KEY_BUDGET, true),
        planningEnabled = prefs.getBoolean(KEY_PLANNING, true),
        pinEnabled = prefs.getBoolean(KEY_PIN_ENABLED, false),
        pinHash = prefs.getString(KEY_PIN_HASH, null).orEmpty(),
        notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, false),
        notificationMinutes = prefs.getInt(KEY_NOTIFICATION_MINUTES, 20 * 60),
        baseCurrency = prefs.getString(KEY_CURRENCY, null) ?: "BYN",
        currencyChosen = prefs.getBoolean(KEY_CURRENCY_CHOSEN, prefs.contains(KEY_CURRENCY)),
        analysisPrimary = prefs.getString(KEY_ANALYSIS_PRIMARY, null) ?: "USD",
        analysisSecondary = prefs.getString(KEY_ANALYSIS_SECONDARY, null).orEmpty(),
        formatStyle = enum(prefs.getString(KEY_FORMAT, null), MoneyFormatStyle.SIGN_SYMBOL_AMOUNT),
        weekStartsOnSunday = prefs.getBoolean(KEY_WEEK_SUNDAY, false),
        monthStartDay = prefs.getInt(KEY_MONTH_START, 1).coerceIn(1, 28),
    )

    private fun hash(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private inline fun <reified T : Enum<T>> enum(raw: String?, fallback: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

    companion object {
        const val LOCK_AFTER_MS = 30_000L
        private const val FILE = "moneygrid_settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme"
        private const val KEY_START = "start_screen"
        private const val KEY_BUDGET = "budget_enabled"
        private const val KEY_PLANNING = "planning_enabled"
        private const val KEY_PIN_ENABLED = "pin_enabled"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_NOTIFICATIONS = "notifications"
        private const val KEY_NOTIFICATION_MINUTES = "notification_minutes"
        private const val KEY_CURRENCY = "base_currency"
        private const val KEY_CURRENCY_CHOSEN = "currency_chosen"
        private const val KEY_ANALYSIS_PRIMARY = "analysis_primary"
        private const val KEY_ANALYSIS_SECONDARY = "analysis_secondary"
        private const val KEY_FORMAT = "format"
        private const val KEY_WEEK_SUNDAY = "week_sunday"
        private const val KEY_MONTH_START = "month_start"
    }
}
