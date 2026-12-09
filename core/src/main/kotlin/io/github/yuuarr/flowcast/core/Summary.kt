package io.github.yuuarr.flowcast.core

import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import kotlin.math.roundToInt
import java.time.YearMonth

/** A month's numbers, computed by the app (never by the AI). */
data class MonthSummary(
    val month: YearMonth,
    val totalExpense: Long,
    val totalIncome: Long,
    /** Expense per category name, largest first. */
    val byCategory: List<Pair<String, Long>>,
    /** Percent change vs the previous month per category; null when last month was zero. */
    val changeVsPrevPct: Map<String, Int?>,
    val topItems: List<Tx>,
)

object Summary {
    /**
     * Sums up [month] from [txs] (that month's rows) against [prevTxs] (the month before).
     * Only real expenses count: transfers and balance adjustments are left out.
     */
    fun summarize(month: YearMonth, txs: List<Tx>, prevTxs: List<Tx>, categories: List<Category>): MonthSummary {
        val names = categories.associate { it.id to it.name }
        fun byName(rows: List<Tx>) = Ledger.totalsByCategory(rows, TxType.EXPENSE)
            .entries.groupBy({ names[it.key] ?: "Tanpa kategori" }, { it.value }).mapValues { it.value.sum() }
        val current = byName(txs).entries.sortedByDescending { it.value }.map { it.key to it.value }
        val previous = byName(prevTxs)
        val change = current.associate { (name, amount) ->
            val prev = previous[name] ?: 0L
            name to if (prev == 0L) null else ((amount - prev) * 100.0 / prev).roundToInt()
        }
        val expenses = txs.filter { it.type == TxType.EXPENSE && !it.isAdjustment }
        return MonthSummary(
            month = month,
            totalExpense = Ledger.total(txs, TxType.EXPENSE),
            totalIncome = Ledger.total(txs, TxType.INCOME),
            byCategory = current,
            changeVsPrevPct = change,
            topItems = expenses.sortedByDescending { it.amount }.take(5),
        )
    }
}
