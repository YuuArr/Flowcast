package io.github.yuuarr.flowcast.ui.ask

import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.FakeAiProvider
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.TestDb
import io.github.yuuarr.flowcast.ui.awaitReal
import io.github.yuuarr.flowcast.ui.summary.SummaryViewModel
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
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AskViewModelTest {
    private lateinit var t: TestDb
    private val fake = FakeAiProvider(reply = "Kamu paling banyak jajan.")
    private val ack = MutableStateFlow(true)

    @Before fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        t = TestDb()
        t.seed()
    }

    @After fun tearDown() { t.close(); Dispatchers.resetMain() }

    private suspend fun expense(amount: Long, at: LocalDateTime) = t.repo.saveTx(
        Tx(0, TxType.EXPENSE, amount, t.wallet("Tunai"), null, t.category("Makan"), "", null, at, TxSource.MANUAL),
    )

    private fun askVm() = AskViewModel(t.repo, { fake }, ack, { ack.value = true }, t.clock)

    @Test fun ask_sends_only_period_rows() = runTest {
        expense(10_000, LocalDateTime.of(2026, 12, 8, 9, 0))   // this week (Mon 7 Dec – Wed 9 Dec)
        expense(20_000, LocalDateTime.of(2026, 12, 2, 9, 0))   // this month, last week
        expense(40_000, LocalDateTime.of(2026, 11, 20, 9, 0))  // last month
        val vm = askVm()

        vm.setPeriod(AskPeriod.THIS_WEEK); vm.setQuestion("Berapa pengeluaranku?"); vm.ask()
        vm.state.awaitReal { it.answer != null }
        assertEquals(listOf(10_000L), fake.answeredTxs.last().map { it.amount })

        vm.setPeriod(AskPeriod.THIS_MONTH); vm.ask()
        vm.state.awaitReal { !it.busy && fake.answeredTxs.size == 2 }
        assertEquals(setOf(10_000L, 20_000L), fake.answeredTxs.last().map { it.amount }.toSet())

        vm.setPeriod(AskPeriod.LAST_MONTH); vm.ask()
        vm.state.awaitReal { !it.busy && fake.answeredTxs.size == 3 }
        assertEquals(listOf(40_000L), fake.answeredTxs.last().map { it.amount })
        assertEquals("Kamu paling banyak jajan.", vm.state.value.answer)
    }

    @Test fun empty_period_answers_locally() = runTest {
        val vm = askVm()
        vm.setQuestion("Berapa pengeluaranku?"); vm.ask()
        vm.state.awaitReal { it.answer != null }
        assertEquals("Belum ada transaksi di periode ini.", vm.state.value.answer)
        assertTrue(fake.answeredTxs.isEmpty())
    }

    @Test fun summary_shows_numbers_when_insight_fails() = runTest {
        expense(15_000, LocalDateTime.of(2026, 12, 3, 12, 0))
        fake.error = AiError.RateLimited
        val vm = SummaryViewModel(t.repo, { fake }, ack, t.clock)
        vm.loadInsight()
        val s = vm.state.awaitReal { it.summary != null && it.insight != null }
        assertEquals(15_000L, s.summary!!.totalExpense)
        assertEquals("Insight AI tidak tersedia", s.insight)
    }

    @Test fun history_has_six_months_with_totals() = runTest {
        expense(15_000, LocalDateTime.of(2026, 12, 3, 12, 0))
        expense(40_000, LocalDateTime.of(2026, 10, 3, 12, 0))
        expense(99_000, LocalDateTime.of(2026, 5, 31, 12, 0)) // 7 months back: outside the chart
        val vm = SummaryViewModel(t.repo, { fake }, ack, t.clock)
        val s = vm.state.awaitReal { it.history.size == 6 && it.summary?.totalExpense == 15_000L }
        assertEquals(java.time.YearMonth.of(2026, 7), s.history.first().month)
        assertEquals(listOf(0L, 0L, 0L, 40_000L, 0L, 15_000L), s.history.map { it.expense })
    }
}
