package io.github.yuuarr.flowcast.core

import io.github.yuuarr.flowcast.core.model.Budget
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.GoalDeposit
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class BudgetLevel { OK, WARN, OVER }

data class BudgetStatus(val categoryId: Long, val limit: Long, val spent: Long) {
    val left: Long get() = limit - spent
    val ratio: Float get() = if (limit <= 0) 0f else spent.toFloat() / limit
    val level: BudgetLevel get() = when {
        spent > limit -> BudgetLevel.OVER
        ratio >= 0.8f -> BudgetLevel.WARN
        else -> BudgetLevel.OK
    }
}

data class GoalProgress(
    val saved: Long,
    val remaining: Long,
    /** Average saving per day over the recent window; 0 when there is none. */
    val pacePerDay: Double,
    /** When the goal is reached at the current pace; null when the pace is zero. */
    val eta: LocalDate?,
    /** Saving per month needed to hit the deadline; null without a deadline. */
    val neededPerMonth: Long?,
    /** True without a deadline, or when [eta] is on or before it. */
    val onTrack: Boolean,
)

data class SafeToSpend(
    val cycleEnd: LocalDate,
    val daysLeft: Int,
    /** Money left after bills, goal savings and debts until [cycleEnd]; negative means short. */
    val free: Long,
    val perDay: Long,
    /** [perDay] minus what was spent today; negative means today went over. */
    val leftToday: Long,
)

data class MonthlyAverages(val income: Long, val expense: Long, val months: Int)

/** A decision to test: a new monthly cost (e.g. an instalment), an income change and/or a one-time cost. */
data class Scenario(
    val extraMonthlyExpense: Long = 0,
    val extraMonthlyIncome: Long = 0,
    /** Paid in the first projected month. */
    val oneTimeCost: Long = 0,
    val months: Int = 6,
)

data class MonthPoint(val month: YearMonth, val balance: Long)

data class Projection(
    val baseline: List<MonthPoint>,
    val scenario: List<MonthPoint>,
    /** First month the scenario's balance drops below zero. */
    val firstNegative: YearMonth?,
)

/** Planning maths. Pure and offline: no AI, no I/O. */
object Planning {
    private const val PACE_WINDOW_DAYS = 90L
    private const val MAX_PENDING = 3

    fun budgets(budgets: List<Budget>, monthTxs: List<Tx>): List<BudgetStatus> {
        val spent = Ledger.totalsByCategory(monthTxs, TxType.EXPENSE)
        return budgets.map { BudgetStatus(it.categoryId, it.limit, spent[it.categoryId] ?: 0) }
    }

    /** [day] of [month], or the month's last day when the month is shorter. */
    fun dayIn(month: YearMonth, day: Int): LocalDate = month.atDay(day.coerceIn(1, month.lengthOfMonth()))

    /** The next payday after [today] (exclusive), or the 1st of next month without a payday. */
    fun cycleEnd(today: LocalDate, payday: Int?): LocalDate {
        if (payday == null) return YearMonth.from(today).plusMonths(1).atDay(1)
        val thisMonth = dayIn(YearMonth.from(today), payday)
        return if (thisMonth.isAfter(today)) thisMonth else dayIn(YearMonth.from(today).plusMonths(1), payday)
    }

    /** The last payday on or before [today], or the 1st of this month without a payday. */
    fun cycleStart(today: LocalDate, payday: Int?): LocalDate {
        if (payday == null) return YearMonth.from(today).atDay(1)
        val thisMonth = dayIn(YearMonth.from(today), payday)
        return if (!thisMonth.isAfter(today)) thisMonth else dayIn(YearMonth.from(today).minusMonths(1), payday)
    }

    private fun unposted(r: Recurring, until: YearMonth): Sequence<YearMonth> {
        val first = maxOf(r.start, r.lastPosted?.plusMonths(1) ?: r.start)
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(until) }
    }

    /** Months whose date has come and that the user has not recorded yet (newest [MAX_PENDING]). */
    fun pending(r: Recurring, today: LocalDate): List<YearMonth> {
        if (!r.active) return emptyList()
        return unposted(r, YearMonth.from(today)).filter { !dayIn(it, r.dayOfMonth).isAfter(today) }
            .toList().takeLast(MAX_PENDING)
    }

    /** Dates still to pay before [until] (exclusive), overdue ones included. */
    fun dueBetween(r: Recurring, today: LocalDate, until: LocalDate): List<LocalDate> {
        if (!r.active) return emptyList()
        return unposted(r, YearMonth.from(until)).map { dayIn(it, r.dayOfMonth) }.filter { it.isBefore(until) }.toList()
    }

    fun goal(goal: Goal, deposits: List<GoalDeposit>, today: LocalDate): GoalProgress {
        val mine = deposits.filter { it.goalId == goal.id }
        val saved = mine.sumOf { it.amount }
        val remaining = (goal.target - saved).coerceAtLeast(0)
        val window = ChronoUnit.DAYS.between(goal.createdAt, today).coerceIn(30, PACE_WINDOW_DAYS)
        val from = today.minusDays(window)
        val pace = mine.filter { it.date.isAfter(from) && !it.date.isAfter(today) }.sumOf { it.amount }
            .coerceAtLeast(0).toDouble() / window
        val eta = when {
            remaining == 0L -> today
            pace <= 0.0 -> null
            else -> today.plusDays(kotlin.math.ceil(remaining / pace).toLong())
        }
        val needed = goal.deadline?.let { deadline ->
            val months = ChronoUnit.MONTHS.between(today, deadline).let { m ->
                if (today.plusMonths(m).isBefore(deadline)) m + 1 else m
            }.coerceAtLeast(1)
            (remaining + months - 1) / months
        }
        val onTrack = goal.deadline == null || (eta != null && !eta.isAfter(goal.deadline))
        return GoalProgress(saved, remaining, pace, eta, needed, onTrack)
    }

    /**
     * How much can be spent per day until the next payday without touching money that is already
     * spoken for: [bills] (unpaid recurring costs), [goalReserve] and [debtsDue] before that day.
     * [balanceNow] already includes today's spending, so it is added back for the per-day split.
     */
    fun safeToSpend(
        balanceNow: Long, spentToday: Long, today: LocalDate, payday: Int?,
        bills: Long, goalReserve: Long, debtsDue: Long,
    ): SafeToSpend {
        val end = cycleEnd(today, payday)
        val days = ChronoUnit.DAYS.between(today, end).toInt().coerceAtLeast(1)
        val free = balanceNow + spentToday - bills - goalReserve - debtsDue
        val perDay = if (free <= 0) 0 else free / days
        return SafeToSpend(end, days, free, perDay, perDay - spentToday)
    }

    /** Average income and spending of the last three full months that have any transactions. */
    fun monthlyAverages(txs: List<Tx>, today: LocalDate): MonthlyAverages {
        val now = YearMonth.from(today)
        val window = (1L..3L).map { now.minusMonths(it) }.toSet()
        val inWindow = txs.filter { YearMonth.from(it.occurredAt) in window }
        val months = inWindow.map { YearMonth.from(it.occurredAt) }.distinct().size.coerceAtLeast(1)
        return MonthlyAverages(
            Ledger.total(inWindow, TxType.INCOME) / months,
            Ledger.total(inWindow, TxType.EXPENSE) / months,
            months,
        )
    }

    /** Average monthly spending per category id over the same window as [monthlyAverages]. */
    fun categoryAverages(txs: List<Tx>, today: LocalDate): Map<Long, Long> {
        val now = YearMonth.from(today)
        val window = (1L..3L).map { now.minusMonths(it) }.toSet()
        val inWindow = txs.filter { YearMonth.from(it.occurredAt) in window }
        val months = inWindow.map { YearMonth.from(it.occurredAt) }.distinct().size.coerceAtLeast(1)
        return inWindow.filter { it.type == TxType.EXPENSE && !it.isAdjustment && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, l) -> l.sumOf { it.amount } / months }
    }

    /** Month-end balances for the coming months, with and without the [scenario]. */
    fun whatIf(startBalance: Long, averages: MonthlyAverages, today: LocalDate, scenario: Scenario): Projection {
        val first = YearMonth.from(today).plusMonths(1)
        val net = averages.income - averages.expense
        var base = startBalance
        var test = startBalance
        val baseline = mutableListOf<MonthPoint>()
        val changed = mutableListOf<MonthPoint>()
        repeat(scenario.months.coerceIn(1, 60)) { i ->
            val month = first.plusMonths(i.toLong())
            base += net
            test += net + scenario.extraMonthlyIncome - scenario.extraMonthlyExpense - if (i == 0) scenario.oneTimeCost else 0
            baseline += MonthPoint(month, base)
            changed += MonthPoint(month, test)
        }
        return Projection(baseline, changed, changed.firstOrNull { it.balance < 0 }?.month)
    }
}
