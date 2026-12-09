package by.shimakser.moneygrid.data.repository

import by.shimakser.moneygrid.data.local.MoneyGridDatabase
import androidx.room.withTransaction
import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.local.entity.BudgetEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.GoalAccountEntity
import by.shimakser.moneygrid.data.local.entity.GoalEntity
import by.shimakser.moneygrid.data.local.entity.MonthRateEntity
import by.shimakser.moneygrid.data.local.entity.PlanEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import by.shimakser.moneygrid.data.model.AccountWithBalance
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Single entry point to the data layer. Wraps the DAOs, computes account
 * balances from the operation history, and converts amounts into the base
 * currency for totals.
 */
class MoneyRepository(private val db: MoneyGridDatabase) {

    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val rateDao = db.exchangeRateDao()
    private val planDao = db.planDao()
    private val goalDao = db.goalDao()
    private val monthRateDao = db.monthRateDao()

    // --- Observing ---

    fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.observeAll()

    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    fun observeTransactions(): Flow<List<TransactionEntity>> = transactionDao.observeAll()

    fun observeBudgets(): Flow<List<BudgetEntity>> = budgetDao.observeAll()

    fun observeRates(): Flow<List<ExchangeRateEntity>> = rateDao.observeAll()

    fun observePlans(): Flow<List<PlanEntity>> = planDao.observeAll()

    fun observeGoals(): Flow<List<GoalEntity>> = goalDao.observeAll()

    fun observeGoalLinks(): Flow<List<GoalAccountEntity>> = goalDao.observeLinks()

    fun observeMonthRates(): Flow<List<MonthRateEntity>> = monthRateDao.observeAll()

    /**
     * Accounts with their current balance, recomputed whenever accounts or
     * transactions change.
     */
    fun observeAccountsWithBalance(): Flow<List<AccountWithBalance>> =
        combine(
            accountDao.observeAll(),
            transactionDao.observeAll(),
        ) { accounts, transactions ->
            val deltas = balanceDeltas(transactions)
            accounts.map { account ->
                AccountWithBalance(
                    account = account,
                    balanceMinor = account.initialBalanceMinor + (deltas[account.id] ?: 0L),
                )
            }
        }

    /**
     * Net change per account id from the operation list (excludes opening
     * balance). Positive = money in, negative = money out, in the account's
     * own currency.
     */
    private fun balanceDeltas(transactions: List<TransactionEntity>): Map<Long, Long> {
        val deltas = HashMap<Long, Long>()
        fun add(accountId: Long, amount: Long) {
            deltas[accountId] = (deltas[accountId] ?: 0L) + amount
        }
        for (t in transactions) {
            when (t.type) {
                TransactionType.INCOME -> add(t.accountId, t.amountMinor)
                TransactionType.EXPENSE -> add(t.accountId, -t.amountMinor)
                TransactionType.TRANSFER -> {
                    add(t.accountId, -t.amountMinor)
                    val to = t.toAccountId
                    if (to != null) add(to, t.amount2Minor ?: t.amountMinor)
                }
            }
        }
        return deltas
    }

    // --- Mutations ---

    suspend fun addAccount(account: AccountEntity): Long = accountDao.insert(account)
    suspend fun updateAccount(account: AccountEntity) = accountDao.update(account)
    suspend fun deleteAccount(account: AccountEntity) = accountDao.delete(account)

    suspend fun addCategory(category: CategoryEntity): Long = categoryDao.insert(category)
    suspend fun updateCategory(category: CategoryEntity) = categoryDao.update(category)

    suspend fun reorderCategories(ids: List<Long>) {
        db.withTransaction {
            ids.forEachIndexed { index, id ->
                val category = categoryDao.find(id) ?: return@forEachIndexed
                if (category.sortOrder != index) categoryDao.update(category.copy(sortOrder = index))
            }
        }
    }
    suspend fun deleteCategory(category: CategoryEntity) = categoryDao.delete(category)

    suspend fun mergeCategory(sourceId: Long, targetId: Long) {
        db.withTransaction {
            transactionDao.moveCategory(sourceId, targetId)
            val source = categoryDao.find(sourceId) ?: return@withTransaction
            categoryDao.delete(source)
        }
    }

    suspend fun addTransaction(transaction: TransactionEntity): Long = transactionDao.insert(transaction)
    suspend fun updateTransaction(transaction: TransactionEntity) = transactionDao.update(transaction)
    suspend fun deleteTransaction(transaction: TransactionEntity) = transactionDao.delete(transaction)

    suspend fun addBudget(budget: BudgetEntity): Long = budgetDao.insert(budget)

    /** Replaces every plan line of one month. An empty list clears that month. */
    suspend fun replaceMonthBudgets(yearMonth: Int, rows: List<BudgetEntity>) {
        db.withTransaction {
            budgetDao.deleteForMonth(yearMonth)
            if (rows.isNotEmpty()) budgetDao.insertAll(rows)
        }
    }

    suspend fun upsertCategoryBudget(categoryId: Long, yearMonth: Int, amountMinor: Long, currency: String) {
        val existing = budgetDao.findByCategoryAndMonth(categoryId, yearMonth)
        if (amountMinor <= 0L) {
            if (existing != null) budgetDao.delete(existing)
            return
        }
        if (existing == null) {
            budgetDao.insert(
                BudgetEntity(
                    categoryId = categoryId,
                    expectedAmountMinor = amountMinor,
                    currency = currency,
                    periodYearMonth = yearMonth,
                ),
            )
        } else {
            budgetDao.update(existing.copy(expectedAmountMinor = amountMinor, currency = currency))
        }
    }

    suspend fun upsertAccountBudget(accountId: Long, yearMonth: Int, amountMinor: Long, currency: String) {
        val existing = budgetDao.findByAccountAndMonth(accountId, yearMonth)
        if (amountMinor <= 0L) {
            if (existing != null) budgetDao.delete(existing)
            return
        }
        if (existing == null) {
            budgetDao.insert(
                BudgetEntity(
                    accountId = accountId,
                    expectedAmountMinor = amountMinor,
                    currency = currency,
                    periodYearMonth = yearMonth,
                ),
            )
        } else {
            budgetDao.update(existing.copy(expectedAmountMinor = amountMinor, currency = currency))
        }
    }

    // --- Currency conversion ---

    /**
     * Convert [amountMinor] from [currency] into [Money.BASE_CURRENCY] using the
     * latest stored rate. Returns the original amount if currencies match or no
     * rate is known yet.
     */
    suspend fun convertToBase(amountMinor: Long, currency: String): Long {
        if (currency == Money.BASE_CURRENCY) return amountMinor
        val rate = rateDao.latest(Money.BASE_CURRENCY, currency)?.rate
            ?: rateDao.latest(currency, Money.BASE_CURRENCY)?.rate?.let { if (it != 0.0) 1.0 / it else null }
            ?: return amountMinor
        // rate = quote(currency) per 1 base; so base = amount / rate.
        return Math.round(amountMinor / rate)
    }

    suspend fun insertRates(rates: List<ExchangeRateEntity>) = rateDao.insertAll(rates)

    suspend fun addPlan(plan: PlanEntity): Long = planDao.insert(plan)

    suspend fun updatePlan(plan: PlanEntity) = planDao.update(plan)

    suspend fun deletePlan(plan: PlanEntity) = planDao.delete(plan)

    suspend fun saveGoal(
        existingId: Long?,
        name: String,
        targetMinor: Long,
        currency: String,
        contributions: String,
        accountIds: List<Long>,
    ) {
        db.withTransaction {
            val entity = GoalEntity(
                id = existingId ?: 0L,
                name = name,
                targetMinor = targetMinor,
                currency = currency,
                contributions = contributions.ifBlank { GoalEntity.DEFAULT_CONTRIBUTIONS },
            )
            val id = if (existingId == null) goalDao.insert(entity) else {
                goalDao.update(entity)
                existingId
            }
            goalDao.clearLinks(id)
            val links = accountIds.distinct().map { GoalAccountEntity(goalId = id, accountId = it) }
            if (links.isNotEmpty()) goalDao.insertLinks(links)
        }
    }

    suspend fun deleteGoal(goal: GoalEntity) = goalDao.delete(goal)

    suspend fun setMonthRate(periodKey: Int, bynPerUsd: Double?) {
        if (bynPerUsd == null || bynPerUsd <= 0.0) {
            monthRateDao.delete(periodKey, "USD")
        } else {
            monthRateDao.upsert(
                MonthRateEntity(periodKey = periodKey, currency = "USD", bynPerUnit = bynPerUsd),
            )
        }
    }

    // --- Seeding ---

    suspend fun isEmpty(): Boolean = accountDao.count() == 0 && categoryDao.count() == 0
}
