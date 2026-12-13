package io.github.yuuarr.flowcast.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.TypeConverter
import androidx.room.Upsert
import io.github.yuuarr.flowcast.core.model.Budget
import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.GoalDeposit
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.TxType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

@Entity(
    tableName = "budget",
    foreignKeys = [ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"],
        onDelete = ForeignKey.CASCADE)],
)
data class BudgetEntity(@PrimaryKey val categoryId: Long, val monthlyLimit: Long)

@Entity(tableName = "recurring", indices = [Index("walletId")])
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: TxType,
    val amount: Long,
    val walletId: Long,
    val categoryId: Long?,
    val dayOfMonth: Int,
    /** "2026-12" */
    val start: YearMonth,
    val lastPosted: YearMonth?,
    val active: Boolean,
)

@Entity(tableName = "goal")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val target: Long,
    val deadline: LocalDate?,
    val createdAt: LocalDate,
)

@Entity(
    tableName = "goal_deposit",
    foreignKeys = [ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"],
        onDelete = ForeignKey.CASCADE)],
    indices = [Index("goalId")],
)
data class GoalDepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amount: Long,
    val date: LocalDate,
)

@Entity(tableName = "debt")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String,
    val kind: DebtKind,
    val amount: Long,
    val note: String,
    val due: LocalDate?,
    val settled: Boolean,
    val createdAt: LocalDate,
)

class PlanConverters {
    @TypeConverter fun fromDate(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun toDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
    @TypeConverter fun fromMonth(value: YearMonth?): String? = value?.toString()
    @TypeConverter fun toMonth(value: String?): YearMonth? = value?.let(YearMonth::parse)
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM budget") fun observeBudgets(): Flow<List<BudgetEntity>>
    @Query("SELECT * FROM budget") suspend fun budgets(): List<BudgetEntity>
    @Upsert suspend fun putBudget(b: BudgetEntity)
    @Query("DELETE FROM budget WHERE categoryId = :categoryId") suspend fun deleteBudget(categoryId: Long)

    @Query("SELECT * FROM recurring ORDER BY dayOfMonth, id") fun observeRecurring(): Flow<List<RecurringEntity>>
    @Query("SELECT * FROM recurring ORDER BY dayOfMonth, id") suspend fun recurring(): List<RecurringEntity>
    @Upsert suspend fun putRecurring(r: RecurringEntity): Long
    @Query("DELETE FROM recurring WHERE id = :id") suspend fun deleteRecurring(id: Long)

    @Query("SELECT * FROM goal ORDER BY id") fun observeGoals(): Flow<List<GoalEntity>>
    @Query("SELECT * FROM goal ORDER BY id") suspend fun goals(): List<GoalEntity>
    @Upsert suspend fun putGoal(g: GoalEntity): Long
    @Query("DELETE FROM goal WHERE id = :id") suspend fun deleteGoal(id: Long)

    @Query("SELECT * FROM goal_deposit ORDER BY date, id") fun observeDeposits(): Flow<List<GoalDepositEntity>>
    @Query("SELECT * FROM goal_deposit ORDER BY date, id") suspend fun deposits(): List<GoalDepositEntity>
    @Upsert suspend fun putDeposit(d: GoalDepositEntity): Long

    @Query("SELECT * FROM debt ORDER BY settled, due IS NULL, due, id") fun observeDebts(): Flow<List<DebtEntity>>
    @Query("SELECT * FROM debt ORDER BY id") suspend fun debts(): List<DebtEntity>
    @Upsert suspend fun putDebt(d: DebtEntity): Long
    @Query("DELETE FROM debt WHERE id = :id") suspend fun deleteDebt(id: Long)

    @Query("DELETE FROM budget") suspend fun clearBudgets()
    @Query("DELETE FROM recurring") suspend fun clearRecurring()
    @Query("DELETE FROM goal_deposit") suspend fun clearDeposits()
    @Query("DELETE FROM goal") suspend fun clearGoals()
    @Query("DELETE FROM debt") suspend fun clearDebts()
}

fun BudgetEntity.toModel() = Budget(categoryId, monthlyLimit)
fun Budget.toEntity() = BudgetEntity(categoryId, limit)
fun RecurringEntity.toModel() = Recurring(id, name, type, amount, walletId, categoryId, dayOfMonth, start, lastPosted, active)
fun Recurring.toEntity() = RecurringEntity(id, name, type, amount, walletId, categoryId, dayOfMonth, start, lastPosted, active)
fun GoalEntity.toModel() = Goal(id, name, target, deadline, createdAt)
fun Goal.toEntity() = GoalEntity(id, name, target, deadline, createdAt)
fun GoalDepositEntity.toModel() = GoalDeposit(id, goalId, amount, date)
fun GoalDeposit.toEntity() = GoalDepositEntity(id, goalId, amount, date)
fun DebtEntity.toModel() = Debt(id, person, kind, amount, note, due, settled, createdAt)
fun Debt.toEntity() = DebtEntity(id, person, kind, amount, note, due, settled, createdAt)
