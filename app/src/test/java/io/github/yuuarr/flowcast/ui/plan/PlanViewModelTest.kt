package io.github.yuuarr.flowcast.ui.plan

import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.TestDb
import io.github.yuuarr.flowcast.ui.awaitReal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlanViewModelTest {
    private lateinit var t: TestDb
    private val payday = MutableStateFlow<Int?>(5)

    @Before fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        t = TestDb()
        t.seed()
    }

    @After fun tearDown() { t.close(); Dispatchers.resetMain() }

    private fun vm() = PlanViewModel(t.repo, payday, { payday.value = it }, t.clock)

    @Test fun safe_to_spend_counts_bills_goals_savings_and_debts() = runTest {
        // Today is 9 Dec 2026; payday the 5th, so the money must last until 5 Jan (27 days).
        val bank = t.wallet("Bank")
        t.repo.saveTx(Tx(0, TxType.INCOME, 2_000_000, bank, null, t.category("Gaji/Uang Saku"), "", null,
            LocalDate.of(2026, 12, 1).atTime(8, 0), TxSource.MANUAL))
        t.repo.saveTx(Tx(0, TxType.EXPENSE, 20_000, bank, null, t.category("Makan"), "", null, t.now, TxSource.MANUAL))
        t.repo.saveRecurring(Recurring(0, "Kos", TxType.EXPENSE, 800_000, bank, t.category("Kos/Rumah"), 20, YearMonth.of(2026, 12), null))
        val goal = t.repo.saveGoal(Goal(0, "Laptop", 3_000_000, LocalDate.of(2027, 6, 9), LocalDate.of(2026, 12, 1)))
        t.repo.deposit(goal, 100_000, LocalDate.of(2026, 12, 6))
        t.repo.saveDebt(Debt(0, "Budi", DebtKind.OWE, 50_000, "", LocalDate.of(2027, 1, 1), false, LocalDate.of(2026, 12, 1)))
        t.repo.saveDebt(Debt(0, "Cici", DebtKind.LENT, 70_000, "", LocalDate.of(2026, 12, 20), false, LocalDate.of(2026, 12, 1)))

        val s = vm().state.awaitReal { it.safe != null && it.goals.isNotEmpty() && it.debts.size == 2 && it.recurring.isNotEmpty() }
        val safe = s.safe!!
        assertEquals(LocalDate.of(2027, 1, 5), safe.cycleEnd)
        assertEquals(27, safe.daysLeft)
        assertEquals(800_000L, s.reserved.bills)
        assertEquals(383_334L, s.reserved.goalPlan)   // 2,9jt over 6 months, minus 100rb already saved this cycle
        assertEquals(100_000L, s.reserved.savedInGoals)
        assertEquals(50_000L, s.reserved.debts)       // only what I owe
        assertEquals(666_666L, safe.free)
        assertEquals(24_691L, safe.perDay)
        assertEquals(4_691L, safe.leftToday)
    }

    @Test fun pending_bill_can_be_recorded_or_skipped() = runTest {
        val bank = t.wallet("Bank")
        t.repo.saveRecurring(Recurring(0, "Pulsa", TxType.EXPENSE, 50_000, bank, t.category("Pulsa & Internet"), 5, YearMonth.of(2026, 12), null))
        t.repo.saveRecurring(Recurring(0, "Spotify", TxType.EXPENSE, 55_000, bank, t.category("Hiburan"), 1, YearMonth.of(2026, 12), null))
        val vm = vm()
        val s = vm.state.awaitReal { it.pending.size == 2 }
        vm.post(s.pending.single { it.recurring.name == "Pulsa" })
        vm.skip(s.pending.single { it.recurring.name == "Spotify" })
        vm.state.awaitReal { it.pending.isEmpty() }
        assertEquals(listOf(50_000L), t.repo.allTransactions().map { it.amount })
    }

    @Test fun forms_reject_bad_amounts() = runTest {
        val vm = vm()
        vm.state.awaitReal { it.categories.isNotEmpty() }
        assertTrue(!vm.addGoal("Laptop", "abc", null))
        assertTrue(vm.state.value.error!!.isNotEmpty())
        assertTrue(vm.addGoal("Laptop", "8jt", null))
        vm.state.awaitReal { it.goals.size == 1 }
        assertEquals(8_000_000L, vm.state.value.goals.single().goal.target)
    }
}
