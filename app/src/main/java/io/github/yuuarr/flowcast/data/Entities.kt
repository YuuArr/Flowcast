package io.github.yuuarr.flowcast.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import java.time.LocalDateTime

@Entity(tableName = "wallet")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val openingBalance: Long,
    val archived: Boolean = false,
    val position: Int = 0,
)

@Entity(tableName = "category")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: TxType,
    val icon: String,
    val internal: Boolean = false,
    val position: Int = 0,
)

@Entity(
    tableName = "tx",
    foreignKeys = [
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["walletId"]),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["toWalletId"]),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("walletId"), Index("toWalletId"), Index("categoryId"), Index("occurredAt")],
)
data class TxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TxType,
    val amount: Long,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String,
    val merchant: String?,
    /** ISO-8601 local date-time ("2026-12-09T12:30"); sorts correctly as text. */
    val occurredAt: LocalDateTime,
    val source: TxSource,
    val isAdjustment: Boolean,
)

@Entity(tableName = "category_rule")
data class CategoryRuleEntity(
    @PrimaryKey val keyword: String,
    val categoryId: Long,
)

class Converters {
    @TypeConverter fun fromDateTime(value: LocalDateTime): String = value.toString()
    @TypeConverter fun toDateTime(value: String): LocalDateTime = LocalDateTime.parse(value)
}

fun WalletEntity.toModel() = Wallet(id, name, openingBalance, archived)
fun CategoryEntity.toModel() = Category(id, name, type, icon, internal)
fun TxEntity.toModel() =
    Tx(id, type, amount, walletId, toWalletId, categoryId, note, merchant, occurredAt, source, isAdjustment)
fun Tx.toEntity() =
    TxEntity(id, type, amount, walletId, toWalletId, categoryId, note, merchant, occurredAt, source, isAdjustment)
fun CategoryRuleEntity.toModel() = CategoryRule(keyword, categoryId)
