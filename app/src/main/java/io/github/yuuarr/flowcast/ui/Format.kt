package io.github.yuuarr.flowcast.ui

import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val indonesian: Locale = Locale.forLanguageTag("id-ID")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", indonesian)
private val dateTimeFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", indonesian)
private val shortFormat = DateTimeFormatter.ofPattern("d MMM, HH:mm", indonesian)

fun YearMonth.label(): String = format(monthFormat).replaceFirstChar { it.titlecase(indonesian) }
fun LocalDateTime.label(): String = format(dateTimeFormat)
/** "9 Des, 09:30" for list rows. */
fun LocalDateTime.shortLabel(): String = format(shortFormat)

/** A transaction with the names the screens show. */
data class TxRow(
    val tx: Tx,
    val title: String,
    val subtitle: String,
    val categoryName: String? = null,
) {
    val id get() = tx.id
    val amount get() = tx.amount
    val type get() = tx.type
}

fun Tx.toRow(wallets: List<Wallet>, categories: List<Category>): TxRow {
    val wallet = wallets.firstOrNull { it.id == walletId }?.name ?: "?"
    val title = when {
        type == TxType.TRANSFER -> "Transfer ke ${wallets.firstOrNull { it.id == toWalletId }?.name ?: "?"}"
        !merchant.isNullOrBlank() -> merchant!!
        note.isNotBlank() -> note
        else -> categories.firstOrNull { it.id == categoryId }?.name ?: "Tanpa kategori"
    }
    val category = categories.firstOrNull { it.id == categoryId }?.name
    val subtitle = listOfNotNull(category.takeIf { type != TxType.TRANSFER }, wallet, occurredAt.shortLabel()).joinToString(" · ")
    return TxRow(this, title, subtitle, category)
}
