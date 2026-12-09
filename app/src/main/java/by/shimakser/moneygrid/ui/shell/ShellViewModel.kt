package by.shimakser.moneygrid.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.ReportSpan
import by.shimakser.moneygrid.data.model.SpanKind
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

class ShellViewModel : ViewModel() {

    private val repository = ServiceLocator.repository
    private val settings = ServiceLocator.settings.settings

    private val _span = MutableStateFlow(ReportSpan(SpanKind.MONTH, LocalDate.now().withDayOfMonth(1)))
    val span: StateFlow<ReportSpan> = _span.asStateFlow()

    val month: StateFlow<YearMonth> = _span
        .map { it.month() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), _span.value.month())

    val window: StateFlow<LongRange?> = combine(_span, settings) { span, prefs ->
        span.epochRange(prefs.monthStartDay, prefs.weekStartsOnSunday)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Period.days(YearMonth.now()))

    val periodPast: StateFlow<Boolean> = combine(_span, settings) { span, prefs ->
        span.isBeforeToday(prefs.monthStartDay, prefs.weekStartsOnSunday)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _operationFilter = MutableStateFlow<Long?>(null)
    val operationFilter: StateFlow<Long?> = _operationFilter.asStateFlow()

    private val _accountFilter = MutableStateFlow<Long?>(null)
    val accountFilter: StateFlow<Long?> = _accountFilter.asStateFlow()

    val totalText: StateFlow<String> = combine(
        repository.observeAccountsWithBalance(),
        repository.observeRates(),
        settings,
    ) { accounts, rates, prefs ->
        val sum = accounts
            .filter { !it.account.archived && it.account.includeInTotal }
            .sumOf { Rates.convert(it.balanceMinor, it.account.currency, prefs.baseCurrency, rates) }
        CurrencyFormat.format(sum, prefs.baseCurrency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "р. 0.00")

    val monthText: StateFlow<String> = combine(_span, settings) { span, prefs ->
        UiDates.spanLabel(span, prefs.english, prefs.monthStartDay, prefs.weekStartsOnSunday)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UiDates.monthLabel(_span.value.month()),
    )

    fun shift(delta: Long) {
        val prefs = settings.value
        _span.value = _span.value.shift(delta, prefs.monthStartDay, prefs.weekStartsOnSunday)
    }

    fun shiftMonth(delta: Long) = shift(delta)

    fun setMonth(month: YearMonth) {
        _span.value = ReportSpan(SpanKind.MONTH, month.atDay(1))
    }

    fun setSpan(span: ReportSpan) {
        _span.value = span
    }

    fun setOperationFilter(categoryId: Long?) {
        _operationFilter.value = categoryId
        if (categoryId != null) _accountFilter.value = null
    }

    fun setAccountFilter(accountId: Long?) {
        _accountFilter.value = accountId
        if (accountId != null) _operationFilter.value = null
    }
}
