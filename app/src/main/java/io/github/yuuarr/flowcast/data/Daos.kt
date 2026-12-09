package io.github.yuuarr.flowcast.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet ORDER BY position, id")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallet ORDER BY position, id")
    suspend fun all(): List<WalletEntity>

    @Query("DELETE FROM wallet")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM wallet")
    suspend fun count(): Int

    @Insert
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY type, position, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category ORDER BY type, position, id")
    suspend fun all(): List<CategoryEntity>

    @Query("DELETE FROM category")
    suspend fun deleteAll()

    @Query("SELECT * FROM category WHERE internal = 1 AND name = :name LIMIT 1")
    suspend fun internalByName(name: String): CategoryEntity?

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)
}

@Dao
interface TxDao {
    /** Transactions with `start <= occurredAt < end` (ISO text compare), newest first. */
    @Query("SELECT * FROM tx WHERE occurredAt >= :start AND occurredAt < :end ORDER BY occurredAt DESC, id DESC")
    fun observeBetween(start: String, end: String): Flow<List<TxEntity>>

    @Query("SELECT * FROM tx ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<TxEntity>>

    @Query("SELECT * FROM tx ORDER BY occurredAt, id")
    suspend fun all(): List<TxEntity>

    @Upsert
    suspend fun upsert(tx: TxEntity): Long

    @Query("DELETE FROM tx")
    suspend fun deleteAll()

    @Query("DELETE FROM tx WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface RuleDao {
    @Query("DELETE FROM category_rule")
    suspend fun deleteAll()

    @Query("SELECT * FROM category_rule ORDER BY keyword")
    suspend fun all(): List<CategoryRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(rule: CategoryRuleEntity)
}
