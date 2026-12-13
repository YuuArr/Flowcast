package io.github.yuuarr.flowcast.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Updating the app must keep every wallet and transaction the user already has. Builds a real v1
 * database from the exported schema, then opens it with the current Room database, which runs the
 * migration and checks the resulting schema against what the code expects.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun createV1(file: File) {
        val schema = JSONObject(File("schemas/io.github.yuuarr.flowcast.data.FlowcastDatabase/1.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = e.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.version = 1
            db.execSQL("INSERT INTO wallet (id, name, openingBalance, archived, position) VALUES (1, 'DANA', 50000, 0, 0)")
            db.execSQL("INSERT INTO category (id, name, type, icon, internal, position) VALUES (1, 'Makan', 'EXPENSE', 'x', 0, 0)")
            db.execSQL(
                "INSERT INTO tx (id, type, amount, walletId, toWalletId, categoryId, note, merchant, occurredAt, source, isAdjustment) " +
                    "VALUES (1, 'EXPENSE', 15000, 1, NULL, 1, 'nasi', NULL, '2026-12-01T12:00', 'MANUAL', 0)",
            )
        }
    }

    @Test fun v1_to_latest_keeps_data_and_adds_new_tables() = runTest {
        val file = context.getDatabasePath("migrate.db").apply { parentFile?.mkdirs(); delete() }
        createV1(file)
        val db = Room.databaseBuilder(context, FlowcastDatabase::class.java, file.absolutePath)
            .addMigrations(*FlowcastDatabase.MIGRATIONS).allowMainThreadQueries().build()
        try {
            val repo = FlowcastRepository(db)
            assertEquals(listOf(15_000L), repo.allTransactions().map { it.amount })
            assertEquals(listOf("DANA"), repo.wallets().first().map { it.name })
            assertTrue(repo.budgets().first().isEmpty())
            assertTrue(repo.goals().first().isEmpty())
            assertTrue(repo.debts().first().isEmpty())
            assertTrue(repo.notifDrafts().first().isEmpty())
            assertEquals(3, db.openHelper.readableDatabase.version)
        } finally {
            db.close()
        }
    }
}
