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
                text(walletName[tx.walletId].orEmpty()),
                text(tx.toWalletId?.let { walletName[it] }.orEmpty()),
                text(tx.categoryId?.let { categoryName[it] }.orEmpty()),
                text(tx.note),
                text(tx.merchant.orEmpty()),
            ).joinTo(this, ",") { csvField(it) }
            append("\r\n")
        }
    }
}

/**
 * Free text that starts like a formula (= + - @, tab, CR) gets a leading apostrophe, so Excel and
 * Sheets show it as text instead of running it (CSV injection). Names can come from notifications
 * and shared text, not only from the user.
 */
private fun text(value: String): String =
    if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value

private fun csvField(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
