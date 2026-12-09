package io.github.yuuarr.flowcast.core

import io.github.yuuarr.flowcast.core.model.Tx
import java.time.YearMonth

/** A month's numbers, computed by the app (never by the AI). */
data class MonthSummary(
    val month: YearMonth,
    val totalExpense: Long,
    val totalIncome: Long,
    /** Expense per category name, largest first. */
    val byCategory: List<Pair<String, Long>>,
    /** Percent change vs the previous month per category; null when last month was zero. */
    val changeVsPrevPct: Map<String, Int?>,
    val topItems: List<Tx>,
)
