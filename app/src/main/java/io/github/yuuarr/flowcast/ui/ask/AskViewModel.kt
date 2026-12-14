package io.github.yuuarr.flowcast.ui.ask

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.ai.AiContext
import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.core.ai.AskRange
import io.github.yuuarr.flowcast.core.ai.AskScope
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.label
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

data class AskState(
    val question: String = "",
    val busy: Boolean = false,
    /** Seconds since the question was sent, while [busy]. */
    val elapsed: Int = 0,
    val answer: String? = null,
    /** The period the app read from the question, shown with the answer ("Januari 2026"). */
    val scope: String? = null,
    val error: String? = null,
    val needsNotice: Boolean = false,
)

/**
 * Questions about any period. The app reads the period from the question ([AskScope.detect]); the AI
 * gets that period's rows (this month when none is named, at most [MAX_ROWS]) plus a month-by-month
 * summary of the whole history, which keeps the prompt small and the answer fast.
 */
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

    fun setQuestion(q: String) = _state.update { it.copy(question = q, error = null) }
    fun dismissNotice() = _state.update { it.copy(needsNotice = false) }
    fun acceptNotice() {
        _state.update { it.copy(needsNotice = false) }
        viewModelScope.launch { ackNotice(); ask() }
    }

    fun ask() {
        val s = _state.value
        if (s.busy) return
        if (s.question.isBlank()) { _state.update { it.copy(error = "Tulis pertanyaan dulu") }; return }
        _state.update { it.copy(busy = true, elapsed = 0, answer = null, scope = null, error = null) }
        viewModelScope.launch {
            val today = LocalDate.now(clock)
            val all = repo.allTransactions()
            val planText = runCatching { plan() }.getOrNull()
            if (all.isEmpty() && planText == null) {
                _state.update { it.copy(busy = false, answer = "Belum ada transaksi yang dicatat.") }
                return@launch
            }
            if (!noticeAck.first()) {
                _state.update { it.copy(busy = false, needsNotice = true) }
                return@launch
            }
            val range = AskScope.detect(s.question, today) ?: YearMonth.from(today).let {
                AskRange(it.atDay(1), it.plusMonths(1).atDay(1), it.label())
            }
            val inRange = all.filter { it.occurredAt.toLocalDate().let { d -> d >= range.start && d < range.endExclusive } }
            // A long period's rows would make the prompt slow; its monthly summary already has the totals.
            val rows = if (inRange.size > MAX_ROWS) emptyList() else inRange
            val ticker = launch { while (true) { delay(1_000); _state.update { it.copy(elapsed = it.elapsed + 1) } } }
            try {
                val categories = repo.categories().first()
                val wallets = repo.wallets().first()
                val names = categories.associate { it.id to it.name }
                val ctx = AiContext(today, categories.map { it.name }.distinct(), wallets.map { it.name },
                    names, wallets.associate { it.id to it.name }, plan = planText,
                    history = AskScope.history(all, names, today))
                val answer = provider().answer(s.question.trim(), range.label, rows, ctx)
                _state.update { it.copy(busy = false, answer = answer, scope = range.label) }
            } catch (e: AiError) {
                _state.update { it.copy(busy = false, error = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = "Terjadi kesalahan, coba lagi sebentar.") }
            } finally {
                ticker.cancel()
            }
        }
    }

    companion object {
        /** Most transaction rows sent with one question (a busy month is about 150). */
        const val MAX_ROWS = 300
    }
}
