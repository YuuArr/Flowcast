package io.github.yuuarr.flowcast.core.model

import java.time.LocalDateTime

enum class TxType { EXPENSE, INCOME, TRANSFER }

/** Where a transaction came from; AI-made ones are always reviewed by the user first. */
enum class TxSource { MANUAL, AI_TEXT, AI_PHOTO, NOTIFICATION }

data class Wallet(
    val id: Long,
    val name: String,
    /** Money already in the wallet when the user started using the app (whole Rupiah). */
    val openingBalance: Long,
    val archived: Boolean = false,
)

data class Category(
    val id: Long,
    val name: String,
    val type: TxType,
    val icon: String,
    /** Internal categories (e.g. "Penyesuaian saldo") are hidden from pickers. */
    val internal: Boolean = false,
)

data class Tx(
    val id: Long,
    val type: TxType,
    /** Always positive, whole Rupiah. The type says which way the money moved. */
    val amount: Long,
    val walletId: Long,
    /** Destination wallet; only for [TxType.TRANSFER]. */
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String,
    val merchant: String?,
    val occurredAt: LocalDateTime,
    val source: TxSource,
    /** A balance correction: changes the wallet balance but is not real spending or income. */
    val isAdjustment: Boolean = false,
)

/** "When the merchant or note contains [keyword], use [categoryId]." Keyword is lowercase. */
data class CategoryRule(val keyword: String, val categoryId: Long)
