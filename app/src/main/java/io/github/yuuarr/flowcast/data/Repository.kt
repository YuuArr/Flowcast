package io.github.yuuarr.flowcast.data

import io.github.yuuarr.flowcast.core.io.Plans
import io.github.yuuarr.flowcast.core.model.Budget
import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.GoalDeposit
import io.github.yuuarr.flowcast.core.model.Recurring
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

    /** Every transaction, live (planning needs history for averages and goal pace). */
    fun allTransactionsFlow(): Flow<List<Tx>> = db.transactions().observeAll().map { l -> l.map { it.toModel() } }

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
            plans = Plans(
                budgets = db.plans().budgets().map { it.toModel() },
                recurring = db.plans().recurring().map { it.toModel() },
                goals = db.plans().goals().map { it.toModel() },
                deposits = db.plans().deposits().map { it.toModel() },
                debts = db.plans().debts().map { it.toModel() },
            ),
        )
    }

    /** Replaces ALL data with [snapshot] in one transaction (all or nothing). */
    suspend fun restore(snapshot: Snapshot) = db.withTransaction {
        with(db.plans()) { clearBudgets(); clearRecurring(); clearDeposits(); clearGoals(); clearDebts() }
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
        with(snapshot.plans) {
            budgets.forEach { db.plans().putBudget(it.toEntity()) }
            recurring.forEach { db.plans().putRecurring(it.toEntity()) }
            goals.forEach { db.plans().putGoal(it.toEntity()) }
            deposits.forEach { db.plans().putDeposit(it.toEntity()) }
            debts.forEach { db.plans().putDebt(it.toEntity()) }
        }
    }

    // ---- Plans: budgets, monthly bills, goals, debts ----

    fun budgets(): Flow<List<Budget>> = db.plans().observeBudgets().map { l -> l.map { it.toModel() } }
    /** A limit of 0 or less removes the category's budget. */
    suspend fun setBudget(categoryId: Long, limit: Long) =
        if (limit <= 0) db.plans().deleteBudget(categoryId) else db.plans().putBudget(BudgetEntity(categoryId, limit))

    fun recurring(): Flow<List<Recurring>> = db.plans().observeRecurring().map { l -> l.map { it.toModel() } }
    suspend fun saveRecurring(r: Recurring): Long = db.plans().putRecurring(r.toEntity())
    suspend fun deleteRecurring(id: Long) = db.plans().deleteRecurring(id)

    /** Records [month]'s occurrence of [r] as a transaction and marks the month as done. */
    suspend fun postRecurring(r: Recurring, month: java.time.YearMonth, at: LocalDateTime): Long = db.withTransaction {
        val id = saveTx(Tx(0, r.type, r.amount, r.walletId, null, r.categoryId, "", r.name, at, TxSource.MANUAL))
        val newest = listOfNotNull(r.lastPosted, month).max()
        db.plans().putRecurring(r.copy(lastPosted = newest).toEntity())
        id
    }

    /** Skips [month] without recording a transaction (e.g. the bill was waived). */
    suspend fun skipRecurring(r: Recurring, month: java.time.YearMonth) =
        db.plans().putRecurring(r.copy(lastPosted = listOfNotNull(r.lastPosted, month).max()).toEntity())

    fun goals(): Flow<List<Goal>> = db.plans().observeGoals().map { l -> l.map { it.toModel() } }
    fun deposits(): Flow<List<GoalDeposit>> = db.plans().observeDeposits().map { l -> l.map { it.toModel() } }
    suspend fun saveGoal(g: Goal): Long = db.plans().putGoal(g.toEntity())
    suspend fun deleteGoal(id: Long) = db.plans().deleteGoal(id)
    suspend fun deposit(goalId: Long, amount: Long, date: java.time.LocalDate): Long =
        db.plans().putDeposit(GoalDepositEntity(goalId = goalId, amount = amount, date = date))

    /** Transactions read from notifications, waiting for review. */
    fun notifDrafts(): Flow<List<NotifDraftEntity>> = db.notifs().observe()
    suspend fun takeNotifDrafts(): List<NotifDraftEntity> = db.notifs().all().also { l -> db.notifs().delete(l.map { it.id }) }
    suspend fun addNotifDraft(d: NotifDraftEntity): Boolean = db.notifs().insert(d) > 0
    suspend fun dismissNotifDraft(id: Long) = db.notifs().delete(listOf(id))

    fun debts(): Flow<List<Debt>> = db.plans().observeDebts().map { l -> l.map { it.toModel() } }
    suspend fun saveDebt(d: Debt): Long = db.plans().putDebt(d.toEntity())
    suspend fun deleteDebt(id: Long) = db.plans().deleteDebt(id)
}
