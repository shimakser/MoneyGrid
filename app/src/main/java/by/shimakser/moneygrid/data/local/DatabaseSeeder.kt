package by.shimakser.moneygrid.data.local

import by.shimakser.moneygrid.data.local.entity.AccountEntity
import by.shimakser.moneygrid.data.local.entity.CategoryEntity
import by.shimakser.moneygrid.data.local.entity.ExchangeRateEntity
import by.shimakser.moneygrid.data.local.entity.TransactionEntity
import by.shimakser.moneygrid.data.model.AccountType
import by.shimakser.moneygrid.data.model.CategoryType
import by.shimakser.moneygrid.data.model.Money
import by.shimakser.moneygrid.data.model.TransactionType
import java.time.LocalDate

/**
 * Fills a fresh database with the default 1Money-like categories plus a small
 * set of demo accounts and operations, so the screens have something to show
 * before real data is imported. Runs only when the database is empty.
 */
object DatabaseSeeder {

    suspend fun seedIfEmpty(db: MoneyGridDatabase) {
        if (db.accountDao().count() > 0 || db.categoryDao().count() > 0) return
        seedDefaults(db)
        seedAccountsAndTransactions(db)
    }

    /** Categories and exchange rates, without the demo accounts. Used after a full wipe. */
    suspend fun seedDefaults(db: MoneyGridDatabase) {
        seedCategories(db)
        seedRates(db)
    }

    private suspend fun seedCategories(db: MoneyGridDatabase) {
        val dao = db.categoryDao()

        // Expense categories (name, iconKey, colorHex, subcategory names).
        val expense = listOf(
            Triple("Химия", "flask", "#AD1457"),
            Triple("Оплата", "cart", "#6D4C41"),
            Triple("Еда", "restaurant", "#558B2F"),
            Triple("Транспорт", "bus", "#757575"),
            Triple("Здоровье", "health", "#E53935"),
            Triple("Досуг", "leisure", "#3949AB"),
            Triple("Подарки", "gift", "#FB8C00"),
            Triple("Вкусности", "candy", "#8E24AA"),
            Triple("Хобби", "hobby", "#1E88E5"),
            Triple("Подписки", "subscriptions", "#43A047"),
            Triple("Квартира", "home", "#546E7A"),
            Triple("Налоги", "percent", "#607D8B"),
            Triple("Отпуск", "vacation", "#F9A825"),
        )
        val subcategories = mapOf(
            "Транспорт" to listOf("Такси", "Общ", "Самокат", "Трансфер"),
        )

        expense.forEachIndexed { index, (name, icon, color) ->
            val parentId = dao.insert(
                CategoryEntity(
                    name = name,
                    type = CategoryType.EXPENSE,
                    iconKey = icon,
                    colorHex = color,
                    sortOrder = index,
                )
            )
            subcategories[name]?.forEachIndexed { subIndex, subName ->
                dao.insert(
                    CategoryEntity(
                        name = subName,
                        type = CategoryType.EXPENSE,
                        parentId = parentId,
                        iconKey = icon,
                        colorHex = color,
                        sortOrder = subIndex,
                    )
                )
            }
        }

        // Income categories.
        dao.insert(
            CategoryEntity(
                name = "Зарплата",
                type = CategoryType.INCOME,
                iconKey = "salary",
                colorHex = "#00897B",
                sortOrder = 0,
            )
        )
    }

    private suspend fun seedAccountsAndTransactions(db: MoneyGridDatabase) {
        val accountDao = db.accountDao()
        val txDao = db.transactionDao()
        val catDao = db.categoryDao()

        val priorId = accountDao.insert(
            AccountEntity(
                name = "Prior", type = AccountType.REGULAR, currency = "BYN",
                initialBalanceMinor = Money.toMinor("2000".toBigDecimal()),
                iconKey = "card", colorHex = "#FFCA28", sortOrder = 0,
            )
        )
        val cashId = accountDao.insert(
            AccountEntity(
                name = "Наличные", type = AccountType.REGULAR, currency = "BYN",
                initialBalanceMinor = Money.toMinor("5".toBigDecimal()),
                iconKey = "wallet", colorHex = "#26A69A", sortOrder = 1,
            )
        )
        val priorUsdId = accountDao.insert(
            AccountEntity(
                name = "Prior USD", type = AccountType.SAVINGS, currency = "USD",
                initialBalanceMinor = Money.toMinor("21000".toBigDecimal()),
                iconKey = "card", colorHex = "#6D4C41", sortOrder = 2,
            )
        )
        accountDao.insert(
            AccountEntity(
                name = "USD", type = AccountType.SAVINGS, currency = "USD",
                initialBalanceMinor = Money.toMinor("28500".toBigDecimal()),
                iconKey = "safe", colorHex = "#33691E", sortOrder = 3,
            )
        )
        accountDao.insert(
            AccountEntity(
                name = "Кредит", type = AccountType.DEBT, currency = "BYN",
                initialBalanceMinor = -Money.toMinor("1500".toBigDecimal()),
                iconKey = "bank", colorHex = "#EF5350", sortOrder = 4,
            )
        )

        val month = java.time.YearMonth.now()
        fun day(n: Int) = month.atDay(n.coerceIn(1, month.lengthOfMonth())).toEpochDay()
        fun minor(text: String) = Money.toMinor(text.toBigDecimal())
        suspend fun category(name: String, parent: String? = null): Long? {
            if (parent == null) return catDao.findTopLevelIdByName(name)
            val parentId = catDao.findTopLevelIdByName(parent) ?: return null
            return catDao.findChildId(name, parentId)
        }
        val food = category("Еда")
        val health = category("Здоровье")
        val bills = category("Оплата")
        val treats = category("Вкусности")
        val salary = category("Зарплата")
        val leisure = category("Досуг")
        val gifts = category("Подарки")
        val transit = category("Общ", "Транспорт")
        val taxi = category("Такси", "Транспорт")
        val taxes = category("Налоги")
        val subs = category("Подписки")

        val txs = listOf(
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(27), accountId = priorId,
                amountMinor = minor("83.42"), currency = "BYN", categoryId = food,
                amount2Minor = minor("83.42"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(26), accountId = priorId,
                amountMinor = minor("64.36"), currency = "BYN", categoryId = health,
                amount2Minor = minor("64.36"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(20), accountId = priorId,
                amountMinor = minor("50"), currency = "BYN", categoryId = bills,
                amount2Minor = minor("50"), currency2 = "BYN", note = "Крестик, икона",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(18), accountId = priorId,
                amountMinor = minor("28.19"), currency = "BYN", categoryId = treats,
                amount2Minor = minor("28.19"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(18), accountId = priorId,
                amountMinor = minor("28.19"), currency = "BYN", categoryId = food,
                amount2Minor = minor("28.19"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.INCOME, dateEpochDay = day(19), accountId = priorUsdId,
                amountMinor = minor("4158"), currency = "USD", categoryId = salary,
                amount2Minor = minor("13860"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.TRANSFER, dateEpochDay = day(19), accountId = priorUsdId,
                amountMinor = minor("740.37"), currency = "USD", toAccountId = priorId,
                amount2Minor = minor("2210"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(17), accountId = priorId,
                amountMinor = minor("34.18"), currency = "BYN", categoryId = leisure,
                amount2Minor = minor("34.18"), currency2 = "BYN", note = "Кино",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(16), accountId = priorId,
                amountMinor = minor("821.81"), currency = "BYN", categoryId = gifts,
                amount2Minor = minor("821.81"), currency2 = "BYN", note = "Монитор",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(15), accountId = priorId,
                amountMinor = minor("1.15"), currency = "BYN", categoryId = transit,
                amount2Minor = minor("1.15"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(14), accountId = priorId,
                amountMinor = minor("2.30"), currency = "BYN", categoryId = transit,
                amount2Minor = minor("2.30"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(12), accountId = priorId,
                amountMinor = minor("47.07"), currency = "BYN", categoryId = taxi,
                amount2Minor = minor("47.07"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(14), accountId = priorId,
                amountMinor = minor("1270.92"), currency = "BYN", categoryId = taxes,
                amount2Minor = minor("1270.92"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(8), accountId = priorId,
                amountMinor = minor("75.72"), currency = "BYN", categoryId = subs,
                amount2Minor = minor("75.72"), currency2 = "BYN",
            ),
            TransactionEntity(
                type = TransactionType.EXPENSE, dateEpochDay = day(5), accountId = cashId,
                amountMinor = minor("12"), currency = "BYN", categoryId = food,
                amount2Minor = minor("12"), currency2 = "BYN",
            ),
        )
        txDao.insertAll(txs)
    }

    private suspend fun seedRates(db: MoneyGridDatabase) {
        val today = LocalDate.now().toEpochDay()
        // Quote units per 1 BYN.
        db.exchangeRateDao().insertAll(
            listOf(
                ExchangeRateEntity(baseCurrency = Money.BASE_CURRENCY, quoteCurrency = "USD", rate = 0.30, dateEpochDay = today),
                ExchangeRateEntity(baseCurrency = Money.BASE_CURRENCY, quoteCurrency = "EUR", rate = 0.28, dateEpochDay = today),
                ExchangeRateEntity(baseCurrency = Money.BASE_CURRENCY, quoteCurrency = "RUB", rate = 27.0, dateEpochDay = today),
                ExchangeRateEntity(baseCurrency = Money.BASE_CURRENCY, quoteCurrency = "GEL", rate = 0.80, dateEpochDay = today),
            )
        )
    }
}
