package io.github.yuuarr.flowcast.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import io.github.yuuarr.flowcast.core.model.TxType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/**
 * A transaction read from a payment notification, waiting for the user to review it.
 * Only the parsed fields are kept, never the notification's full text.
 */
@Entity(tableName = "notif_drafts", indices = [Index(value = ["dedupeKey"], unique = true)])
data class NotifDraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val app: String,
    val type: TxType,
    val amount: Long,
    val merchant: String?,
    val occurredAt: LocalDateTime,
    /** Same app + amount + minute = the same transaction (apps often post twice). */
    val dedupeKey: String,
)

@Dao
interface NotifDao {
    @Query("SELECT * FROM notif_drafts ORDER BY occurredAt DESC")
    fun observe(): Flow<List<NotifDraftEntity>>

    @Query("SELECT * FROM notif_drafts ORDER BY occurredAt DESC")
    suspend fun all(): List<NotifDraftEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(d: NotifDraftEntity): Long

    @Query("DELETE FROM notif_drafts WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)
}
