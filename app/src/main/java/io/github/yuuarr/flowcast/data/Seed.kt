package io.github.yuuarr.flowcast.data

import io.github.yuuarr.flowcast.core.model.TxType

/** Default wallets and categories created on first launch (the user can rename or add). */
object Seed {
    const val ADJUSTMENT_CATEGORY = "Penyesuaian saldo"

    val wallets = listOf("Tunai", "DANA", "Bank")

    val expenseCategories = listOf(
        "Makan" to "restaurant",
        "Minuman & Jajan" to "local_cafe",
        "Transportasi" to "directions_bus",
        "Belanja" to "shopping_bag",
        "Pulsa & Internet" to "wifi",
        "Tagihan" to "receipt_long",
        "Kos/Rumah" to "home",
        "Kesehatan" to "medical_services",
        "Hiburan" to "movie",
        "Pendidikan" to "school",
        "Lainnya" to "more_horiz",
    )

    val incomeCategories = listOf(
        "Gaji/Uang Saku" to "payments",
        "Lainnya" to "more_horiz",
    )

    suspend fun populate(db: FlowcastDatabase) {
        wallets.forEachIndexed { i, name -> db.wallets().insert(WalletEntity(name = name, openingBalance = 0, position = i)) }
        expenseCategories.forEachIndexed { i, (name, icon) ->
            db.categories().insert(CategoryEntity(name = name, type = TxType.EXPENSE, icon = icon, position = i))
        }
        incomeCategories.forEachIndexed { i, (name, icon) ->
            db.categories().insert(CategoryEntity(name = name, type = TxType.INCOME, icon = icon, position = i))
        }
        db.categories().insert(
            CategoryEntity(name = ADJUSTMENT_CATEGORY, type = TxType.EXPENSE, icon = "tune", internal = true, position = 99),
        )
    }
}
