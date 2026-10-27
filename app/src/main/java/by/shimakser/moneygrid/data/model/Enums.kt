package by.shimakser.moneygrid.data.model

/** Account kind, matching 1Money's "Обычный / Долговой / Накопительный". */
enum class AccountType {
    REGULAR,
    DEBT,
    SAVINGS,
}

/** Operation kind. Transfers carry two amounts (from/to) to support cross-currency moves. */
enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
}

/** Whether a category groups expenses or incomes. */
enum class CategoryType {
    EXPENSE,
    INCOME,
}
