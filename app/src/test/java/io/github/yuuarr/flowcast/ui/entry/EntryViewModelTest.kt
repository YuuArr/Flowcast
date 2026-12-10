package io.github.yuuarr.flowcast.ui.entry

import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.AiInput
import io.github.yuuarr.flowcast.core.ai.DraftTx
import io.github.yuuarr.flowcast.core.ai.FakeAiProvider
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EntryViewModelTest {
    private lateinit var t: TestDb
    private val fake = FakeAiProvider()
    private val noticeAck = MutableStateFlow(true)

    @Before fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        t = TestDb()
        t.seed()
    }

    @After fun tearDown() { t.close(); Dispatchers.resetMain() }

    private fun vm() = EntryViewModel(t.repo, { fake }, noticeAck, { noticeAck.value = true }, t.clock)

    private fun draft(amount: Long, category: String?, merchant: String? = null, flagged: Boolean = false) = DraftTx(
        TxType.EXPENSE, amount, category, "DANA", merchant, "catatan", LocalDate.of(2026, 12, 9).atStartOfDay(),
        flagged, if (flagged) "Nominal tidak wajar, periksa lagi" else null,
    )

    @Test fun input_kept_on_ai_error() = runTest {
        fake.error = AiError.RateLimited
        val vm = vm()
        vm.setText("makan 15rb")
        vm.setImage(byteArrayOf(1, 2))
        vm.submit()
        val s = vm.state.awaitReal { !it.busy && it.error != null }
        assertTrue(s.error!!.contains("coba lagi sebentar"))
        assertEquals("makan 15rb", s.text)
        assertTrue(s.image != null)
        assertTrue(s.drafts.isEmpty())
        assertTrue(t.repo.allTransactions().isEmpty())
    }

    @Test fun flagged_draft_blocks_save() = runTest {
        fake.drafts = listOf(draft(0, "Makan", flagged = true), draft(12_000, "Makan"))
        val vm = vm()
        vm.setText("makan")
        vm.submit()
        vm.state.awaitReal { it.drafts.size == 2 }
        assertFalse(vm.state.value.canSave)
        vm.saveAll()
        assertTrue(vm.state.value.error!!.isNotEmpty())
        assertTrue(t.repo.allTransactions().isEmpty())

        vm.updateAmount(0, "15rb")
        assertTrue(vm.state.value.canSave)
        vm.saveAll()
        vm.state.awaitReal { it.savedCount == 2 }
        val saved = t.repo.allTransactions()
        assertEquals(listOf(12_000L, 15_000L), saved.map { it.amount }.sorted())
        assertTrue(saved.all { it.source == TxSource.AI_TEXT && it.walletId == t.wallet("DANA") })
        assertEquals(t.now.toLocalDate(), saved.first().occurredAt.toLocalDate())
    }

    @Test fun correction_saves_rule() = runTest {
        fake.drafts = listOf(draft(25_000, "Minuman & Jajan", merchant = "Kopi Kenangan"))
        val vm = vm()
        vm.setImage(byteArrayOf(3))
        vm.submit()
        vm.state.awaitReal { it.drafts.size == 1 }
        assertTrue(fake.extractInputs.single() is AiInput.Image)
        vm.updateCategory(0, t.category("Makan"))
        vm.saveAll()
        vm.state.awaitReal { it.savedCount == 1 }
        assertEquals(t.category("Makan"), t.repo.rules().single { it.keyword == "kopi kenangan" }.categoryId)
        assertEquals(TxSource.AI_PHOTO, t.repo.allTransactions().single().source)
    }

    @Test fun first_use_requires_notice_ack() = runTest {
        noticeAck.value = false
        fake.drafts = listOf(draft(5_000, "Lainnya"))
        val vm = vm()
        vm.setText("parkir tadi pagi")
        vm.submit()
        vm.state.awaitReal { it.needsNotice }
        assertTrue(fake.extractInputs.isEmpty())
        vm.acceptNotice()
        vm.state.awaitReal { it.drafts.size == 1 }
        assertFalse(vm.state.value.needsNotice)
        assertTrue(noticeAck.value)
    }

    @Test fun quick_text_is_read_on_the_phone_without_ai() = runTest {
        noticeAck.value = false
        val vm = vm()
        vm.setText("beli makan 5k, parkir 7k pakai dana")
        vm.submit()
        val s = vm.state.awaitReal { it.drafts.size == 2 }
        assertTrue(fake.extractInputs.isEmpty())
        assertFalse(s.needsNotice)
        assertEquals(listOf(t.category("Makan"), t.category("Transportasi")), s.drafts.map { it.categoryId })
        assertEquals(t.wallet("DANA"), s.drafts[1].walletId)
        assertTrue(s.canSave)
        vm.saveAll()
        vm.state.awaitReal { it.savedCount == 2 }
        assertTrue(t.repo.allTransactions().all { it.source == TxSource.MANUAL })
    }

    @Test fun cancel_stops_a_slow_ai_call_and_keeps_the_input() = runTest {
        val slow = object : io.github.yuuarr.flowcast.core.ai.AiProvider by fake {
            override suspend fun extract(input: AiInput, ctx: io.github.yuuarr.flowcast.core.ai.AiContext): List<DraftTx> =
                kotlinx.coroutines.awaitCancellation()
        }
        val vm = EntryViewModel(t.repo, { slow }, noticeAck, {}, t.clock)
        vm.setImage(byteArrayOf(9))
        vm.submit()
        vm.state.awaitReal { it.busy }
        vm.cancel()
        val s = vm.state.awaitReal { !it.busy }
        assertEquals(null, s.error)
        assertTrue(s.image != null)
    }
}
