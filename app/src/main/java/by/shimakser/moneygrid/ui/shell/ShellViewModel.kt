package by.shimakser.moneygrid.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Period
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.UiDates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

class ShellViewModel : ViewModel() {

    private val repository = ServiceLocator.repository
    private val settings = ServiceLocator.settings.settings

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _operationFilter = MutableStateFlow<Long?>(null)
    val operationFilter: StateFlow<Long?> = _operationFilter.asStateFlow()

    val totalText: StateFlow<String> = combine(
        repository.observeAccountsWithBalance(),
        repository.observeRates(),
        settings,
    ) { accounts, rates, prefs ->
        val sum = accounts
            .filter { !it.account.archived && it.account.type == AccountType.REGULAR }
            .sumOf { Rates.convert(it.balanceMinor, it.account.currency, prefs.baseCurrency, rates) }
        CurrencyFormat.format(sum, prefs.baseCurrency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "р. 0.00")

    val monthText: StateFlow<String> = combine(_month, settings) { month, prefs ->
        val range = Period.days(month, prefs.monthStartDay)
        val count = (range.last - range.first + 1).toInt()
        UiDates.monthLabel(month, prefs.english, count)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UiDates.monthLabel(_month.value),
    )

    fun shiftMonth(delta: Long) {
        _month.value = _month.value.plusMonths(delta)
    }

    fun setMonth(month: YearMonth) {
        _month.value = month
    }

    fun setOperationFilter(categoryId: Long?) {
        _operationFilter.value = categoryId
    }
}
