package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class QuickParseTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val ctx = AiContext(
        today = today,
        categories = listOf("Makan", "Minuman & Jajan", "Transportasi", "Pulsa & Internet", "Belanja", "Gaji/Uang Saku", "Lainnya"),
        wallets = listOf("Tunai", "DANA", "Bank"),
        categoryNames = mapOf(1L to "Makan", 5L to "Belanja"),
    )

    private fun one(text: String, c: AiContext = ctx) = QuickParse.parse(text, c)!!.single()

    @Test fun simple_expenses() {
        one("beli makan 5k").let {
            assertEquals(TxType.EXPENSE, it.type); assertEquals(5_000L, it.amount)
            assertEquals("Makan", it.categoryName); assertEquals("Beli makan", it.merchant)
        }
        one("bayar parkir 7k").let { assertEquals(7_000L, it.amount); assertEquals("Transportasi", it.categoryName) }
        one("kopi susu 18rb pakai dana").let {
            assertEquals(18_000L, it.amount); assertEquals("Minuman & Jajan", it.categoryName)
            assertEquals("DANA", it.walletName); assertEquals("Kopi susu", it.merchant)
        }
        one("pulsa Rp 25.000").let { assertEquals(25_000L, it.amount); assertEquals("Pulsa & Internet", it.categoryName) }
        one("bensin 1,5 jt").let { assertEquals(1_500_000L, it.amount); assertEquals("Transportasi", it.categoryName) }
        one("jajan goceng tunai").let { assertEquals(5_000L, it.amount); assertEquals("Tunai", it.walletName) }
    }

    @Test fun small_counts_are_not_amounts() {
        one("beli 2 bakso 10k").let { assertEquals(10_000L, it.amount); assertEquals("Makan", it.categoryName) }
    }

    @Test fun income_words_make_income() {
        one("gaji 3jt masuk bank").let {
            assertEquals(TxType.INCOME, it.type); assertEquals(3_000_000L, it.amount)
            assertEquals("Gaji/Uang Saku", it.categoryName); assertEquals("Bank", it.walletName)
        }
    }

    @Test fun several_items_in_one_line() {
        val d = QuickParse.parse("makan 15rb, parkir 2rb dan es teh 5k", ctx)!!
        assertEquals(listOf(15_000L, 2_000L, 5_000L), d.map { it.amount })
        assertEquals(listOf("Makan", "Transportasi", "Minuman & Jajan"), d.map { it.categoryName })
    }

    @Test fun unknown_words_go_to_Lainnya_and_rules_win() {
        assertEquals("Lainnya", one("fotokopi 3k").categoryName)
        val withRule = ctx.copy(rules = listOf(CategoryRule("indomaret", 5L)))
        assertEquals("Belanja", one("indomaret makan 20rb", withRule).categoryName)
    }

    @Test fun kemarin_moves_the_date() {
        assertEquals(today.minusDays(1), one("kemarin makan 12rb").occurredAt!!.toLocalDate())
        assertNull(one("makan 12rb").occurredAt)
    }

    @Test fun returns_null_when_it_cannot_read_everything() {
        assertNull(QuickParse.parse("tadi beli makan", ctx))
        assertNull(QuickParse.parse("makan 15rb, parkir", ctx))
        assertNull(QuickParse.parse("   ", ctx))
    }
}
