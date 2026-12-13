package io.github.yuuarr.flowcast.notify

import io.github.yuuarr.flowcast.core.ai.FakeAiProvider
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.TestDb
import io.github.yuuarr.flowcast.ui.awaitReal
import io.github.yuuarr.flowcast.ui.entry.EntryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PaymentNotificationsTest {
    private lateinit var t: TestDb

    @Before fun setUp() = runTest { Dispatchers.setMain(UnconfinedTestDispatcher()); t = TestDb(); t.seed() }
    @After fun tearDown() { t.close(); Dispatchers.resetMain() }

    private val at = LocalDateTime.of(2026, 12, 9, 7, 41, 12)

    @Test
    fun same_notification_twice_is_kept_once_and_promos_are_skipped() = runTest {
        val first = PaymentNotifications.draft("DANA", "Pembayaran Berhasil", "Kamu berhasil membayar Rp12.000 ke Ojek Online", at)!!
        assertTrue(t.repo.addNotifDraft(first))
        assertFalse(t.repo.addNotifDraft(PaymentNotifications.draft("DANA", "Pembayaran Berhasil",
            "Kamu berhasil membayar Rp12.000 ke Ojek Online", at.plusSeconds(20))!!))
        assertNull(PaymentNotifications.draft("DANA", "Promo", "Cashback hingga Rp10.000", at))
        assertFalse(PaymentNotifications.looksLikeMoney("Rina", "oke nanti ya"))
        assertEquals(1, t.repo.notifDrafts().first().size)
    }

    @Test
    fun review_guesses_category_and_wallet_and_keeps_the_time() = runTest {
        t.repo.addNotifDraft(PaymentNotifications.draft("DANA", "Pembayaran Berhasil", "Kamu berhasil membayar Rp12.000 ke Ojek Online", at)!!)
        val vm = EntryViewModel(t.repo, { FakeAiProvider() }, flowOf(true), {}, t.clock)
        vm.loadNotifications()
        val d = vm.state.awaitReal { it.drafts.isNotEmpty() }.drafts.single()
        assertEquals(TxType.EXPENSE, d.type)
        assertEquals(12_000L, d.amount)
        assertEquals(t.category("Transportasi"), d.categoryId)
        assertEquals(t.wallet("DANA"), d.walletId)
        // Taken out of the waiting list once opened.
        assertTrue(t.repo.notifDrafts().first().isEmpty())

        vm.saveAll()
        vm.state.awaitReal { it.savedCount == 1 }
        val saved = t.repo.allTransactions().single()
        assertEquals(LocalDateTime.of(2026, 12, 9, 7, 41), saved.occurredAt)
        assertEquals(TxSource.NOTIFICATION, saved.source)
        assertEquals("Ojek Online", saved.merchant)
    }
}
