package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.MonthPoint
import io.github.yuuarr.flowcast.core.MonthlyAverages
import io.github.yuuarr.flowcast.core.Projection
import io.github.yuuarr.flowcast.core.SafeToSpend
import io.github.yuuarr.flowcast.core.Scenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PlanAiTest {
    private val today = LocalDate.of(2026, 12, 13)

    private val brief = PlanBrief(
        today = today,
        payday = 25,
        safe = SafeToSpend(LocalDate.of(2026, 12, 25), 12, 600_000, 50_000, 30_000),
        budgets = listOf(PlanBrief.BudgetLine("Makan", 600_000, 450_000)),
        bills = listOf(PlanBrief.BillLine("Kos", 700_000, 20)),
        goals = listOf(PlanBrief.GoalLine("Laptop", 6_000_000, 1_050_000, LocalDate.of(2028, 10, 25), LocalDate.of(2027, 8, 1), 618_750)),
        debts = listOf(PlanBrief.DebtLine(owe = true, amount = 150_000, due = LocalDate.of(2026, 12, 20))),
        averages = MonthlyAverages(1_500_000, 1_010_000, 3),
    )

    @Test
    fun brief_lists_plan_without_peoples_names() {
        val text = brief.text()
        assertTrue(text, text.contains("Batas aman belanja hari ini: Rp30.000 (jatah Rp50.000/hari sampai 24 Des 2026, 12 hari)"))
        assertTrue(text, text.contains("- Makan: terpakai Rp450.000 dari Rp600.000 (75%)"))
        assertTrue(text, text.contains("- Kos Rp700.000 tiap tanggal 20"))
        assertTrue(text, text.contains("- Laptop: Rp1.050.000 dari Rp6.000.000, perkiraan tercapai 25 Okt 2028, tenggat 1 Agu 2027 (butuh Rp618.750/bulan)"))
        assertTrue(text, text.contains("- Aku berutang Rp150.000, jatuh tempo 20 Des 2026"))
        assertTrue(text, text.contains("Rata-rata 3 bulan: masuk Rp1.500.000, keluar Rp1.010.000 per bulan"))
    }

    @Test
    fun ask_prompt_includes_plan_when_given() {
        val ctx = AiContext(today, listOf("Makan"), listOf("DANA"), plan = brief.text())
        val prompt = Prompts.answer("Amankah beli sepatu 400rb?", "Bulan ini", emptyList(), ctx)
        assertTrue(prompt.contains("Rencana keuangan pengguna"))
        assertTrue(prompt.contains("Batas aman belanja hari ini"))
        val plain = Prompts.answer("x", "Bulan ini", emptyList(), AiContext(today, listOf("Makan"), listOf("DANA")))
        assertFalse(plain.contains("Rencana keuangan pengguna"))
    }

    @Test
    fun budget_suggestions_are_parsed_leniently_and_checked() {
        val reply = """
            Berikut saranku:
            ```json
            {"budgets":[
              {"category":"Makan","limit":612345,"reason":"rata-rata 580rb"},
              {"category":"Rokok","limit":100000,"reason":"tidak ada"},
              {"category":"Transportasi","limit":0,"reason":"nol"},
              {"category":"minuman & jajan","limit":150000,"reason":"kurangi jajan"}
            ]}
            ```
        """.trimIndent()
        val out = PlanAi.parseBudgets(reply, listOf("Makan", "Minuman & Jajan", "Transportasi"))
        assertEquals(
            listOf(
                PlanAi.BudgetSuggestion("Makan", 615_000, "rata-rata 580rb"),
                PlanAi.BudgetSuggestion("Minuman & Jajan", 150_000, "kurangi jajan"),
            ),
            out,
        )
        assertEquals(emptyList<PlanAi.BudgetSuggestion>(), PlanAi.parseBudgets("maaf, tidak bisa", listOf("Makan")))
    }

    @Test
    fun budget_prompt_uses_category_averages() {
        val p = PlanAi.budgetPrompt(mapOf("Makan" to 580_000L, "Transportasi" to 210_000L), MonthlyAverages(1_500_000, 1_010_000, 3))
        assertTrue(p, p.contains("- Makan: Rp580.000"))
        assertTrue(p, p.contains("\"budgets\""))
    }

    @Test
    fun what_if_prompt_gives_computed_numbers() {
        val projection = Projection(
            baseline = listOf(MonthPoint(YearMonth.of(2027, 1), 7_000_000)),
            scenario = listOf(MonthPoint(YearMonth.of(2027, 1), 5_500_000)),
            firstNegative = null,
        )
        val p = PlanAi.whatIfPrompt(Scenario(extraMonthlyExpense = 1_500_000, months = 1), projection, brief)
        assertTrue(p, p.contains("cicilan/biaya baru Rp1.500.000 per bulan"))
        assertTrue(p, p.contains("Januari 2027: tanpa perubahan Rp7.000.000, dengan perubahan Rp5.500.000"))
        assertTrue(p, p.contains("Saldo tidak pernah minus"))
    }
}
