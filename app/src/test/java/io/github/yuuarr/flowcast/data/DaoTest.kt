package io.github.yuuarr.flowcast.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
class DaoTest {
    private lateinit var db: FlowcastDatabase
    private lateinit var repo: FlowcastRepository

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FlowcastDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = FlowcastRepository(db)
        repo.seedIfEmpty()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun walletId(name: String) = repo.wallets().first().single { it.name == name }.id
    private suspend fun categoryId(name: String) = repo.categories().first().single { it.name == name }.id

    @Test
    fun seed_creates_defaults() = runTest {
        assertEquals(listOf("Tunai", "DANA", "Bank"), repo.wallets().first().map { it.name })
        assertTrue(repo.wallets().first().all { it.openingBalance == 0L })
        val expense = repo.categories().first().filter { it.type == TxType.EXPENSE && !it.internal }.map { it.name }
        assertEquals(
            listOf("Makan", "Minuman & Jajan", "Transportasi", "Belanja", "Pulsa & Internet", "Tagihan",
                "Kos/Rumah", "Kesehatan", "Hiburan", "Pendidikan", "Lainnya"),
            expense,
        )
        val income = repo.categories().first().filter { it.type == TxType.INCOME && !it.internal }.map { it.name }
        assertEquals(listOf("Gaji/Uang Saku", "Lainnya"), income)
        assertEquals(1, repo.categories().first().count { it.internal && it.name == "Penyesuaian saldo" })
        repo.seedIfEmpty()
        assertEquals(3, repo.wallets().first().size) // seeding twice adds nothing
    }

    @Test
    fun transactions_roundtrip_and_month_filter() = runTest {
        val cash = walletId("Tunai")
        val food = categoryId("Makan")
        val dec = Tx(0, TxType.EXPENSE, 15_000, cash, null, food, "bakso", "Bakso Pak Kumis",
            LocalDateTime.of(2026, 12, 9, 12, 30), TxSource.MANUAL)
        val nov = dec.copy(amount = 9_000, occurredAt = LocalDateTime.of(2026, 11, 30, 23, 59))
        val id = repo.saveTx(dec)
        repo.saveTx(nov)

        val inDec = repo.transactions(YearMonth.of(2026, 12)).first()
        assertEquals(listOf(dec.copy(id = id)), inDec)
        assertEquals(1, repo.transactions(YearMonth.of(2026, 11)).first().size)

        repo.deleteTx(id)
        assertTrue(repo.transactions(YearMonth.of(2026, 12)).first().isEmpty())
    }

    @Test
    fun balance_adjustment_records_difference_once() = runTest {
        val cash = walletId("Tunai")
        repo.saveTx(Tx(0, TxType.EXPENSE, 15_000, cash, null, categoryId("Makan"), "", null,
            LocalDateTime.of(2026, 12, 9, 8, 0), TxSource.MANUAL))
        repo.adjustBalance(cash, actualBalance = 50_000, at = LocalDateTime.of(2026, 12, 9, 9, 0))
        val all = repo.allTransactions()
        val adj = all.single { it.isAdjustment }
        assertEquals(TxType.INCOME, adj.type)
        assertEquals(65_000, adj.amount)
        assertEquals(50_000, repo.balances().first().getValue(cash))
        repo.adjustBalance(cash, actualBalance = 50_000, at = LocalDateTime.of(2026, 12, 9, 9, 5))
        assertEquals(2, repo.allTransactions().size) // already matching: nothing added
    }

    @Test
    fun rules_are_lowercase_and_replace() = runTest {
        repo.saveRule("Kopi Kenangan", categoryId("Makan"))
        repo.saveRule("kopi kenangan", categoryId("Minuman & Jajan"))
        val rules = repo.rules()
        assertEquals(1, rules.size)
        assertEquals("kopi kenangan", rules.single().keyword)
        assertEquals(categoryId("Minuman & Jajan"), rules.single().categoryId)
    }
}
