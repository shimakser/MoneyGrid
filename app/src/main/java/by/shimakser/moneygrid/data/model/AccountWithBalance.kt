package by.shimakser.moneygrid.data.model

import by.shimakser.moneygrid.data.local.entity.AccountEntity

/**
 * An account together with its current balance (in the account's own currency),
 * computed from its opening balance plus all operations that touch it.
 */
data class AccountWithBalance(
    val account: AccountEntity,
    val balanceMinor: Long,
)
