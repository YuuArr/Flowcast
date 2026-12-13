package io.github.yuuarr.flowcast.data

import io.github.yuuarr.flowcast.core.io.Backup
import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.TestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
class PlanRepoTest {
    private val t = TestDb()

    @After fun tearDown() = t.close()

    @Test fun posting_a_bill_records_the_expense_and_marks_the_month() = runTest {
        t.seed()
        val id = t.repo.saveRecurring(
            Recurring(0, "Kos", TxType.EXPENSE, 800_000, t.wallet("Bank"), t.category("Kos/Rumah"), 5, YearMonth.of(2026, 12), null),
        )
        val r = t.repo.recurring().first().single { it.id == id }
        t.repo.postRecurring(r, YearMonth.of(2026, 12), t.now)
        val tx = t.repo.allTransactions().single()
        assertEquals(800_000L, tx.amount)
        assertEquals("Kos", tx.merchant)
        assertEquals(YearMonth.of(2026, 12), t.repo.recurring().first().single().lastPosted)
        // Skipping an older month never moves lastPosted backwards.
        t.repo.skipRecurring(t.repo.recurring().first().single(), YearMonth.of(2026, 11))
        assertEquals(YearMonth.of(2026, 12), t.repo.recurring().first().single().lastPosted)
    }

    @Test fun budgets_set_and_clear() = runTest {
        t.seed()
        t.repo.setBudget(t.category("Makan"), 800_000)
        assertEquals(800_000L, t.repo.budgets().first().single().limit)
        t.repo.setBudget(t.category("Makan"), 0)
        assertTrue(t.repo.budgets().first().isEmpty())
    }

    @Test fun backup_restore_keeps_plans() = runTest {
        t.seed()
        t.repo.setBudget(t.category("Makan"), 800_000)
        val goal = t.repo.saveGoal(Goal(0, "Laptop", 8_000_000, null, LocalDate.of(2026, 12, 1)))
        t.repo.deposit(goal, 250_000, LocalDate.of(2026, 12, 2))
        t.repo.saveDebt(Debt(0, "Andi", DebtKind.LENT, 50_000, "", null, false, LocalDate.of(2026, 12, 1)))
        val backup = Backup.encode(t.repo.snapshot())
        t.repo.deleteGoal(goal)
        t.repo.restore(Backup.decode(backup).getOrThrow())
        val plans = t.repo.snapshot().plans
        assertEquals(1, plans.goals.size)
        assertEquals(250_000L, plans.deposits.single().amount)
        assertEquals(1, plans.budgets.size)
        assertEquals("Andi", plans.debts.single().person)
    }
}
