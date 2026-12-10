package io.github.yuuarr.flowcast.data

import androidx.room.withTransaction
import io.github.yuuarr.flowcast.core.Ledger
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import io.github.yuuarr.flowcast.core.io.Snapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.math.absoluteValue

class FlowcastRepository(private val db: FlowcastDatabase) {

    fun wallets(): Flow<List<Wallet>> = db.wallets().observeAll().map { list -> list.map { it.toModel() } }

    fun categories(): Flow<List<Category>> = db.categories().observeAll().map { list -> list.map { it.toModel() } }

    fun transactions(month: YearMonth): Flow<List<Tx>> {
        val start = month.atDay(1).atStartOfDay()
        val end = month.plusMonths(1).atDay(1).atStartOfDay()
        return db.transactions().observeBetween(start.toString(), end.toString()).map { list -> list.map { it.toModel() } }
    }

    /** Live rows from the first day of [from] through the end of [to]. */
    fun transactions(from: YearMonth, to: YearMonth): Flow<List<Tx>> =
        db.transactions().observeBetween(from.atDay(1).atStartOfDay().toString(), to.plusMonths(1).atDay(1).atStartOfDay().toString())
            .map { list -> list.map { it.toModel() } }

    /** Rows with start <= occurredAt < end. */
    suspend fun transactionsBetween(start: LocalDateTime, end: LocalDateTime): List<Tx> =
        db.transactions().observeBetween(start.toString(), end.toString()).first().map { it.toModel() }

    /** Current balance of every wallet, keyed by wallet id. */
    fun balances(): Flow<Map<Long, Long>> =
        combine(wallets(), db.transactions().observeAll()) { wallets, txs ->
            val all = txs.map { it.toModel() }
            wallets.associate { it.id to Ledger.balance(it, all) }
        }

    suspend fun allTransactions(): List<Tx> = db.transactions().all().map { it.toModel() }

    suspend fun seedIfEmpty() = db.withTransaction {
        if (db.wallets().count() == 0) Seed.populate(db)
    }

    /** Insert (id 0) or update; returns the id. */
    suspend fun saveTx(tx: Tx): Long {
        require(tx.amount > 0) { "amount must be positive" }
        require((tx.type == TxType.TRANSFER) == (tx.toWalletId != null)) { "only transfers have a destination" }
        val rowId = db.transactions().upsert(tx.toEntity())
        return if (tx.id == 0L) rowId else tx.id
    }

    suspend fun deleteTx(id: Long) = db.transactions().delete(id)

    suspend fun addWallet(name: String, openingBalance: Long): Long =
        db.wallets().insert(WalletEntity(name = name.trim(), openingBalance = openingBalance, position = Int.MAX_VALUE))

    suspend fun updateWallet(wallet: Wallet) {
        val current = db.wallets().observeAll().first().single { it.id == wallet.id }
        db.wallets().update(current.copy(name = wallet.name.trim(), openingBalance = wallet.openingBalance, archived = wallet.archived))
    }

    /**
     * Makes the app's balance match the real one (e.g. the balance shown in DANA) by recording
     * the difference as an adjustment, which never counts as spending or income.
     */
    suspend fun adjustBalance(walletId: Long, actualBalance: Long, at: LocalDateTime) = db.withTransaction {
        val wallet = db.wallets().observeAll().first().single { it.id == walletId }.toModel()
        val diff = Ledger.adjustmentNeeded(wallet, allTransactions(), actualBalance)
        if (diff != 0L) {
            val category = db.categories().internalByName(Seed.ADJUSTMENT_CATEGORY)
            saveTx(
                Tx(0, if (diff > 0) TxType.INCOME else TxType.EXPENSE, diff.absoluteValue, walletId, null,
                    category?.id, Seed.ADJUSTMENT_CATEGORY, null, at, TxSource.MANUAL, isAdjustment = true),
            )
        }
    }

    suspend fun tx(id: Long): Tx? = db.transactions().all().firstOrNull { it.id == id }?.toModel()

    suspend fun addCategory(name: String, type: TxType): Long =
        db.categories().insert(CategoryEntity(name = name.trim(), type = type, icon = "label", position = Int.MAX_VALUE))

    suspend fun renameCategory(category: Category, name: String) {
        val current = db.categories().observeAll().first().single { it.id == category.id }
        db.categories().update(current.copy(name = name.trim()))
    }

    suspend fun rules(): List<CategoryRule> = db.rules().all().map { it.toModel() }

    suspend fun saveRule(keyword: String, categoryId: Long) =
        db.rules().put(CategoryRuleEntity(keyword.trim().lowercase(), categoryId))

    /** Everything in the database, for backup. */
    suspend fun snapshot(): Snapshot = db.withTransaction {
        Snapshot(
            wallets = db.wallets().all().map { it.toModel() },
            categories = db.categories().all().map { it.toModel() },
            transactions = db.transactions().all().map { it.toModel() },
            rules = db.rules().all().map { it.toModel() },
        )
    }

    /** Replaces ALL data with [snapshot] in one transaction (all or nothing). */
    suspend fun restore(snapshot: Snapshot) = db.withTransaction {
        db.transactions().deleteAll()
        db.rules().deleteAll()
        db.categories().deleteAll()
        db.wallets().deleteAll()
        snapshot.wallets.forEachIndexed { i, w ->
            db.wallets().insert(WalletEntity(w.id, w.name, w.openingBalance, w.archived, position = i))
        }
        snapshot.categories.forEachIndexed { i, c ->
            db.categories().insert(CategoryEntity(c.id, c.name, c.type, c.icon, c.internal, position = i))
        }
        snapshot.transactions.forEach { db.transactions().upsert(it.toEntity()) }
        snapshot.rules.forEach { db.rules().put(CategoryRuleEntity(it.keyword, it.categoryId)) }
    }
}
