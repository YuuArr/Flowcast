package io.github.yuuarr.flowcast.core.io

import io.github.yuuarr.flowcast.core.model.Budget
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.GoalDeposit
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Everything the user owns in the app, as written to and read from a backup file. */
data class Snapshot(
    val wallets: List<Wallet>,
    val categories: List<Category>,
    val transactions: List<Tx>,
    val rules: List<CategoryRule>,
    val plans: Plans = Plans(),
)

/** Budgets, monthly bills, savings goals and debts (backup format 2 and later). */
data class Plans(
    val budgets: List<Budget> = emptyList(),
    val recurring: List<Recurring> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val deposits: List<GoalDeposit> = emptyList(),
    val debts: List<Debt> = emptyList(),
)

object Backup {
    const val FORMAT_VERSION = 2
    private val READABLE = setOf(1, 2)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(snapshot: Snapshot): String = json.encodeToString(BackupFile.serializer(), snapshot.toFile())

    /** Fails (without side effects) on malformed JSON or a format version this app does not know. */
    fun decode(text: String): Result<Snapshot> = runCatching {
        val version = runCatching { json.decodeFromString(VersionOnly.serializer(), text).formatVersion }
            .getOrElse { throw IllegalArgumentException("Berkas bukan cadangan Flowcast", it) }
        require(version in READABLE) { "Cadangan versi $version tidak didukung oleh aplikasi ini" }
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
    val plans: PlansJson = PlansJson(),
)

@Serializable private data class BudgetJson(val categoryId: Long, val limit: Long)
@Serializable private data class RecurringJson(
    val id: Long, val name: String, val type: TxType, val amount: Long, val walletId: Long, val categoryId: Long?,
    val dayOfMonth: Int, val start: String, val lastPosted: String?, val active: Boolean,
)
@Serializable private data class GoalJson(val id: Long, val name: String, val target: Long, val deadline: String?, val createdAt: String)
@Serializable private data class DepositJson(val id: Long, val goalId: Long, val amount: Long, val date: String)
@Serializable private data class DebtJson(
    val id: Long, val person: String, val kind: DebtKind, val amount: Long, val note: String,
    val due: String?, val settled: Boolean, val createdAt: String,
)
@Serializable private data class PlansJson(
    val budgets: List<BudgetJson> = emptyList(),
    val recurring: List<RecurringJson> = emptyList(),
    val goals: List<GoalJson> = emptyList(),
    val deposits: List<DepositJson> = emptyList(),
    val debts: List<DebtJson> = emptyList(),
)

private fun Plans.toJson() = PlansJson(
    budgets.map { BudgetJson(it.categoryId, it.limit) },
    recurring.map {
        RecurringJson(it.id, it.name, it.type, it.amount, it.walletId, it.categoryId, it.dayOfMonth,
            it.start.toString(), it.lastPosted?.toString(), it.active)
    },
    goals.map { GoalJson(it.id, it.name, it.target, it.deadline?.toString(), it.createdAt.toString()) },
    deposits.map { DepositJson(it.id, it.goalId, it.amount, it.date.toString()) },
    debts.map { DebtJson(it.id, it.person, it.kind, it.amount, it.note, it.due?.toString(), it.settled, it.createdAt.toString()) },
)

private fun PlansJson.toPlans() = Plans(
    budgets.map { Budget(it.categoryId, it.limit) },
    recurring.map {
        Recurring(it.id, it.name, it.type, it.amount, it.walletId, it.categoryId, it.dayOfMonth,
            YearMonth.parse(it.start), it.lastPosted?.let(YearMonth::parse), it.active)
    },
    goals.map { Goal(it.id, it.name, it.target, it.deadline?.let(LocalDate::parse), LocalDate.parse(it.createdAt)) },
    deposits.map { GoalDeposit(it.id, it.goalId, it.amount, LocalDate.parse(it.date)) },
    debts.map { Debt(it.id, it.person, it.kind, it.amount, it.note, it.due?.let(LocalDate::parse), it.settled, LocalDate.parse(it.createdAt)) },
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
    plans.toJson(),
)

private fun BackupFile.toSnapshot() = Snapshot(
    wallets.map { Wallet(it.id, it.name, it.openingBalance, it.archived) },
    categories.map { Category(it.id, it.name, it.type, it.icon, it.internal) },
    transactions.map {
        Tx(it.id, it.type, it.amount, it.walletId, it.toWalletId, it.categoryId, it.note, it.merchant,
            LocalDateTime.parse(it.occurredAt), it.source, it.isAdjustment)
    },
    rules.map { CategoryRule(it.keyword, it.categoryId) },
    plans.toPlans(),
)
