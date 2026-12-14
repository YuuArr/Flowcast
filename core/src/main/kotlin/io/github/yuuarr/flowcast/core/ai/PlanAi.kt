package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.MonthlyAverages
import io.github.yuuarr.flowcast.core.Projection
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.SafeToSpend
import io.github.yuuarr.flowcast.core.Scenario
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ID = Locale.forLanguageTag("id-ID")
private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", ID)
private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", ID)
private fun LocalDate.label() = format(DAY)
private fun YearMonth.label() = format(MONTH)

/**
 * The user's plan as plain text for the AI: numbers the app already computed. People's names from
 * debts are never included, only the amount and due date.
 */
data class PlanBrief(
    val today: LocalDate,
    val payday: Int?,
    val safe: SafeToSpend?,
    val budgets: List<BudgetLine>,
    val bills: List<BillLine>,
    val goals: List<GoalLine>,
    val debts: List<DebtLine>,
    val averages: MonthlyAverages,
) {
    data class BudgetLine(val category: String, val limit: Long, val spent: Long)
    data class BillLine(val name: String, val amount: Long, val day: Int)
    data class GoalLine(
        val name: String, val target: Long, val saved: Long, val eta: LocalDate?, val deadline: LocalDate?, val neededPerMonth: Long?,
    )
    data class DebtLine(val owe: Boolean, val amount: Long, val due: LocalDate?)

    fun text(): String = buildString {
        appendLine("Hari ini ${today.label()}. Tanggal uang saku: ${payday?.let { "tiap tanggal $it" } ?: "belum diatur (dihitung sampai akhir bulan)"}.")
        safe?.let {
            appendLine("Batas aman belanja hari ini: ${Rupiah.format(it.leftToday.coerceAtLeast(0))} " +
                "(jatah ${Rupiah.format(it.perDay)}/hari sampai ${it.cycleEnd.minusDays(1).label()}, ${it.daysLeft} hari). " +
                "Uang bebas sampai uang saku: ${Rupiah.format(it.free)}.")
        }
        appendLine("Rata-rata ${averages.months} bulan: masuk ${Rupiah.format(averages.income)}, keluar ${Rupiah.format(averages.expense)} per bulan.")
        if (budgets.isNotEmpty()) {
            appendLine("Anggaran bulan ini:")
            budgets.forEach { b ->
                val pct = if (b.limit > 0) b.spent * 100 / b.limit else 0
                appendLine("- ${b.category}: terpakai ${Rupiah.format(b.spent)} dari ${Rupiah.format(b.limit)} ($pct%)")
            }
        }
        if (bills.isNotEmpty()) {
            appendLine("Tagihan rutin:")
            bills.forEach { appendLine("- ${it.name} ${Rupiah.format(it.amount)} tiap tanggal ${it.day}") }
        }
        if (goals.isNotEmpty()) {
            appendLine("Target tabungan:")
            goals.forEach { g ->
                val eta = g.eta?.let { ", perkiraan tercapai ${it.label()}" } ?: ", belum bisa diperkirakan"
                val deadline = g.deadline?.let { d -> ", tenggat ${d.label()}" + (g.neededPerMonth?.let { " (butuh ${Rupiah.format(it)}/bulan)" } ?: "") } ?: ""
                appendLine("- ${g.name}: ${Rupiah.format(g.saved)} dari ${Rupiah.format(g.target)}$eta$deadline")
            }
        }
        if (debts.isNotEmpty()) {
            appendLine("Utang & piutang yang belum lunas:")
            debts.forEach { d ->
                val due = d.due?.let { ", jatuh tempo ${it.label()}" } ?: ""
                appendLine("- " + (if (d.owe) "Aku berutang " else "Orang lain berutang padaku ") + Rupiah.format(d.amount) + due)
            }
        }
    }.trimEnd()
}

/** Prompts and parsing for the AI helpers on the Rencana tab. */
object PlanAi {
    data class BudgetSuggestion(val category: String, val limit: Long, val reason: String)

    /** [basis] replaces the "average of N months" line when the numbers are an estimate (e.g. a new user). */
    fun budgetPrompt(perCategory: Map<String, Long>, averages: MonthlyAverages, basis: String? = null): String = """
        Kamu membantu pengguna Indonesia menyusun anggaran bulanan per kategori pengeluaran.
        ${basis ?: "Rata-rata ${averages.months} bulan terakhir"}: pemasukan ${Rupiah.format(averages.income)}, pengeluaran ${Rupiah.format(averages.expense)} per bulan.
        Pengeluaran rata-rata per kategori per bulan (dihitung aplikasi, jangan diubah):
        ${perCategory.entries.joinToString("\n") { "- ${it.key}: ${Rupiah.format(it.value)}" }}
        Usulkan batas per kategori yang realistis: total di bawah pemasukan, sisakan untuk menabung, kategori boros sedikit diturunkan.
        Pakai HANYA kategori di atas. Keluarkan HANYA JSON: {"budgets":[{"category":string,"limit":integer,"reason":string}]}
        reason = satu kalimat pendek Bahasa Indonesia.
    """.trimIndent()

    /** Reads the AI's suggestions; drops unknown categories and non-positive limits, rounds up to Rp5.000. */
    fun parseBudgets(reply: String, categories: List<String>): List<BudgetSuggestion> {
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyList()
        val root = runCatching { Json.parseToJsonElement(reply.substring(start, end + 1)).jsonObject }.getOrNull() ?: return emptyList()
        val items = runCatching { root["budgets"]!!.jsonArray }.getOrNull() ?: return emptyList()
        return items.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val name = o["category"]?.jsonPrimitive?.contentOrNull?.trim() ?: return@mapNotNull null
            val known = categories.firstOrNull { it.equals(name, ignoreCase = true) } ?: return@mapNotNull null
            val limit = o["limit"]?.jsonPrimitive?.longOrNull?.takeIf { it > 0 } ?: return@mapNotNull null
            val rounded = (limit + 4_999) / 5_000 * 5_000
            BudgetSuggestion(known, rounded, o["reason"]?.jsonPrimitive?.contentOrNull.orEmpty().trim())
        }.distinctBy { it.category }
    }

    fun whatIfPrompt(scenario: Scenario, projection: Projection, brief: PlanBrief): String {
        val changes = listOfNotNull(
            scenario.extraMonthlyExpense.takeIf { it > 0 }?.let { "cicilan/biaya baru ${Rupiah.format(it)} per bulan" },
            scenario.oneTimeCost.takeIf { it > 0 }?.let { "pengeluaran sekali bayar ${Rupiah.format(it)} di bulan pertama" },
            scenario.extraMonthlyIncome.takeIf { it > 0 }?.let { "tambahan pemasukan ${Rupiah.format(it)} per bulan" },
        ).ifEmpty { listOf("tidak ada perubahan") }
        val rows = projection.baseline.zip(projection.scenario).joinToString("\n") { (b, s) ->
            "- ${b.month.label()}: tanpa perubahan ${Rupiah.format(b.balance)}, dengan perubahan ${Rupiah.format(s.balance)}"
        }
        val negative = projection.firstNegative?.let { "Saldo mulai minus di ${it.label()}." } ?: "Saldo tidak pernah minus dalam periode ini."
        return """
            Jelaskan hasil simulasi keuangan ini kepada pengguna Indonesia dalam 3–5 kalimat santai, lalu beri 2 saran konkret.
            Pakai HANYA angka di bawah (sudah dihitung aplikasi); jangan menghitung ulang atau mengarang angka.
            Perubahan yang disimulasikan: ${changes.joinToString("; ")}.
            Saldo akhir bulan:
            $rows
            $negative
            Rencana keuangan pengguna:
            ${brief.text()}
        """.trimIndent()
    }
}
