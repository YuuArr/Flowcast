package io.github.yuuarr.flowcast.core

import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.YearMonth

class SummaryTest {
    private val cats = listOf(Category(1, "Makan", TxType.EXPENSE, ""), Category(2, "Transportasi", TxType.EXPENSE, ""),
        Category(3, "Gaji/Uang Saku", TxType.INCOME, ""))
    private val dec = YearMonth.of(2026, 12)
    private var id = 0L
    private fun tx(type: TxType, amount: Long, cat: Long?, month: YearMonth = dec, to: Long? = null, adj: Boolean = false) =
        Tx(++id, type, amount, 1, to, cat, "", null, LocalDateTime.of(month.year, month.month, 5, 12, 0), TxSource.MANUAL, adj)

    @Test fun summary_counts_expenses_only() {
        val s = Summary.summarize(dec, listOf(
            tx(TxType.EXPENSE, 30_000, 1), tx(TxType.EXPENSE, 20_000, 2), tx(TxType.EXPENSE, 10_000, 1),
            tx(TxType.INCOME, 500_000, 3), tx(TxType.TRANSFER, 100_000, null, to = 2), tx(TxType.EXPENSE, 7_000, null, adj = true),
        ), emptyList(), cats)
        assertEquals(60_000L, s.totalExpense)
        assertEquals(500_000L, s.totalIncome)
        assertEquals(listOf("Makan" to 40_000L, "Transportasi" to 20_000L), s.byCategory)
        assertEquals(listOf(30_000L, 20_000L, 10_000L), s.topItems.map { it.amount })
    }

    @Test fun change_vs_prev_null_when_prev_zero() {
        val nov = YearMonth.of(2026, 11)
        val s = Summary.summarize(dec, listOf(tx(TxType.EXPENSE, 30_000, 1), tx(TxType.EXPENSE, 20_000, 2)),
            listOf(tx(TxType.EXPENSE, 20_000, 1, month = nov)), cats)
        assertEquals(50, s.changeVsPrevPct["Makan"])
        assertNull(s.changeVsPrevPct["Transportasi"])
    }
}
