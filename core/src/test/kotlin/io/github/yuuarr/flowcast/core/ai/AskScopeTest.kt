package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AskScopeTest {
    private val today = LocalDate.of(2026, 12, 9) // Wednesday
    private fun range(q: String) = AskScope.detect(q, today)
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test fun month_name_without_year_is_the_latest_past_one() {
        val r = range("Apa pengeluaran terbesar bulan Januari?")!!
        assertEquals(d(2026, 1, 1), r.start)
        assertEquals(d(2026, 2, 1), r.endExclusive)
        assertEquals("Januari 2026", r.label)
        assertEquals(d(2026, 12, 1), range("desember gimana?")!!.start)
    }

    @Test fun month_with_year_and_short_names() {
        assertEquals(d(2025, 12, 1), range("pengeluaran des 2025")!!.start)
        val r = range("bandingkan jan dan maret")!!
        assertEquals(d(2026, 1, 1), r.start)
        assertEquals(d(2026, 4, 1), r.endExclusive)
        assertEquals(d(2026, 8, 1) to d(2026, 9, 1), range("Agustus kemarin boros ga")!!.let { it.start to it.endExclusive })
    }

    @Test fun relative_periods() {
        assertEquals(d(2026, 12, 7) to d(2026, 12, 10), range("minggu ini")!!.let { it.start to it.endExclusive })
        assertEquals(d(2026, 11, 30) to d(2026, 12, 7), range("minggu lalu jajan apa")!!.let { it.start to it.endExclusive })
        assertEquals(d(2026, 11, 1) to d(2026, 12, 1), range("bulan lalu")!!.let { it.start to it.endExclusive })
        assertEquals(d(2026, 12, 1) to d(2027, 1, 1), range("bulan ini")!!.let { it.start to it.endExclusive })
        assertEquals(d(2026, 12, 8) to d(2026, 12, 9), range("kemarin habis berapa")!!.let { it.start to it.endExclusive })
        assertEquals(d(2026, 12, 9) to d(2026, 12, 10), range("hari ini")!!.let { it.start to it.endExclusive })
        assertEquals(d(2026, 1, 1) to d(2027, 1, 1), range("tahun ini")!!.let { it.start to it.endExclusive })
        assertEquals(d(2026, 10, 1) to d(2027, 1, 1), range("3 bulan terakhir")!!.let { it.start to it.endExclusive })
    }

    @Test fun no_period_is_null_and_words_inside_others_do_not_match() {
        assertNull(range("Pengeluaran terbesarku untuk apa?"))
        assertNull(range("berapa total jajan dan minuman?"))
        assertNull(range("apakah saya hemat"))
    }

    @Test fun history_lists_every_month_with_categories_and_largest_expense() {
        val names = mapOf(1L to "Makan", 2L to "Belanja", 3L to "Uang saku")
        fun tx(type: TxType, amount: Long, cat: Long?, at: LocalDateTime, note: String = "") =
            Tx(0, type, amount, 1, null, cat, note, null, at, TxSource.MANUAL)
        val txs = listOf(
            tx(TxType.EXPENSE, 20_000, 1, LocalDateTime.of(2026, 1, 3, 12, 0)),
            tx(TxType.EXPENSE, 350_000, 2, LocalDateTime.of(2026, 1, 9, 12, 0), "Sepatu"),
            tx(TxType.INCOME, 3_000_000, 3, LocalDateTime.of(2026, 1, 1, 8, 0)),
            tx(TxType.TRANSFER, 500_000, null, LocalDateTime.of(2026, 1, 2, 8, 0)),
            tx(TxType.EXPENSE, 15_000, 1, LocalDateTime.of(2026, 3, 3, 12, 0)),
        )
        val h = AskScope.history(txs, names, today)
        val jan = h.lines().single { it.startsWith("Januari 2026") }
        assertTrue(jan, jan.contains("keluar Rp370.000") && jan.contains("masuk Rp3.000.000"))
        assertTrue(jan, jan.indexOf("Belanja Rp350.000") < jan.indexOf("Makan Rp20.000"))
        assertTrue(jan, jan.contains("terbesar: Sepatu Rp350.000 (9 Jan)"))
        assertTrue(h.lines().any { it.startsWith("Februari 2026") && it.contains("keluar Rp0") })
        assertFalse(h.contains("500.000"))
    }
}
