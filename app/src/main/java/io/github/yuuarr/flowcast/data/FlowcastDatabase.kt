package io.github.yuuarr.flowcast.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [WalletEntity::class, CategoryEntity::class, TxEntity::class, CategoryRuleEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class FlowcastDatabase : RoomDatabase() {
    abstract fun wallets(): WalletDao
    abstract fun categories(): CategoryDao
    abstract fun transactions(): TxDao
    abstract fun rules(): RuleDao

    companion object {
        // No fallbackToDestructiveMigration: a schema change without a migration must fail loudly,
        // never silently wipe the user's data.
        fun open(context: Context): FlowcastDatabase =
            Room.databaseBuilder(context, FlowcastDatabase::class.java, "flowcast.db").build()
    }
}
