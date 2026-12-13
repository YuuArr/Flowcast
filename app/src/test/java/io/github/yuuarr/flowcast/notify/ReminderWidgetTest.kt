package io.github.yuuarr.flowcast.notify

import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.TestDb
import io.github.yuuarr.flowcast.ui.plan.loadPlan
import io.github.yuuarr.flowcast.widget.widgetText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
class ReminderWidgetTest {
    private lateinit var t: TestDb

    @Before fun setUp() = runBlocking { t = TestDb(); t.seed() }
    @After fun tearDown() = t.close()

    @Test
    fun reminder_reads_todays_records_bills_and_debts() = runBlocking {
        val bank = t.wallet("Bank")
        // 9 Dec 2026: nothing recorded, the Kos bill (day 5) is waiting, a debt is due tomorrow.
        t.repo.saveRecurring(Recurring(0, "Kos", TxType.EXPENSE, 700_000, bank, null, 5, YearMonth.of(2026, 7), YearMonth.of(2026, 11)))
        t.repo.saveDebt(Debt(0, "Dimas", DebtKind.OWE, 150_000, "", LocalDate.of(2026, 12, 10), false, LocalDate.of(2026, 12, 1)))
        t.repo.saveDebt(Debt(0, "Ayu", DebtKind.LENT, 50_000, "", LocalDate.of(2026, 12, 9), false, LocalDate.of(2026, 12, 1)))
        t.repo.saveDebt(Debt(0, "Bima", DebtKind.OWE, 10_000, "", LocalDate.of(2026, 12, 20), false, LocalDate.of(2026, 12, 1)))

        val m = reminderMessage(t.repo, null, t.now)!!
        assertEquals("Belum ada catatan hari ini", m.title)
        assertEquals("Tagihan menunggu dicatat: Kos Rp700.000. Utang ke Dimas Rp150.000 jatuh tempo besok.", m.body)
    }

    @Test
    fun no_reminder_when_recorded_and_nothing_due() = runBlocking {
        t.repo.saveTx(Tx(0, TxType.EXPENSE, 10_000, t.wallet("Tunai"), null, t.category("Makan"), "", "Sarapan",
            t.now.minusHours(2), TxSource.MANUAL))
        assertNull(reminderMessage(t.repo, null, t.now))
    }

    @Test
    fun widget_shows_safe_amount_or_hides_it() = runBlocking {
        t.repo.adjustBalance(t.wallet("Bank"), 1_000_000, t.now.minusDays(30))
        val plan = loadPlan(t.repo, 25, t.now.toLocalDate())
        val shown = widgetText(plan, masked = false)
        // 1.000.000 until 25 Dec (16 days left): 62.500 per day.
        assertEquals("Rp62.500", shown.amount)
        assertEquals("Rp62.500/hari · 16 hari lagi", shown.sub)
        assertEquals("Rp•••••", widgetText(plan, masked = true).amount)
        assertEquals("Rp—", widgetText(null, masked = false).amount)
    }
}
