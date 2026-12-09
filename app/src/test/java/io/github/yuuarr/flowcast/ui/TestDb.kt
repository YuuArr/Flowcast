package io.github.yuuarr.flowcast.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yuuarr.flowcast.data.FlowcastDatabase
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneOffset

/** In-memory database with the default seed, plus a fixed clock (9 Dec 2026, 10:00). */
class TestDb {
    val db: FlowcastDatabase = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), FlowcastDatabase::class.java,
    ).allowMainThreadQueries().build()
    val repo = FlowcastRepository(db)
    val now: LocalDateTime = LocalDateTime.of(2026, 12, 9, 10, 0)
    val clock: Clock = Clock.fixed(now.toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    suspend fun seed() = repo.seedIfEmpty()
    suspend fun wallet(name: String) = repo.wallets().first().single { it.name == name }.id
    suspend fun category(name: String, internal: Boolean = false) =
        repo.categories().first().first { it.name == name && it.internal == internal }.id
    fun close() = db.close()
}
