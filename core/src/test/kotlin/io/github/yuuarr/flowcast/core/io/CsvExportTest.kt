package io.github.yuuarr.flowcast.core.io

import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class CsvExportTest {
    private val wallets = listOf(Wallet(1, "Tunai", 0), Wallet(2, "DANA", 0))
    private val categories = listOf(Category(10, "Makan", TxType.EXPENSE, "food"))
    private val at = LocalDateTime.of(2026, 12, 9, 12, 30)

    @Test fun csv_quotes_commas_and_quotes() {
        val tx = Tx(1, TxType.EXPENSE, 15_000, 1, null, 10, "nasi, \"ayam\" geprek", "Warung\nBu Sri", at, TxSource.MANUAL)
        val lines = exportCsv(listOf(tx), wallets, categories).removePrefix("﻿")
        assertTrue(lines.startsWith("tanggal,jenis,jumlah,dompet,ke_dompet,kategori,catatan,merchant\r\n"))
        assertEquals(
            "2026-12-09 12:30,Pengeluaran,15000,Tunai,,Makan,\"nasi, \"\"ayam\"\" geprek\",\"Warung\nBu Sri\"\r\n",
            lines.substringAfter("\r\n"),
        )
    }

    @Test fun csv_amount_plain_integer() {
        val tx = Tx(2, TxType.TRANSFER, 1_500_000, 1, 2, null, "", null, at, TxSource.MANUAL)
        val csv = exportCsv(listOf(tx), wallets, categories)
        assertTrue(csv.startsWith("﻿"))
        assertEquals("2026-12-09 12:30,Transfer,1500000,Tunai,DANA,,,", csv.lines()[1].trimEnd('\r'))
    }

    @Test fun csv_text_that_looks_like_a_formula_is_not_run_by_spreadsheets() {
        // A note or a merchant name from a notification or a shared text could start with = + - @.
        val tx = Tx(3, TxType.EXPENSE, 5_000, 1, null, 10, "=HYPERLINK(\"http://x\",\"klik\")", "@SUM(A1)", at, TxSource.NOTIFICATION)
        val row = exportCsv(listOf(tx), listOf(Wallet(1, "+Tunai", 0)), categories).lines()[1].trimEnd('\r')
        assertEquals("2026-12-09 12:30,Pengeluaran,5000,'+Tunai,,Makan,\"'=HYPERLINK(\"\"http://x\"\",\"\"klik\"\")\",'@SUM(A1)", row)
        // Amounts stay plain numbers, and ordinary text is unchanged.
        val plain = Tx(4, TxType.EXPENSE, 7_000, 1, null, 10, "-diskon tidak ada", null, at, TxSource.MANUAL)
        assertTrue(exportCsv(listOf(plain), wallets, categories).lines()[1].contains(",7000,Tunai,,Makan,'-diskon tidak ada,"))
    }
}
