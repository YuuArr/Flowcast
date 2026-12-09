package io.github.yuuarr.flowcast.core

import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class LedgerTest {
    private val cash = Wallet(id = 1, name = "Tunai", openingBalance = 100_000)
    private val dana = Wallet(id = 2, name = "DANA", openingBalance = 0)
    private val now = LocalDateTime.of(2026, 12, 9, 10, 0)

    private fun tx(
        id: Long, type: TxType, amount: Long, wallet: Long, to: Long? = null,
        category: Long? = null, adjustment: Boolean = false,
    ) = Tx(id, type, amount, wallet, to, category, note = "", merchant = null, occurredAt = now,
        source = TxSource.MANUAL, isAdjustment = adjustment)

    private val txs = listOf(
        tx(1, TxType.EXPENSE, 15_000, wallet = 1, category = 10),
        tx(2, TxType.INCOME, 50_000, wallet = 1, category = 20),
        tx(3, TxType.TRANSFER, 20_000, wallet = 1, to = 2),
        tx(4, TxType.EXPENSE, 5_000, wallet = 2, category = 10),
    )

    @Test
    fun balance_includes_opening_income_expense_transfers() {
        assertEquals(115_000, Ledger.balance(cash, txs))
        assertEquals(15_000, Ledger.balance(dana, txs))
    }

    @Test
    fun transfer_not_expense() {
        assertEquals(mapOf(10L to 20_000L), Ledger.totalsByCategory(txs, TxType.EXPENSE))
        assertEquals(20_000, Ledger.total(txs, TxType.EXPENSE))
    }

    @Test
    fun adjustment_excluded() {
        val withAdjustment = txs + tx(5, TxType.EXPENSE, 7_000, wallet = 1, category = 99, adjustment = true)
        assertEquals(mapOf(10L to 20_000L), Ledger.totalsByCategory(withAdjustment, TxType.EXPENSE))
        assertEquals(20_000, Ledger.total(withAdjustment, TxType.EXPENSE))
        assertEquals(108_000, Ledger.balance(cash, withAdjustment))
    }

    @Test
    fun adjustment_needed_matches_difference() {
        assertEquals(-15_000, Ledger.adjustmentNeeded(cash, txs, actualBalance = 100_000))
        assertEquals(0, Ledger.adjustmentNeeded(cash, txs, actualBalance = 115_000))
    }
}
