package io.github.yuuarr.flowcast.core.model

import java.time.LocalDate
import java.time.YearMonth

/** Monthly spending limit for one expense category (whole Rupiah). */
data class Budget(val categoryId: Long, val limit: Long)

/**
 * A bill or income that repeats every month on [dayOfMonth] (31 means the month's last day).
 * Each month becomes a draft the user confirms; [lastPosted] is the latest month already recorded.
 */
data class Recurring(
    val id: Long,
    val name: String,
    val type: TxType,
    val amount: Long,
    val walletId: Long,
    val categoryId: Long?,
    val dayOfMonth: Int,
    /** First month it applies to. */
    val start: YearMonth,
    val lastPosted: YearMonth?,
    val active: Boolean = true,
)

/** Something the user saves for. Money set aside is tracked as [GoalDeposit]s, not as wallet transactions. */
data class Goal(
    val id: Long,
    val name: String,
    val target: Long,
    val deadline: LocalDate?,
    val createdAt: LocalDate,
)

/** Money put toward (positive) or taken back from (negative) a goal. */
data class GoalDeposit(val id: Long, val goalId: Long, val amount: Long, val date: LocalDate)

enum class DebtKind {
    /** I owe someone. */
    OWE,
    /** Someone owes me. */
    LENT,
}

data class Debt(
    val id: Long,
    val person: String,
    val kind: DebtKind,
    val amount: Long,
    val note: String,
    val due: LocalDate?,
    val settled: Boolean,
    val createdAt: LocalDate,
)
