package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.Ledger
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Days a question asks about, [start] inclusive and [endExclusive] exclusive. */
data class AskRange(val start: LocalDate, val endExclusive: LocalDate, val label: String)

/**
 * Ask AI without a period picker: the app reads the period from the question itself (on the phone,
 * no AI needed) and gives the AI that period's rows plus a small month-by-month summary of the whole
 * history. Sending a year of raw rows instead made answers slow enough to time out.
 */
object AskScope {
    /** Months of history in [history]; older months are left out. */
    const val HISTORY_MONTHS = 24L

    private val ID = Locale.forLanguageTag("id-ID")
    private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", ID)
    private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", ID)
    private val SHORT_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", ID)

    private val MONTHS = listOf(
        "januari|jan", "februari|pebruari|feb|peb", "maret|mar", "april|apr", "mei", "juni|jun",
        "juli|jul", "agustus|agu|agt|ags|agus", "september|sept|sep", "oktober|okt", "november|nopember|nov|nop",
        "desember|des",
    ).map { Regex("""\b(?:$it)\b(?:\s+(\d{4}))?""") }

    /** The period a question names, or null when it names none. Several periods become one span. */
    fun detect(question: String, today: LocalDate): AskRange? {
        val q = question.lowercase(ID)
        val found = mutableListOf<Pair<LocalDate, LocalDate>>()
        fun month(m: YearMonth) { found += m.atDay(1) to m.plusMonths(1).atDay(1) }
        val now = YearMonth.from(today)
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        if (Regex("""\bhari ini\b""").containsMatchIn(q)) found += today to today.plusDays(1)
        // "kemarin" alone is yesterday; after "bulan", "minggu", "tahun" or a month name it means "last".
        val yesterday = Regex("""(\S+)?\s*\bkemarin\b""").findAll(q).any { m ->
            val before = m.groupValues[1]
            before !in setOf("bulan", "minggu", "tahun") && MONTHS.none { it.matches(before) }
        }
        if (yesterday) found += today.minusDays(1) to today
        if (Regex("""\bminggu ini\b""").containsMatchIn(q)) found += monday to today.plusDays(1)
        if (Regex("""\bminggu (lalu|kemarin)\b""").containsMatchIn(q)) found += monday.minusWeeks(1) to monday
        if (Regex("""\bbulan ini\b""").containsMatchIn(q)) month(now)
        if (Regex("""\bbulan (lalu|kemarin)\b""").containsMatchIn(q)) month(now.minusMonths(1))
        if (Regex("""\btahun ini\b""").containsMatchIn(q)) found += today.withDayOfYear(1) to today.withDayOfYear(1).plusYears(1)
        if (Regex("""\btahun (lalu|kemarin)\b""").containsMatchIn(q)) {
            found += today.withDayOfYear(1).minusYears(1) to today.withDayOfYear(1)
        }
        Regex("""\b(\d{1,2}) bulan terakhir\b""").find(q)?.let { m ->
            val n = m.groupValues[1].toLong().coerceIn(1, HISTORY_MONTHS)
            found += now.minusMonths(n - 1).atDay(1) to now.plusMonths(1).atDay(1)
        }
        MONTHS.forEachIndexed { i, regex ->
            regex.findAll(q).forEach { m ->
                val year = m.groupValues[1].toIntOrNull()
                    ?: if (i + 1 > today.monthValue) today.year - 1 else today.year
                month(YearMonth.of(year, i + 1))
            }
        }
        if (found.isEmpty()) return null
        val start = found.minOf { it.first }
        val end = found.maxOf { it.second }
        return AskRange(start, end, label(start, end))
    }

    private fun label(start: LocalDate, end: LocalDate): String {
        val first = YearMonth.from(start)
        val wholeMonths = start.dayOfMonth == 1 && end.dayOfMonth == 1
        return when {
            wholeMonths && first.plusMonths(1).atDay(1) == end -> first.format(MONTH)
            wholeMonths -> "${first.format(MONTH)} s.d. ${YearMonth.from(end.minusDays(1)).format(MONTH)}"
            end == start.plusDays(1) -> start.format(DAY)
            else -> "${start.format(DAY)} s.d. ${end.minusDays(1).format(DAY)}"
        }
    }

    /**
     * One line per month (oldest first, up to [HISTORY_MONTHS], today's month last): income, spending,
     * spending per category (largest first) and the single largest expense. Transfers and balance
     * adjustments are not income or spending.
     */
    fun history(txs: List<Tx>, categoryNames: Map<Long, String>, today: LocalDate): String {
        val now = YearMonth.from(today)
        val byMonth = txs.groupBy { YearMonth.from(it.occurredAt) }
        val first = byMonth.keys.filter { it <= now }.minOrNull() ?: return ""
        val start = maxOf(first, now.minusMonths(HISTORY_MONTHS - 1))
        return generateSequence(start) { it.plusMonths(1) }.takeWhile { it <= now }.joinToString("\n") { m ->
            val rows = byMonth[m].orEmpty()
            val cats = Ledger.totalsByCategory(rows, TxType.EXPENSE).entries.sortedByDescending { it.value }
                .joinToString(", ") { (id, sum) -> "${categoryNames[id] ?: "Tanpa kategori"} ${Rupiah.format(sum)}" }
            val largest = rows.filter { it.type == TxType.EXPENSE && !it.isAdjustment }.maxByOrNull { it.amount }
                ?.let { t ->
                    val what = t.note.ifBlank { t.merchant ?: t.categoryId?.let(categoryNames::get) ?: "pengeluaran" }
                    "; terbesar: $what ${Rupiah.format(t.amount)} (${t.occurredAt.format(SHORT_DAY)})"
                }.orEmpty()
            "${m.format(MONTH)}${if (m == now) " (berjalan)" else ""}: masuk ${Rupiah.format(Ledger.total(rows, TxType.INCOME))}, " +
                "keluar ${Rupiah.format(Ledger.total(rows, TxType.EXPENSE))}" +
                (if (cats.isNotEmpty()) "; per kategori: $cats" else "") + largest
        }
    }
}
