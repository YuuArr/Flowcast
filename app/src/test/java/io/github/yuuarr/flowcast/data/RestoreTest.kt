package io.github.yuuarr.flowcast.data

import io.github.yuuarr.flowcast.core.io.Backup
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.TestDb
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RestoreTest {
    private val t = TestDb()

    @After fun tearDown() = t.close()

    private suspend fun expense(amount: Long) = t.repo.saveTx(
        Tx(0, TxType.EXPENSE, amount, t.wallet("Tunai"), null, t.category("Makan"), "", null, t.now, TxSource.MANUAL),
    )

    @Test fun restore_replaces_all_data() = runTest {
        t.seed()
        expense(15_000)
        val backup = Backup.encode(t.repo.snapshot())
        expense(99_000)
        t.repo.addWallet("Dompet baru", 0)

        t.repo.restore(Backup.decode(backup).getOrThrow())

        val after = t.repo.snapshot()
        assertEquals(Backup.decode(backup).getOrThrow(), after)
        assertEquals(listOf(15_000L), after.transactions.map { it.amount })
    }
}
