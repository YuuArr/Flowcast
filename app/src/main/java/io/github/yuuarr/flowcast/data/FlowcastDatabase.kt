package io.github.yuuarr.flowcast.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        WalletEntity::class, CategoryEntity::class, TxEntity::class, CategoryRuleEntity::class,
        BudgetEntity::class, RecurringEntity::class, GoalEntity::class, GoalDepositEntity::class, DebtEntity::class,
    ],
    version = 2,
    exportSchema = true,
    // v2 only adds tables, so Room can write the migration from the exported schemas.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class, PlanConverters::class)
abstract class FlowcastDatabase : RoomDatabase() {
    abstract fun wallets(): WalletDao
    abstract fun categories(): CategoryDao
    abstract fun transactions(): TxDao
    abstract fun rules(): RuleDao
    abstract fun plans(): PlanDao

    companion object {
        /** Hand-written migrations; empty while every version step is an [AutoMigration]. */
        val MIGRATIONS: Array<androidx.room.migration.Migration> = emptyArray()

        // No fallbackToDestructiveMigration: a schema change without a migration must fail loudly,
        // never silently wipe the user's data.
        fun open(context: Context): FlowcastDatabase =
            Room.databaseBuilder(context, FlowcastDatabase::class.java, "flowcast.db").addMigrations(*MIGRATIONS).build()
    }
}
