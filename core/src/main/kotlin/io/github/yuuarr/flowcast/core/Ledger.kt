package io.github.yuuarr.flowcast.core

import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet

/** Money arithmetic. Spending totals count real expenses/income only: never transfers or adjustments. */
object Ledger {
    fun balance(wallet: Wallet, txs: List<Tx>): Long = wallet.openingBalance + txs.sumOf { effect(wallet.id, it) }

    fun total(txs: List<Tx>, type: TxType): Long = counted(txs, type).sumOf { it.amount }

    fun totalsByCategory(txs: List<Tx>, type: TxType): Map<Long, Long> =
        counted(txs, type).filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

    /** Positive: money to add to reach [actualBalance]; negative: money to remove. */
    fun adjustmentNeeded(wallet: Wallet, txs: List<Tx>, actualBalance: Long): Long =
        actualBalance - balance(wallet, txs)

    private fun counted(txs: List<Tx>, type: TxType) =
        if (type == TxType.TRANSFER) emptyList() else txs.filter { it.type == type && !it.isAdjustment }

    private fun effect(walletId: Long, tx: Tx): Long = when (tx.type) {
        TxType.INCOME -> if (tx.walletId == walletId) tx.amount else 0
        TxType.EXPENSE -> if (tx.walletId == walletId) -tx.amount else 0
        TxType.TRANSFER -> when (walletId) {
            tx.walletId -> -tx.amount
            tx.toWalletId -> tx.amount
            else -> 0
        }
    }
}
