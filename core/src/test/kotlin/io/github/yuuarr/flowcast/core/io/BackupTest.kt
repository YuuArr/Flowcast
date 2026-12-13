package io.github.yuuarr.flowcast.core.io

import io.github.yuuarr.flowcast.core.model.Budget
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.GoalDeposit
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class BackupTest {
    private val snapshot = Snapshot(
        wallets = listOf(Wallet(1, "Tunai", 50_000), Wallet(2, "Lama", 0, archived = true)),
        categories = listOf(Category(10, "Makan", TxType.EXPENSE, "food"), Category(11, "Penyesuaian saldo", TxType.EXPENSE, "", internal = true)),
        transactions = listOf(
            Tx(1, TxType.EXPENSE, 15_000, 1, null, 10, "nasi", "Warung", LocalDateTime.of(2026, 12, 9, 12, 30, 5), TxSource.AI_TEXT),
            Tx(2, TxType.EXPENSE, 1_000, 1, null, 11, "", null, LocalDateTime.of(2026, 12, 9, 13, 0), TxSource.MANUAL, isAdjustment = true),
        ),
        rules = listOf(CategoryRule("indomaret", 10)),
        plans = Plans(
            budgets = listOf(Budget(10, 800_000)),
            recurring = listOf(Recurring(1, "Kos", TxType.EXPENSE, 800_000, 1, 10, 5, YearMonth.of(2026, 10), YearMonth.of(2026, 11))),
            goals = listOf(Goal(1, "Laptop", 8_000_000, LocalDate.of(2027, 6, 1), LocalDate.of(2026, 9, 1))),
            deposits = listOf(GoalDeposit(1, 1, 300_000, LocalDate.of(2026, 10, 1))),
            debts = listOf(Debt(1, "Andi", DebtKind.LENT, 50_000, "makan", null, false, LocalDate.of(2026, 12, 1))),
        ),
    )

    @Test fun backup_roundtrip_equal() {
        assertEquals(snapshot, Backup.decode(Backup.encode(snapshot)).getOrThrow())
    }

    @Test fun reads_old_v1_backups_without_plans() {
        val v1 = Backup.encode(snapshot.copy(plans = Plans())).replace("\"formatVersion\":2", "\"formatVersion\":1")
            .replace(Regex(",\"plans\":\\{[^}]*\\}"), "")
        assertTrue(!v1.contains("plans"))
        val back = Backup.decode(v1).getOrThrow()
        assertEquals(snapshot.transactions, back.transactions)
        assertEquals(Plans(), back.plans)
    }

    @Test fun backup_rejects_unknown_version() {
        val future = Backup.encode(snapshot).replace("\"formatVersion\":2", "\"formatVersion\":99")
        val result = Backup.decode(future)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("versi"))
        assertTrue(Backup.decode("bukan json").isFailure)
    }
}
