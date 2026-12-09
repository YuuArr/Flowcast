package io.github.yuuarr.flowcast.core.io

import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime

/** Everything the user owns in the app, as written to and read from a backup file. */
data class Snapshot(
    val wallets: List<Wallet>,
    val categories: List<Category>,
    val transactions: List<Tx>,
    val rules: List<CategoryRule>,
)

object Backup {
    const val FORMAT_VERSION = 1

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(snapshot: Snapshot): String = json.encodeToString(BackupFile.serializer(), snapshot.toFile())

    /** Fails (without side effects) on malformed JSON or a format version this app does not know. */
    fun decode(text: String): Result<Snapshot> = runCatching {
        val version = runCatching { json.decodeFromString(VersionOnly.serializer(), text).formatVersion }
            .getOrElse { throw IllegalArgumentException("Berkas bukan cadangan Flowcast", it) }
        require(version == FORMAT_VERSION) { "Cadangan versi $version tidak didukung oleh aplikasi ini" }
        json.decodeFromString(BackupFile.serializer(), text).toSnapshot()
    }
}

@Serializable private class VersionOnly(val formatVersion: Int)

@Serializable
private data class BackupFile(
    val formatVersion: Int,
    val wallets: List<WalletJson>,
    val categories: List<CategoryJson>,
    val transactions: List<TxJson>,
    val rules: List<RuleJson>,
)

@Serializable private data class WalletJson(val id: Long, val name: String, val openingBalance: Long, val archived: Boolean)
@Serializable private data class CategoryJson(val id: Long, val name: String, val type: TxType, val icon: String, val internal: Boolean)
@Serializable private data class RuleJson(val keyword: String, val categoryId: Long)

@Serializable
private data class TxJson(
    val id: Long, val type: TxType, val amount: Long, val walletId: Long, val toWalletId: Long?, val categoryId: Long?,
    val note: String, val merchant: String?, val occurredAt: String, val source: TxSource, val isAdjustment: Boolean,
)

private fun Snapshot.toFile() = BackupFile(
    Backup.FORMAT_VERSION,
    wallets.map { WalletJson(it.id, it.name, it.openingBalance, it.archived) },
    categories.map { CategoryJson(it.id, it.name, it.type, it.icon, it.internal) },
    transactions.map {
        TxJson(it.id, it.type, it.amount, it.walletId, it.toWalletId, it.categoryId, it.note, it.merchant,
            it.occurredAt.toString(), it.source, it.isAdjustment)
    },
    rules.map { RuleJson(it.keyword, it.categoryId) },
)

private fun BackupFile.toSnapshot() = Snapshot(
    wallets.map { Wallet(it.id, it.name, it.openingBalance, it.archived) },
    categories.map { Category(it.id, it.name, it.type, it.icon, it.internal) },
    transactions.map {
        Tx(it.id, it.type, it.amount, it.walletId, it.toWalletId, it.categoryId, it.note, it.merchant,
            LocalDateTime.parse(it.occurredAt), it.source, it.isAdjustment)
    },
    rules.map { CategoryRule(it.keyword, it.categoryId) },
)
