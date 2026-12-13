package io.github.yuuarr.flowcast.core

import io.github.yuuarr.flowcast.core.model.Budget
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.GoalDeposit
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PlanningTest {
    private val today = LocalDate.of(2026, 12, 13)
    private fun spend(amount: Long, cat: Long, date: LocalDate = today, adj: Boolean = false) =
        Tx(0, TxType.EXPENSE, amount, 1, null, cat, "", null, date.atTime(12, 0), TxSource.MANUAL, adj)
    private fun income(amount: Long, date: LocalDate) =
        Tx(0, TxType.INCOME, amount, 1, null, 9, "", null, date.atTime(8, 0), TxSource.MANUAL)

    @Test fun budget_status_levels() {
        val s = Planning.budgets(
            listOf(Budget(1, 100_000), Budget(2, 50_000), Budget(3, 10_000)),
            listOf(spend(70_000, 1), spend(45_000, 2), spend(12_000, 3), spend(999_000, 3, adj = true)),
        ).associateBy { it.categoryId }
        assertEquals(BudgetLevel.OK, s[1]!!.level); assertEquals(30_000L, s[1]!!.left)
        assertEquals(BudgetLevel.WARN, s[2]!!.level)
        assertEquals(BudgetLevel.OVER, s[3]!!.level); assertEquals(-2_000L, s[3]!!.left)
    }

    @Test fun cycle_ends_at_next_payday_or_month_end() {
        assertEquals(LocalDate.of(2027, 1, 5), Planning.cycleEnd(today, payday = 5))
        assertEquals(LocalDate.of(2026, 12, 20), Planning.cycleEnd(today, payday = 20))
        // Payday today: the new money just came, so the cycle runs to next month's payday.
        assertEquals(LocalDate.of(2027, 1, 13), Planning.cycleEnd(today, payday = 13))
        assertEquals(LocalDate.of(2027, 1, 1), Planning.cycleEnd(today, payday = null))
        // Day 31 in a short month falls on the month's last day.
        assertEquals(LocalDate.of(2027, 2, 28), Planning.cycleEnd(LocalDate.of(2027, 2, 1), payday = 31))
        assertEquals(LocalDate.of(2026, 12, 5), Planning.cycleStart(today, payday = 5))
        assertEquals(LocalDate.of(2026, 12, 1), Planning.cycleStart(today, payday = null))
    }

    private fun kos(lastPosted: YearMonth?, day: Int = 20) =
        Recurring(1, "Kos", TxType.EXPENSE, 800_000, 1, 7, day, YearMonth.of(2026, 10), lastPosted)

    @Test fun recurring_pending_and_upcoming() {
        // Posted for November; December's bill (20th) not yet due.
        val r = kos(YearMonth.of(2026, 11))
        assertTrue(Planning.pending(r, today).isEmpty())
        assertEquals(listOf(LocalDate.of(2026, 12, 20)), Planning.dueBetween(r, today, LocalDate.of(2027, 1, 5)))
        // Day 10 already passed this month and not posted: pending now, and January's 10th is not before Jan 5.
        val early = kos(YearMonth.of(2026, 11), day = 10)
        assertEquals(listOf(YearMonth.of(2026, 12)), Planning.pending(early, today))
        assertEquals(listOf(LocalDate.of(2026, 12, 10)), Planning.dueBetween(early, today, LocalDate.of(2027, 1, 5)))
        // Never posted since October: at most 3 months shown.
        assertEquals(3, Planning.pending(kos(null, day = 1), today).size)
        assertTrue(Planning.pending(r.copy(active = false), today).isEmpty())
    }

    @Test fun goal_eta_from_actual_pace() {
        val goal = Goal(1, "Laptop", 3_000_000, deadline = LocalDate.of(2027, 6, 13), createdAt = LocalDate.of(2026, 9, 14))
        // 900rb over the last 90 days = 10rb/day; 1,5jt left = 150 days.
        val deposits = listOf(
            GoalDeposit(1, 1, 600_000, LocalDate.of(2026, 9, 1)),
            GoalDeposit(2, 1, 300_000, LocalDate.of(2026, 10, 1)),
            GoalDeposit(3, 1, 300_000, LocalDate.of(2026, 11, 1)),
            GoalDeposit(4, 1, 300_000, LocalDate.of(2026, 12, 1)),
        )
        val p = Planning.goal(goal, deposits, today)
        assertEquals(1_500_000L, p.saved)
        assertEquals(1_500_000L, p.remaining)
        assertEquals(today.plusDays(150), p.eta)
        assertEquals(250_000L, p.neededPerMonth) // 6 months to the deadline
        assertTrue(p.onTrack)
        assertNull(Planning.goal(goal, emptyList(), today).eta)
        assertEquals(today, Planning.goal(goal.copy(target = 1_000_000), deposits, today).eta)
    }

    @Test fun safe_to_spend_until_payday() {
        // Balance now 1.000.000 after spending 20rb today; payday 5 Jan: 23 days left (13 Dec..4 Jan).
        val r = Planning.safeToSpend(
            balanceNow = 1_000_000, spentToday = 20_000, today = today, payday = 5,
            bills = 300_000, goalReserve = 100_000, debtsDue = 50_000,
        )
        assertEquals(LocalDate.of(2027, 1, 5), r.cycleEnd)
        assertEquals(23, r.daysLeft)
        assertEquals(570_000L, r.free) // 1.020.000 - 450.000
        assertEquals(24_782L, r.perDay)
        assertEquals(4_782L, r.leftToday)
        val broke = Planning.safeToSpend(100_000, 0, today, 5, bills = 300_000, goalReserve = 0, debtsDue = 0)
        assertEquals(0L, broke.perDay)
        assertEquals(-200_000L, broke.free)
    }

    @Test fun what_if_projects_months_ahead() {
        val history = listOf(
            income(3_000_000, LocalDate.of(2026, 9, 1)), spend(2_500_000, 1, LocalDate.of(2026, 9, 10)),
            income(3_000_000, LocalDate.of(2026, 10, 1)), spend(2_500_000, 1, LocalDate.of(2026, 10, 10)),
            income(3_000_000, LocalDate.of(2026, 11, 1)), spend(2_500_000, 1, LocalDate.of(2026, 11, 10)),
            spend(9_999_999, 1, LocalDate.of(2026, 12, 2)), // this month: not a full month, ignored
        )
        val avg = Planning.monthlyAverages(history, today)
        assertEquals(3_000_000L, avg.income); assertEquals(2_500_000L, avg.expense); assertEquals(3, avg.months)

        val p = Planning.whatIf(
            startBalance = 2_000_000, averages = avg, today = today,
            scenario = Scenario(extraMonthlyExpense = 1_500_000, months = 6),
        )
        assertEquals(6, p.scenario.size)
        assertEquals(YearMonth.of(2027, 1), p.scenario.first().month)
        assertEquals(2_500_000L, p.baseline.first().balance)    // +500rb
        assertEquals(1_000_000L, p.scenario.first().balance)    // -1jt
        assertEquals(YearMonth.of(2027, 3), p.firstNegative)    // 1jt, 0, -1jt
        assertEquals(-4_000_000L, p.scenario.last().balance)
        val ok = Planning.whatIf(2_000_000, avg, today, Scenario(oneTimeCost = 1_000_000, months = 3))
        assertNull(ok.firstNegative)
        assertEquals(2_500_000L, ok.scenario.last().balance)
    }

    @Test
    fun category_averages_use_last_three_full_months() {
        fun tx(cat: Long, amount: Long, month: Int) =
            Tx(0, TxType.EXPENSE, amount, 1, null, cat, "", null, java.time.LocalDateTime.of(2026, month, 10, 12, 0), TxSource.MANUAL)
        val txs = listOf(tx(1, 600_000, 9), tx(1, 500_000, 10), tx(2, 90_000, 10), tx(1, 400_000, 11), tx(1, 999_999, 12), tx(1, 1, 8))
        assertEquals(mapOf(1L to 500_000L, 2L to 30_000L), Planning.categoryAverages(txs, java.time.LocalDate.of(2026, 12, 13)))
    }
}
