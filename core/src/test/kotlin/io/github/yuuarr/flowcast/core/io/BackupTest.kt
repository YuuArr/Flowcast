package io.github.yuuarr.flowcast.core.io

import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BackupTest {
    private val snapshot = Snapshot(
        wallets = listOf(Wallet(1, "Tunai", 50_000), Wallet(2, "Lama", 0, archived = true)),
        categories = listOf(Category(10, "Makan", TxType.EXPENSE, "food"), Category(11, "Penyesuaian saldo", TxType.EXPENSE, "", internal = true)),
        transactions = listOf(
            Tx(1, TxType.EXPENSE, 15_000, 1, null, 10, "nasi", "Warung", LocalDateTime.of(2026, 12, 9, 12, 30, 5), TxSource.AI_TEXT),
            Tx(2, TxType.EXPENSE, 1_000, 1, null, 11, "", null, LocalDateTime.of(2026, 12, 9, 13, 0), TxSource.MANUAL, isAdjustment = true),
        ),
        rules = listOf(CategoryRule("indomaret", 10)),
    )

    @Test fun backup_roundtrip_equal() {
        assertEquals(snapshot, Backup.decode(Backup.encode(snapshot)).getOrThrow())
    }

    @Test fun backup_rejects_unknown_version() {
        val future = Backup.encode(snapshot).replace("\"formatVersion\":1", "\"formatVersion\":2")
        val result = Backup.decode(future)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("versi"))
        assertTrue(Backup.decode("bukan json").isFailure)
    }
}
