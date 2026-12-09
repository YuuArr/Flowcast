package io.github.yuuarr.flowcast.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.MonthSummary
import io.github.yuuarr.flowcast.core.Summary
import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.YearMonth

data class SummaryState(
    val month: YearMonth,
    val summary: MonthSummary? = null,
    val insight: String? = null,
    val insightBusy: Boolean = false,
)

/** Numbers come from the app; the AI only adds an optional insight sentence on request. */
@OptIn(ExperimentalCoroutinesApi::class)
class SummaryViewModel(
    private val repo: FlowcastRepository,
    private val provider: suspend () -> AiProvider,
    private val noticeAck: Flow<Boolean>,
    clock: Clock,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now(clock))
    private val insight = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val state: StateFlow<SummaryState> = combine(
        month.flatMapLatest { m ->
            combine(repo.transactions(m), repo.transactions(m.minusMonths(1)), repo.categories()) { cur, prev, cats ->
                m to Summary.summarize(m, cur, prev, cats)
            }
        },
        insight,
    ) { (m, summary), (text, busy) -> SummaryState(m, summary, text, busy) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SummaryState(YearMonth.now(clock)))

    fun setMonth(m: YearMonth) {
        insight.value = null to false
        month.value = m
    }

    fun loadInsight() {
        if (insight.value.second) return
        insight.update { it.first to true }
        viewModelScope.launch {
            val m = month.value
            val summary = state.first { it.summary != null && it.month == m }.summary!!
            val text = when {
                summary.totalExpense == 0L -> "Belum ada pengeluaran bulan ini."
                !noticeAck.first() -> "Setujui pemberitahuan AI dulu di menu \"Catat dengan AI\"."
                else -> runCatching { provider().insight(summary) }.getOrElse { "Insight AI tidak tersedia" }
            }
            insight.value = text to false
        }
    }
}
