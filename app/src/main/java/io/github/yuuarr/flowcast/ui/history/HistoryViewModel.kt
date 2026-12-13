package io.github.yuuarr.flowcast.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Wallet
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.TxRow
import io.github.yuuarr.flowcast.ui.toRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

data class HistoryFilter(
    val month: YearMonth,
    val walletId: Long? = null,
    val categoryId: Long? = null,
    /** Non-blank: search every month by name, detail, category or amount. */
    val query: String = "",
    /** Calendar tap: only this day. */
    val day: LocalDate? = null,
)

data class HistoryState(
    val month: YearMonth,
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val items: List<TxRow> = emptyList(),
    val query: String = "",
    val day: LocalDate? = null,
    /** Spending per day of [month] (real expenses only), for the calendar. */
    val dailyExpense: Map<LocalDate, Long> = emptyMap(),
)

/** True when [row] matches [query]: words in the name, detail or category, or an amount like "18rb". */
fun matches(row: TxRow, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    val amount = io.github.yuuarr.flowcast.core.Rupiah.parse(q)
    if (amount != null && amount == row.amount) return true
    val hay = listOfNotNull(row.title, row.tx.note, row.tx.merchant, row.categoryName).joinToString(" ").lowercase()
    return q.split(Regex("""\s+""")).all { hay.contains(it) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(repo: FlowcastRepository, clock: Clock) : ViewModel() {
    private val filter = MutableStateFlow(HistoryFilter(YearMonth.now(clock)))

    val state: StateFlow<HistoryState> = filter.flatMapLatest { f ->
        val source = if (f.query.isBlank()) repo.transactions(f.month) else repo.allTransactionsFlow()
        combine(repo.wallets(), repo.categories(), source) { wallets, categories, txs ->
            val filtered = txs.filter { tx ->
                (f.walletId == null || tx.walletId == f.walletId || tx.toWalletId == f.walletId) &&
                    (f.categoryId == null || tx.categoryId == f.categoryId)
            }
            HistoryState(
                month = f.month, walletId = f.walletId, categoryId = f.categoryId, query = f.query, day = f.day,
                wallets = wallets, categories = categories.filter { !it.internal },
                items = filtered.filter { f.day == null || it.occurredAt.toLocalDate() == f.day }
                    .map { it.toRow(wallets, categories) }.filter { matches(it, f.query) }
                    .sortedByDescending { it.tx.occurredAt },
                dailyExpense = if (f.query.isNotBlank()) emptyMap() else filtered
                    .filter { it.type == io.github.yuuarr.flowcast.core.model.TxType.EXPENSE && !it.isAdjustment }
                    .groupBy { it.occurredAt.toLocalDate() }.mapValues { (_, l) -> l.sumOf { it.amount } },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HistoryState(month = YearMonth.now(clock)))

    fun setMonth(month: YearMonth) = filter.update { it.copy(month = month, day = null) }
    fun setQuery(text: String) = filter.update { it.copy(query = text, day = null) }
    /** Tapping the selected day again shows the whole month. */
    fun selectDay(day: LocalDate?) = filter.update { it.copy(day = if (it.day == day) null else day) }
    fun filterWallet(id: Long?) = filter.update { it.copy(walletId = id) }
    fun filterCategory(id: Long?) = filter.update { it.copy(categoryId = id) }
}
