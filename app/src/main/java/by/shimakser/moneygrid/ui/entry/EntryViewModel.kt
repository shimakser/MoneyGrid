package by.shimakser.moneygrid.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.CurrencyFormat
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.Rates
import by.shimakser.moneygrid.data.model.TransactionType
import by.shimakser.moneygrid.di.ServiceLocator
import by.shimakser.moneygrid.ui.common.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EntryRequest(
    val key: Long = System.nanoTime(),
    val transactionId: Long? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val toAccountId: Long? = null,
)

data class EntryUiState(
    val type: TransactionType = TransactionType.EXPENSE,
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val rates: List<ExchangeRateEntity> = emptyList(),
    val accountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val subcategoryId: Long? = null,
    val expression: String = "",
    val secondaryText: String = "",
    val secondaryTouched: Boolean = false,
    val focusSecondary: Boolean = false,
    val note: String = "",
    val date: LocalDate = LocalDate.now(),
    val error: String? = null,
    val editingId: Long? = null,
    val ready: Boolean = false,
)

class EntryViewModel(private val request: EntryRequest) : ViewModel() {

    private val repository = ServiceLocator.repository
    private val _uiState = MutableStateFlow(EntryUiState())
    val uiState: StateFlow<EntryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val accounts = repository.observeAccounts().first()
            val categories = repository.observeCategories().first()
            val rates = repository.observeRates().first()
            val txs = repository.observeTransactions().first()
            _uiState.value = initialState(accounts, categories, rates, txs)
        }
        viewModelScope.launch {
            combine(
                repository.observeAccounts(),
                repository.observeCategories(),
                repository.observeRates(),
            ) { accounts, categories, rates ->
                Triple(accounts, categories, rates)
            }.collect { (accounts, categories, rates) ->
                _uiState.update { state ->
                    state.copy(
                        accounts = accounts.filter { account ->
                            !account.archived || account.id == state.accountId || account.id == state.toAccountId
                        },
                        categories = categories,
                        rates = rates,
                    )
                }
            }
        }
    }

    fun setType(type: TransactionType) {
        _uiState.update { state ->
            val kind = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
            val category = state.categories.firstOrNull { it.parentId == null && it.type == kind }
            withSecondary(
                state.copy(
                    type = type,
                    categoryId = if (type == TransactionType.TRANSFER) null else category?.id,
                    subcategoryId = null,
                    error = null,
                ),
            )
        }
    }

    fun setAccount(id: Long) = _uiState.update { withSecondary(it.copy(accountId = id, error = null, secondaryTouched = false)) }
    fun setToAccount(id: Long) = _uiState.update { withSecondary(it.copy(toAccountId = id, error = null, secondaryTouched = false)) }

    fun setCategory(id: Long) = _uiState.update {
        withSecondary(it.copy(categoryId = id, subcategoryId = null, error = null, secondaryTouched = false))
    }

    fun focusPrimary() = _uiState.update { it.copy(focusSecondary = false) }
    fun focusSecondaryField() = _uiState.update { it.copy(focusSecondary = true) }
    fun setSubcategory(id: Long?) = _uiState.update { state ->
        val next = if (state.subcategoryId == id) null else id
        state.copy(subcategoryId = next, error = null)
    }

    fun onDigit(digit: Char) = editExpression { AmountExpression.onDigit(it, digit) }
    fun onDot() = editExpression { AmountExpression.onDot(it) }
    fun onOperator(op: Char) = editExpression { AmountExpression.onOperator(it, op) }
    fun onBackspace() = editExpression { AmountExpression.backspace(it) }

    fun setNote(value: String) = _uiState.update { it.copy(note = value) }
    fun setDate(date: LocalDate) = _uiState.update { it.copy(date = date) }

    fun setSecondary(value: String) = _uiState.update {
        it.copy(secondaryText = value.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }, secondaryTouched = true)
    }

    fun save(onDone: () -> Unit) {
        val state = _uiState.value
        val amount = AmountExpression.evaluate(state.expression)
        if (amount == null) {
            _uiState.update { it.copy(error = message("Введите сумму", "Enter an amount")) }
            return
        }
        val account = state.accounts.firstOrNull { it.id == state.accountId }
        if (account == null) {
            _uiState.update { it.copy(error = message("Выберите счёт", "Choose an account")) }
            return
        }
        val minor = Money.toMinor(amount)
        val entity = when (state.type) {
            TransactionType.EXPENSE, TransactionType.INCOME -> {
                val categoryId = state.subcategoryId ?: state.categoryId
                if (categoryId == null) {
                    _uiState.update { it.copy(error = message("Выберите категорию", "Choose a category")) }
                    return
                }
                val categoryCurrency = state.categories.firstOrNull { it.id == state.categoryId }?.currency ?: Money.BASE_CURRENCY
                val dual = categoryCurrency != account.currency
                val accountMinor = if (dual) {
                    Money.toMinorOrNull(state.secondaryText) ?: run {
                        _uiState.update { it.copy(error = message("Введите сумму на счёте", "Enter the account amount")) }
                        return
                    }
                } else {
                    minor
                }
                val base = when {
                    !dual -> Rates.toBase(accountMinor, account.currency, state.rates)
                    categoryCurrency == Money.BASE_CURRENCY -> minor
                    else -> Rates.toBase(minor, categoryCurrency, state.rates)
                }
                TransactionEntity(
                    id = state.editingId ?: 0L,
                    type = state.type,
                    dateEpochDay = state.date.toEpochDay(),
                    accountId = account.id,
                    amountMinor = accountMinor,
                    currency = account.currency,
                    amount2Minor = base,
                    currency2 = Money.BASE_CURRENCY,
                    categoryId = categoryId,
                    note = state.note.trim().ifEmpty { null },
                )
            }
            TransactionType.TRANSFER -> {
                val to = state.accounts.firstOrNull { it.id == state.toAccountId }
                if (to == null) {
                    _uiState.update { it.copy(error = message("Выберите счёт зачисления", "Choose the account to receive")) }
                    return
                }
                if (to.id == account.id) {
                    _uiState.update { it.copy(error = message("Выберите другой счёт", "Choose a different account")) }
                    return
                }
                val amount2 = if (account.currency == to.currency) {
                    minor
                } else {
                    Money.toMinorOrNull(state.secondaryText) ?: run {
                        _uiState.update { it.copy(error = message("Введите сумму зачисления", "Enter the amount received")) }
                        return
                    }
                }
                TransactionEntity(
                    id = state.editingId ?: 0L,
                    type = TransactionType.TRANSFER,
                    dateEpochDay = state.date.toEpochDay(),
                    accountId = account.id,
                    amountMinor = minor,
                    currency = account.currency,
                    toAccountId = to.id,
                    amount2Minor = amount2,
                    currency2 = to.currency,
                    note = state.note.trim().ifEmpty { null },
                )
            }
        }
        viewModelScope.launch {
            if (state.editingId == null) repository.addTransaction(entity) else repository.updateTransaction(entity)
            onDone()
        }
    }

    fun duplicate(onDone: () -> Unit) {
        if (_uiState.value.editingId == null) return
        _uiState.update { it.copy(editingId = null) }
        save(onDone)
    }

    fun delete(onDone: () -> Unit) {
        val id = _uiState.value.editingId ?: return
        viewModelScope.launch {
            val tx = repository.observeTransactions().first().firstOrNull { it.id == id } ?: return@launch
            repository.deleteTransaction(tx)
            onDone()
        }
    }

    private fun editExpression(transform: (String) -> String) {
        _uiState.update { state ->
            if (state.focusSecondary && categoryCurrenciesDiffer(state)) {
                state.copy(
                    secondaryText = transform(state.secondaryText),
                    secondaryTouched = true,
                    error = null,
                )
            } else {
                withSecondary(state.copy(expression = transform(state.expression), error = null))
            }
        }
    }

    private fun withSecondary(state: EntryUiState): EntryUiState {
        if (state.secondaryTouched) return state
        val suggested = if (state.type == TransactionType.TRANSFER) {
            suggestSecondary(state)
        } else {
            suggestAccountAmount(state)
        }
        return if (suggested == null) state else state.copy(secondaryText = suggested)
    }

    private fun categoryCurrenciesDiffer(state: EntryUiState): Boolean {
        if (state.type == TransactionType.TRANSFER) return false
        val account = state.accounts.firstOrNull { it.id == state.accountId }?.currency ?: return false
        val category = state.categories.firstOrNull { it.id == state.categoryId }?.currency ?: return false
        return account != category
    }

    private fun suggestAccountAmount(state: EntryUiState): String? {
        if (!categoryCurrenciesDiffer(state)) return null
        val amount = AmountExpression.evaluate(state.expression) ?: return null
        val category = state.categories.firstOrNull { it.id == state.categoryId } ?: return null
        val account = state.accounts.firstOrNull { it.id == state.accountId } ?: return null
        val base = if (category.currency == Money.BASE_CURRENCY) {
            Money.toMinor(amount)
        } else {
            Rates.toBase(Money.toMinor(amount), category.currency, state.rates)
        }
        return CurrencyFormat.plain(Rates.fromBase(base, account.currency, state.rates))
    }

    private fun suggestSecondary(state: EntryUiState): String? {
        val amount = AmountExpression.evaluate(state.expression) ?: return null
        val from = state.accounts.firstOrNull { it.id == state.accountId } ?: return null
        val to = state.accounts.firstOrNull { it.id == state.toAccountId } ?: return null
        if (from.currency == to.currency) return null
        val base = Rates.toBase(Money.toMinor(amount), from.currency, state.rates)
        return CurrencyFormat.plain(Rates.fromBase(base, to.currency, state.rates))
    }

    private fun initialState(
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        rates: List<ExchangeRateEntity>,
        txs: List<TransactionEntity>,
    ): EntryUiState {
        val visible = accounts.filter { !it.archived }
        val editing = request.transactionId?.let { id -> txs.firstOrNull { it.id == id } }
        if (editing != null) {
            val category = categories.firstOrNull { it.id == editing.categoryId }
            val parent = category?.parentId
            val parentCategory = categories.firstOrNull { it.id == (parent ?: category?.id) }
            val account = accounts.firstOrNull { it.id == editing.accountId }
            val categoryCurrency = parentCategory?.currency ?: Money.BASE_CURRENCY
            val dual = editing.type != TransactionType.TRANSFER &&
                account != null &&
                account.currency != categoryCurrency
            val categoryExpression = when {
                !dual -> CurrencyFormat.plain(editing.amountMinor)
                categoryCurrency == Money.BASE_CURRENCY && editing.amount2Minor != null ->
                    CurrencyFormat.plain(editing.amount2Minor)
                else -> CurrencyFormat.plain(
                    Rates.fromBase(
                        Rates.toBase(editing.amountMinor, account?.currency ?: editing.currency, rates),
                        categoryCurrency,
                        rates,
                    ),
                )
            }
            return EntryUiState(
                type = editing.type,
                accounts = accounts.filter { !it.archived || it.id == editing.accountId || it.id == editing.toAccountId },
                categories = categories,
                rates = rates,
                accountId = editing.accountId,
                toAccountId = editing.toAccountId,
                categoryId = parent ?: category?.id,
                subcategoryId = if (parent != null) category.id else null,
                expression = categoryExpression,
                secondaryText = when {
                    editing.type == TransactionType.TRANSFER -> editing.amount2Minor?.let(CurrencyFormat::plain).orEmpty()
                    dual -> CurrencyFormat.plain(editing.amountMinor)
                    else -> ""
                },
                secondaryTouched = editing.type == TransactionType.TRANSFER || dual,
                note = editing.note.orEmpty(),
                date = LocalDate.ofEpochDay(editing.dateEpochDay),
                editingId = editing.id,
                ready = true,
            )
        }
        val type = request.type
        val kind = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        val requested = categories.firstOrNull { it.id == request.categoryId }
        val parentId = requested?.parentId ?: requested?.id
            ?: categories.firstOrNull { it.parentId == null && it.type == kind }?.id
        val subId = if (requested?.parentId != null) requested.id else null
        val accountId = request.accountId ?: visible.firstOrNull { it.type == AccountType.REGULAR }?.id ?: visible.firstOrNull()?.id
        val toAccountId = request.toAccountId ?: visible.firstOrNull { it.id != accountId }?.id
        return EntryUiState(
            type = type,
            accounts = visible,
            categories = categories,
            rates = rates,
            accountId = accountId,
            toAccountId = toAccountId,
            categoryId = if (type == TransactionType.TRANSFER) null else parentId,
            subcategoryId = if (type == TransactionType.TRANSFER) null else subId,
            ready = true,
        )
    }

    private fun message(ru: String, en: String): String =
        tr(ServiceLocator.settings.current.english, ru, en)

    companion object {
        fun factory(request: EntryRequest): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = EntryViewModel(request) as T
            }
    }
}
