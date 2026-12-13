package io.github.yuuarr.flowcast.ui.ask

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.ai.AiContext
import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.label
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class AskPeriod(val label: String) { THIS_WEEK("Minggu ini"), THIS_MONTH("Bulan ini"), LAST_MONTH("Bulan lalu") }

data class AskState(
    val period: AskPeriod = AskPeriod.THIS_MONTH,
    val question: String = "",
    val busy: Boolean = false,
    val answer: String? = null,
    val error: String? = null,
    val needsNotice: Boolean = false,
)

/** Questions about one period; only that period's rows are sent to the AI, and none when it is empty. */
class AskViewModel(
    private val repo: FlowcastRepository,
    private val provider: suspend () -> AiProvider,
    private val noticeAck: Flow<Boolean>,
    private val ackNotice: suspend () -> Unit,
    private val clock: Clock,
    /** The user's plan as text ([io.github.yuuarr.flowcast.core.ai.PlanBrief]); null when not shared. */
    private val plan: suspend () -> String? = { null },
) : ViewModel() {
    private val _state = MutableStateFlow(AskState())
    val state: StateFlow<AskState> = _state

    fun setPeriod(p: AskPeriod) = _state.update { it.copy(period = p, error = null) }
    fun setQuestion(q: String) = _state.update { it.copy(question = q, error = null) }
    fun dismissNotice() = _state.update { it.copy(needsNotice = false) }
    fun acceptNotice() {
        _state.update { it.copy(needsNotice = false) }
        viewModelScope.launch { ackNotice(); ask() }
    }

    private fun range(p: AskPeriod, today: LocalDate): Pair<LocalDateTime, LocalDateTime> = when (p) {
        AskPeriod.THIS_WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay() to
            today.plusDays(1).atStartOfDay()
        AskPeriod.THIS_MONTH -> YearMonth.from(today).let { it.atDay(1).atStartOfDay() to it.plusMonths(1).atDay(1).atStartOfDay() }
        AskPeriod.LAST_MONTH -> YearMonth.from(today).minusMonths(1)
            .let { it.atDay(1).atStartOfDay() to it.plusMonths(1).atDay(1).atStartOfDay() }
    }

    fun ask() {
        val s = _state.value
        if (s.busy) return
        if (s.question.isBlank()) { _state.update { it.copy(error = "Tulis pertanyaan dulu") }; return }
        _state.update { it.copy(busy = true, answer = null, error = null) }
        viewModelScope.launch {
            val today = LocalDate.now(clock)
            val (start, end) = range(s.period, today)
            val txs = repo.transactionsBetween(start, end)
            val planText = runCatching { plan() }.getOrNull()
            if (txs.isEmpty() && planText == null) {
                _state.update { it.copy(busy = false, answer = "Belum ada transaksi di periode ini.") }
                return@launch
            }
            if (!noticeAck.first()) {
                _state.update { it.copy(busy = false, needsNotice = true) }
                return@launch
            }
            try {
                val categories = repo.categories().first()
                val wallets = repo.wallets().first()
                val ctx = AiContext(today, categories.map { it.name }.distinct(), wallets.map { it.name },
                    categories.associate { it.id to it.name }, wallets.associate { it.id to it.name }, plan = planText)
                val label = when (s.period) {
                    AskPeriod.THIS_WEEK -> "minggu ini (${start.toLocalDate()} s.d. $today)"
                    else -> YearMonth.from(start).label()
                }
                val answer = provider().answer(s.question.trim(), label, txs, ctx)
                _state.update { it.copy(busy = false, answer = answer) }
            } catch (e: AiError) {
                _state.update { it.copy(busy = false, error = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = "Terjadi kesalahan, coba lagi sebentar.") }
            }
        }
    }
}
