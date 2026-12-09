package io.github.yuuarr.flowcast.core.io

import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import java.time.format.DateTimeFormatter

private val CSV_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/**
 * Transactions as CSV (RFC 4180, CRLF line ends, comma separator) with a UTF-8 BOM so Excel and
 * Google Sheets show Indonesian text correctly. Amounts are plain whole-Rupiah integers.
 */
fun exportCsv(txs: List<Tx>, wallets: List<Wallet>, categories: List<Category>): String {
    val walletName = wallets.associate { it.id to it.name }
    val categoryName = categories.associate { it.id to it.name }
    return buildString {
        append('﻿')
        append("tanggal,jenis,jumlah,dompet,ke_dompet,kategori,catatan,merchant\r\n")
        for (tx in txs) {
            listOf(
                tx.occurredAt.format(CSV_DATE),
                when (tx.type) { TxType.EXPENSE -> "Pengeluaran"; TxType.INCOME -> "Pemasukan"; TxType.TRANSFER -> "Transfer" },
                tx.amount.toString(),
                walletName[tx.walletId].orEmpty(),
                tx.toWalletId?.let { walletName[it] }.orEmpty(),
                tx.categoryId?.let { categoryName[it] }.orEmpty(),
                tx.note,
                tx.merchant.orEmpty(),
            ).joinTo(this, ",") { csvField(it) }
            append("\r\n")
        }
    }
}

private fun csvField(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
