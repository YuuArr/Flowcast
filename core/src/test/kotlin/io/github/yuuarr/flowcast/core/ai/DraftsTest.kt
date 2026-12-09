package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DraftsTest {
    private val ctx = AiContext(
        today = LocalDate.of(2026, 12, 9),
        categories = listOf("Makan", "Minuman & Jajan", "Transportasi", "Lainnya", "Gaji/Uang Saku"),
        wallets = listOf("Tunai", "DANA"),
    )
    private val names = mapOf(1L to "Makan", 2L to "Minuman & Jajan")

    private fun parse(json: String, rules: List<CategoryRule> = emptyList()) = Drafts.fromJson(json, ctx, rules, names)

    private fun one(amount: String, category: String = "Makan") =
        """{"transactions":[{"type":"EXPENSE","amount":$amount,"category":"$category","wallet":"DANA","merchant":null,"note":"nasi","date":"2026-12-08"}]}"""

    @Test fun invalid_ai_output_never_becomes_valid_draft() {
        assertThrows(AiError.BadResponse::class.java) { parse("maaf, saya tidak bisa") }
        assertThrows(AiError.BadResponse::class.java) { parse("""{"items":[]}""") }

        for (bad in listOf("0", "-15000", "100000001", "15000.5", "\"lima ribu\"")) {
            val d = parse(one(bad)).single()
            assertTrue("amount $bad must be flagged", d.flagged)
            assertTrue(d.reason!!.contains("Nominal"))
        }

        val unknown = parse(one("15000", category = "Kripto")).single()
        assertNull(unknown.categoryName)
        assertTrue(unknown.flagged)

        val ok = parse("```json\n" + one("15000") + "\n```").single()
        assertFalse(ok.flagged)
        assertEquals(15_000L, ok.amount)
        assertEquals("Makan", ok.categoryName)
        assertEquals("DANA", ok.walletName)
        assertEquals(TxType.EXPENSE, ok.type)
        assertEquals(LocalDate.of(2026, 12, 8), ok.occurredAt!!.toLocalDate())
    }

    @Test fun rule_overrides_ai_category() {
        val json = """{"transactions":[{"type":"EXPENSE","amount":25000,"category":"Minuman & Jajan","wallet":null,"merchant":"Kopi Kenangan","note":"kopi susu","date":null}]}"""
        val d = parse(json, rules = listOf(CategoryRule("kopi kenangan", 1L))).single()
        assertEquals("Makan", d.categoryName)
        assertFalse(d.flagged)
        assertNull(d.walletName)
    }

    @Test fun missing_date_defaults_today() {
        val json = """{"transactions":[{"type":"INCOME","amount":500000,"category":"Gaji/Uang Saku","wallet":"Tunai","merchant":null,"note":"uang saku","date":null},
            {"type":"EXPENSE","amount":5000,"category":"Lainnya","note":"parkir"}]}"""
        val drafts = parse(json)
        assertEquals(2, drafts.size)
        drafts.forEach { assertEquals(ctx.today, it.occurredAt!!.toLocalDate()) }
        assertFalse(drafts.any { it.flagged })
    }
}
