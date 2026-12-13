package io.github.yuuarr.flowcast.ui

import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.history.HistoryViewModel
import io.github.yuuarr.flowcast.ui.home.HomeViewModel
import io.github.yuuarr.flowcast.ui.tx.TxEditViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ViewModelTest {
    private lateinit var t: TestDb

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        t = TestDb()
        t.seed()
    }

    @After
    fun tearDown() {
        t.close()
        Dispatchers.resetMain()
    }

    /** Room answers on its own thread, so wait in real time (not the test's virtual time). */
    private suspend fun <T> Flow<T>.await(predicate: (T) -> Boolean): T =
        withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { first(predicate) } }

    private suspend fun expense(amount: Long, wallet: Long, category: Long, at: LocalDateTime) =
        t.repo.saveTx(Tx(0, TxType.EXPENSE, amount, wallet, null, category, "", null, at, TxSource.MANUAL))

    @Test
    fun save_rejects_unparseable_amount() = runTest {
        val vm = TxEditViewModel(t.repo, t.clock, txId = null)
        vm.state.await { it.wallets.isNotEmpty() }
        vm.setAmount("lima belas")
        vm.save()
        assertEquals("Nominal tidak valid. Contoh: 15000, 15rb, 1,5jt", vm.state.value.error)
        assertTrue(t.repo.allTransactions().isEmpty())

        vm.setAmount("15rb")
        vm.save()
        assertNull(vm.state.value.error)
        vm.state.await { it.saved }
        val saved = t.repo.allTransactions().single()
        assertEquals(15_000, saved.amount)
        assertEquals(t.now, saved.occurredAt)
    }

    @Test
    fun transfer_requires_two_different_wallets() = runTest {
        val vm = TxEditViewModel(t.repo, t.clock, txId = null)
        vm.state.await { it.wallets.isNotEmpty() }
        vm.setType(TxType.TRANSFER)
        vm.setAmount("50rb")
        vm.setWallet(t.wallet("Bank"))
        vm.setToWallet(t.wallet("Bank"))
        vm.save()
        assertEquals("Pilih dua dompet yang berbeda", vm.state.value.error)
        assertTrue(t.repo.allTransactions().isEmpty())

        vm.setToWallet(t.wallet("DANA"))
        vm.save()
        vm.state.await { it.saved }
        val saved = t.repo.allTransactions().single()
        assertEquals(TxType.TRANSFER, saved.type)
        assertNull(saved.categoryId)
    }

    @Test
    fun home_month_total_counts_expenses_only() = runTest {
        val cash = t.wallet("Tunai")
        expense(15_000, cash, t.category("Makan"), t.now.minusHours(2))
        expense(99_000, cash, t.category("Makan"), t.now.minusMonths(1)) // last month
        t.repo.saveTx(Tx(0, TxType.TRANSFER, 40_000, cash, t.wallet("DANA"), null, "", null, t.now, TxSource.MANUAL))
        t.repo.adjustBalance(cash, actualBalance = 500_000, at = t.now)

        val vm = HomeViewModel(t.repo, t.clock)
        val state = vm.state.await { it.recent.size == 3 }
        assertEquals(15_000, state.monthExpense)
        assertEquals("Desember 2026", state.monthLabel)
        assertEquals(500_000, state.wallets.single { it.name == "Tunai" }.balance)
        assertEquals(40_000, state.wallets.single { it.name == "DANA" }.balance)
    }

    @Test
    fun history_filters_by_wallet_and_category() = runTest {
        val cash = t.wallet("Tunai")
        val dana = t.wallet("DANA")
        expense(10_000, cash, t.category("Makan"), t.now)
        expense(20_000, dana, t.category("Makan"), t.now)
        expense(30_000, dana, t.category("Transportasi"), t.now)

        val vm = HistoryViewModel(t.repo, t.clock)
        vm.state.await { it.items.size == 3 }
        vm.filterWallet(dana)
        assertEquals(listOf(20_000L, 30_000L), vm.state.await { it.items.size == 2 }.items.map { it.amount }.sorted())
        vm.filterCategory(t.category("Makan"))
        assertEquals(listOf(20_000L), vm.state.await { it.items.size == 1 }.items.map { it.amount })
        vm.setMonth(YearMonth.of(2026, 11))
        assertTrue(vm.state.await { it.month == YearMonth.of(2026, 11) }.items.isEmpty())
    }

    @Test
    fun archived_wallet_is_listed_and_can_come_back() = runTest {
        val vm = io.github.yuuarr.flowcast.ui.wallet.WalletViewModel(t.repo, t.clock)
        val bank = vm.state.awaitReal { it.items.size == 3 }.items.single { it.wallet.name == "Bank" }.wallet
        vm.archive(bank)
        var s = vm.state.awaitReal { it.archived.size == 1 }
        assertEquals(listOf("Tunai", "DANA"), s.items.map { it.wallet.name })
        assertEquals("Bank", s.archived.single().wallet.name)
        vm.unarchive(s.archived.single().wallet)
        s = vm.state.awaitReal { it.archived.isEmpty() }
        assertEquals(3, s.items.size)
    }

    @Test
    fun detail_shows_every_field_of_a_transaction() = runTest {
        val dana = t.wallet("DANA")
        val id = t.repo.saveTx(Tx(0, TxType.EXPENSE, 25_000, dana, null, t.category("Makan"), "nasi padang + es teh",
            "Makan siang", LocalDateTime.of(2026, 12, 9, 12, 30), TxSource.AI_PHOTO))
        val vm = io.github.yuuarr.flowcast.ui.tx.TxDetailViewModel(t.repo, id)
        val d = vm.state.awaitReal { it.detail != null }.detail!!
        assertEquals("Makan siang", d.title)
        assertEquals("-Rp25.000", d.amountLabel)
        assertEquals("Pengeluaran", d.typeLabel)
        assertEquals("Makan", d.category)
        assertEquals("DANA", d.wallet)
        assertEquals("nasi padang + es teh", d.details)
        assertEquals("9 Des 2026, 12:30", d.dateLabel)
        assertEquals("Foto + AI", d.sourceLabel)

        vm.delete()
        assertTrue(vm.state.awaitReal { it.deleted }.deleted)
        assertNull(t.repo.tx(id))
    }

    @Test
    fun search_finds_any_month_by_name_detail_or_amount() = runTest {
        val dana = t.wallet("DANA")
        t.repo.saveTx(Tx(0, TxType.EXPENSE, 32_000, dana, null, t.category("Makan"), "nasi padang", "Makan siang",
            LocalDateTime.of(2026, 10, 3, 12, 0), TxSource.MANUAL))
        t.repo.saveTx(Tx(0, TxType.EXPENSE, 18_000, dana, null, t.category("Minuman & Jajan"), "", "Kopi",
            LocalDateTime.of(2026, 12, 8, 9, 0), TxSource.MANUAL))
        val vm = HistoryViewModel(t.repo, t.clock)
        vm.setQuery("padang")
        assertEquals(listOf("Makan siang"), vm.state.await { it.query == "padang" && it.items.isNotEmpty() }.items.map { it.title })
        vm.setQuery("18rb")
        assertEquals(listOf("Kopi"), vm.state.await { it.query == "18rb" && it.items.isNotEmpty() }.items.map { it.title })
        vm.setQuery("")
        val month = vm.state.await { it.query.isEmpty() && it.items.size == 1 }
        assertEquals(mapOf(java.time.LocalDate.of(2026, 12, 8) to 18_000L), month.dailyExpense)
        vm.selectDay(java.time.LocalDate.of(2026, 12, 8))
        assertEquals(1, vm.state.await { it.day != null }.items.size)
        vm.selectDay(java.time.LocalDate.of(2026, 12, 9))
        assertTrue(vm.state.await { it.day == java.time.LocalDate.of(2026, 12, 9) }.items.isEmpty())
    }

    @Test
    fun entry_quick_amounts_and_recent_names() = runTest {
        expense(25_000, t.wallet("DANA"), t.category("Makan"), t.now.minusDays(1))
        t.repo.saveTx(Tx(0, TxType.EXPENSE, 18_000, t.wallet("DANA"), null, t.category("Minuman & Jajan"), "", "Kopi susu",
            t.now.minusDays(2), TxSource.MANUAL))
        t.repo.saveTx(Tx(0, TxType.EXPENSE, 12_000, t.wallet("Tunai"), null, t.category("Transportasi"), "", "Ojek",
            t.now.minusDays(1), TxSource.MANUAL))
        t.repo.saveTx(Tx(0, TxType.INCOME, 1_000_000, t.wallet("Bank"), null, t.category("Gaji/Uang Saku"), "", "Uang saku",
            t.now.minusDays(3), TxSource.MANUAL))
        val vm = TxEditViewModel(t.repo, t.clock, txId = null)
        // Newest first, this type only, no duplicates.
        assertEquals(listOf("Ojek", "Kopi susu"), vm.state.await { it.recent.isNotEmpty() }.recent.map { it.name })

        vm.addAmount(10_000)
        vm.addAmount(5_000)
        assertEquals("15.000", vm.state.value.amountText)
        vm.setAmount("1,5jt")
        vm.addAmount(50_000)
        assertEquals("1.550.000", vm.state.value.amountText)

        // Picking a recent name also picks its last category and wallet.
        vm.useRecent(vm.state.value.recent.first { it.name == "Kopi susu" })
        assertEquals("Kopi susu", vm.state.value.merchant)
        assertEquals(t.category("Minuman & Jajan"), vm.state.value.categoryId)
        assertEquals(t.wallet("DANA"), vm.state.value.walletId)

        vm.setType(TxType.INCOME)
        assertEquals(listOf("Uang saku"), vm.state.value.recent.map { it.name })
    }

    @Test
    fun ask_ai_gets_the_plan_even_without_transactions() = runTest {
        val fake = io.github.yuuarr.flowcast.core.ai.FakeAiProvider(reply = "Aman, sisa jatah cukup.")
        val vm = io.github.yuuarr.flowcast.ui.ask.AskViewModel(t.repo, { fake }, kotlinx.coroutines.flow.flowOf(true), {}, t.clock,
            plan = { "Batas aman belanja hari ini: Rp30.000" })
        vm.setQuestion("Amankah beli sepatu 400rb?")
        vm.ask()
        assertEquals("Aman, sisa jatah cukup.", vm.state.await { it.answer != null }.answer)
        assertEquals("Batas aman belanja hari ini: Rp30.000", fake.contexts.single().plan)
    }
}
