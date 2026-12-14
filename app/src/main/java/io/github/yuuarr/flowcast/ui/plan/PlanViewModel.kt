package io.github.yuuarr.flowcast.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.BudgetStatus
import io.github.yuuarr.flowcast.core.GoalProgress
import io.github.yuuarr.flowcast.core.MonthlyAverages
import io.github.yuuarr.flowcast.core.Planning
import io.github.yuuarr.flowcast.core.Projection
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.SafeToSpend
import io.github.yuuarr.flowcast.core.Scenario
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Goal
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.core.ai.PlanAi
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

data class BudgetItem(val category: Category, val status: BudgetStatus)
data class GoalItem(val goal: Goal, val progress: GoalProgress)
data class BillDue(val recurring: Recurring, val month: YearMonth, val date: LocalDate)

/** Money already spoken for until the next payday. */
data class Reserved(val bills: Long = 0, val goalPlan: Long = 0, val savedInGoals: Long = 0, val debts: Long = 0) {
    val total: Long get() = bills + goalPlan + savedInGoals + debts
}

data class PlanState(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.MIN,
    val payday: Int? = null,
    val balance: Long = 0,
    val safe: SafeToSpend? = null,
    val reserved: Reserved = Reserved(),
    val budgets: List<BudgetItem> = emptyList(),
    val recurring: List<Recurring> = emptyList(),
    val pending: List<BillDue> = emptyList(),
    val goals: List<GoalItem> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val averages: MonthlyAverages = MonthlyAverages(0, 0, 0),
    val wallets: List<Wallet> = emptyList(),
    /** Expense categories the user can budget (internal ones hidden). */
    val categories: List<Category> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val error: String? = null,
    /** Average monthly spending per expense category name (last 3 full months). */
    val categoryAverages: Map<String, Long> = emptyMap(),
    /** True when [categoryAverages] is this month so far, projected to the whole month (no full month of data yet). */
    val averagesEstimated: Boolean = false,
    /** Monthly income/expense behind [categoryAverages] (projected when estimated). */
    val budgetBasis: MonthlyAverages = MonthlyAverages(0, 0, 0),
    val ai: PlanAiState = PlanAiState(),
)

/** Results of the AI helpers on the Rencana tab. */
data class PlanAiState(
    val busy: Boolean = false,
    val error: String? = null,
    val budgets: List<PlanAi.BudgetSuggestion>? = null,
    val whatIf: String? = null,
    /** The AI privacy notice must be accepted first; the request runs right after. */
    val needsNotice: Boolean = false,
)

internal data class Base(
    val wallets: List<Wallet>, val categories: List<Category>, val txs: List<io.github.yuuarr.flowcast.core.model.Tx>,
    val balances: Map<Long, Long>, val payday: Int?,
)

internal data class PlanData(
    val budgets: List<io.github.yuuarr.flowcast.core.model.Budget>, val recurring: List<Recurring>,
    val goals: List<Goal>, val deposits: List<io.github.yuuarr.flowcast.core.model.GoalDeposit>, val debts: List<Debt>,
)

/**
 * Budgets, monthly bills, savings goals, debts and the daily safe-to-spend amount.
 * All maths lives in [Planning]; this class only gathers the data and saves the user's changes.
 */
class PlanViewModel(
    private val repo: FlowcastRepository,
    payday: Flow<Int?>,
    private val savePayday: suspend (Int?) -> Unit,
    private val clock: Clock,
    private val ai: suspend () -> AiProvider = { throw AiError.NoKey },
    private val noticeAck: Flow<Boolean> = flowOf(true),
    private val ackNotice: suspend () -> Unit = {},
) : ViewModel() {
    private var afterNotice: (() -> Unit)? = null
    private val error = MutableStateFlow<String?>(null)
    private val aiState = MutableStateFlow(PlanAiState())

    private val base = combine(repo.wallets(), repo.categories(), repo.allTransactionsFlow(), repo.balances(), payday) { w, c, t, b, p ->
        Base(w, c, t, b, p)
    }
    private val plans = combine(repo.budgets(), repo.recurring(), repo.goals(), repo.deposits(), repo.debts()) { b, r, g, d, de ->
        PlanData(b, r, g, d, de)
    }

    val state: StateFlow<PlanState> = combine(base, plans, error, aiState) { b, p, err, a ->
        buildPlan(b, p, err, LocalDate.now(clock)).copy(ai = a)
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlanState())

    private fun amount(text: String, what: String): Long? =
        Rupiah.parse(text) ?: run { error.value = "$what tidak valid (contoh: 50rb, 1,5jt)"; null }

    fun clearError() { error.value = null }

    fun setPayday(day: Int?) = viewModelScope.launch { savePayday(day?.coerceIn(1, 31)) }

    fun setBudget(categoryId: Long, text: String): Boolean {
        val limit = if (text.isBlank() || text.trim() == "0") 0L else amount(text, "Anggaran") ?: return false
        error.value = null
        viewModelScope.launch { repo.setBudget(categoryId, limit) }
        return true
    }

    fun saveRecurring(
        id: Long, name: String, type: TxType, amountText: String, walletId: Long?, categoryId: Long?, day: Int?,
    ): Boolean {
        if (name.isBlank()) { error.value = "Nama wajib diisi"; return false }
        val value = amount(amountText, "Nominal") ?: return false
        if (walletId == null) { error.value = "Pilih dompet"; return false }
        if (day == null || day !in 1..31) { error.value = "Tanggal harus 1–31"; return false }
        error.value = null
        val existing = state.value.recurring.firstOrNull { it.id == id }
        val month = YearMonth.now(clock)
        viewModelScope.launch {
            repo.saveRecurring(
                Recurring(
                    id = id, name = name.trim(), type = type, amount = value, walletId = walletId, categoryId = categoryId,
                    dayOfMonth = day, start = existing?.start ?: month,
                    // A bill whose day already passed this month is assumed paid, so it is not asked again.
                    lastPosted = existing?.lastPosted ?: if (Planning.dayIn(month, day).isBefore(LocalDate.now(clock))) month else null,
                    active = existing?.active ?: true,
                ),
            )
        }
        return true
    }

    fun deleteRecurring(id: Long) = viewModelScope.launch { repo.deleteRecurring(id) }

    fun post(bill: BillDue) = viewModelScope.launch {
        val now = LocalDateTime.now(clock).withSecond(0).withNano(0)
        val at = if (bill.date == now.toLocalDate()) now else bill.date.atTime(LocalTime.NOON)
        repo.postRecurring(bill.recurring, bill.month, at)
    }

    fun skip(bill: BillDue) = viewModelScope.launch { repo.skipRecurring(bill.recurring, bill.month) }

    fun addGoal(name: String, targetText: String, deadline: LocalDate?): Boolean {
        if (name.isBlank()) { error.value = "Nama target wajib diisi"; return false }
        val target = amount(targetText, "Target") ?: return false
        error.value = null
        viewModelScope.launch { repo.saveGoal(Goal(0, name.trim(), target, deadline, LocalDate.now(clock))) }
        return true
    }

    /** [withdraw] takes money back out of the goal. */
    fun deposit(goalId: Long, text: String, withdraw: Boolean): Boolean {
        val value = amount(text, "Nominal") ?: return false
        error.value = null
        viewModelScope.launch { repo.deposit(goalId, if (withdraw) -value else value, LocalDate.now(clock)) }
        return true
    }

    fun deleteGoal(id: Long) = viewModelScope.launch { repo.deleteGoal(id) }

    fun addDebt(person: String, kind: DebtKind, text: String, note: String, due: LocalDate?): Boolean {
        if (person.isBlank()) { error.value = "Nama orang wajib diisi"; return false }
        val value = amount(text, "Nominal") ?: return false
        error.value = null
        viewModelScope.launch {
            repo.saveDebt(Debt(0, person.trim(), kind, value, note.trim(), due, false, LocalDate.now(clock)))
        }
        return true
    }

    fun setSettled(debt: Debt, settled: Boolean) = viewModelScope.launch { repo.saveDebt(debt.copy(settled = settled)) }
    fun deleteDebt(id: Long) = viewModelScope.launch { repo.deleteDebt(id) }

    fun clearAi() { aiState.value = PlanAiState() }

    fun acceptAiNotice() {
        aiState.value = PlanAiState()
        val next = afterNotice
        afterNotice = null
        viewModelScope.launch { ackNotice(); next?.invoke() }
    }

    fun dismissAiNotice() { afterNotice = null; aiState.value = PlanAiState() }

    /** Runs one AI helper: asks for the privacy notice first, shows progress, turns failures into a message. */
    private fun runAi(retry: () -> Unit, block: suspend (AiProvider) -> PlanAiState) {
        if (aiState.value.busy) return
        aiState.value = PlanAiState(busy = true)
        viewModelScope.launch {
            aiState.value = try {
                if (!noticeAck.first()) { afterNotice = retry; PlanAiState(needsNotice = true) }
                else block(ai())
            } catch (e: AiError) {
                PlanAiState(error = e.message)
            } catch (e: Exception) {
                PlanAiState(error = "Terjadi kesalahan, coba lagi sebentar.")
            }
        }
    }

    /** Asks the AI for per-category limits based on the last three months. Nothing is saved until [applyBudgets]. */
    fun suggestBudgets() {
        val s = state.value
        if (s.categoryAverages.isEmpty()) {
            aiState.value = PlanAiState(error = "Belum ada pengeluaran yang dicatat. Catat beberapa dulu, lalu coba lagi.")
            return
        }
        runAi(::suggestBudgets) { provider ->
            val basis = if (s.averagesEstimated) "Perkiraan sebulan penuh, dihitung dari ${s.today.dayOfMonth} hari pertama bulan ini" +
                " (pengguna baru mulai mencatat; perkiraan dari ${s.today.dayOfMonth} hari)" else null
            val reply = provider.complete(PlanAi.budgetPrompt(s.categoryAverages, s.budgetBasis, basis))
            val list = PlanAi.parseBudgets(reply, s.categories.map { it.name })
            if (list.isEmpty()) PlanAiState(error = "AI belum memberi saran yang bisa dipakai, coba lagi.")
            else PlanAiState(budgets = list)
        }
    }

    fun applyBudgets(chosen: List<PlanAi.BudgetSuggestion>) {
        val byName = state.value.categories.associateBy { it.name }
        viewModelScope.launch { chosen.forEach { c -> byName[c.category]?.let { repo.setBudget(it.id, c.limit) } } }
        aiState.value = PlanAiState()
    }

    fun explainWhatIf(scenario: Scenario) {
        val s = state.value
        val projection = whatIf(scenario)
        runAi({ explainWhatIf(scenario) }) { provider -> PlanAiState(whatIf = provider.complete(PlanAi.whatIfPrompt(scenario, projection, s.brief())).trim()) }
    }

    /** Projects the coming months from today's balance and the last three months' averages. */
    fun whatIf(scenario: Scenario): Projection =
        Planning.whatIf(state.value.balance, state.value.averages, state.value.today, scenario)
}

internal fun buildPlan(b: Base, p: PlanData, err: String?, today: LocalDate): PlanState {
    val month = YearMonth.from(today)
    val active = b.wallets.filter { !it.archived }
    val balance = active.sumOf { b.balances[it.id] ?: it.openingBalance }
    val monthTxs = b.txs.filter { YearMonth.from(it.occurredAt) == month }
    val spentToday = b.txs.filter { it.type == TxType.EXPENSE && !it.isAdjustment && it.occurredAt.toLocalDate() == today }
        .sumOf { it.amount }

    val cycleStart = Planning.cycleStart(today, b.payday)
    val cycleEnd = Planning.cycleEnd(today, b.payday)
    val bills = p.recurring.filter { it.type == TxType.EXPENSE }
        .sumOf { r -> Planning.dueBetween(r, today, cycleEnd).size * r.amount }
    val goals = p.goals.map { GoalItem(it, Planning.goal(it, p.deposits, today)) }
    val goalPlan = goals.filter { it.progress.remaining > 0 }.sumOf { g ->
        val needed = g.progress.neededPerMonth ?: 0
        val thisCycle = p.deposits.filter { it.goalId == g.goal.id && !it.date.isBefore(cycleStart) }.sumOf { it.amount }
        (needed - thisCycle).coerceAtLeast(0)
    }
    val saved = goals.sumOf { it.progress.saved.coerceAtLeast(0) }
    // Debts I owe with a due date before the next payday (overdue ones included).
    val debts = p.debts.filter { d -> d.kind == DebtKind.OWE && !d.settled && d.due?.isBefore(cycleEnd) == true }
        .sumOf { it.amount }
    val reserved = Reserved(bills, goalPlan, saved, debts)
    val safe = Planning.safeToSpend(balance, spentToday, today, b.payday, bills, goalPlan + saved, debts)

    val names = b.categories.associateBy { it.id }
    return PlanState(
        loaded = true, today = today, payday = b.payday, balance = balance, safe = safe, reserved = reserved,
        budgets = Planning.budgets(p.budgets, monthTxs).mapNotNull { s -> names[s.categoryId]?.let { BudgetItem(it, s) } }
            .sortedByDescending { it.status.ratio },
        recurring = p.recurring,
        pending = p.recurring.flatMap { r -> Planning.pending(r, today).map { BillDue(r, it, Planning.dayIn(it, r.dayOfMonth)) } }
            .sortedBy { it.date },
        goals = goals,
        debts = p.debts,
        averages = Planning.monthlyAverages(b.txs, today),
        wallets = active,
        categories = b.categories.filter { it.type == TxType.EXPENSE && !it.internal },
        allCategories = b.categories.filter { !it.internal },
        error = err,
    ).withBudgetBasis(b.txs, names)
}

/**
 * Per-category monthly spending for AI budget suggestions: the last 3 full months, or, for someone who
 * only started this month, this month so far projected to the whole month.
 */
private fun PlanState.withBudgetBasis(txs: List<io.github.yuuarr.flowcast.core.model.Tx>, names: Map<Long, Category>): PlanState {
    fun named(m: Map<Long, Long>) = m.mapNotNull { (id, v) -> names[id]?.takeIf { !it.internal }?.let { it.name to v } }
        .sortedByDescending { it.second }.toMap()
    val full = named(Planning.categoryAverages(txs, today))
    if (full.isNotEmpty()) return copy(categoryAverages = full, budgetBasis = averages)
    val month = YearMonth.from(today)
    val scale = { v: Long -> v * month.lengthOfMonth() / today.dayOfMonth }
    val thisMonth = txs.filter { YearMonth.from(it.occurredAt) == month && !it.isAdjustment }
    val perCategory = thisMonth.filter { it.type == TxType.EXPENSE && it.categoryId != null }
        .groupBy { it.categoryId!! }.mapValues { (_, l) -> scale(l.sumOf { it.amount }) }
    return copy(
        categoryAverages = named(perCategory), averagesEstimated = perCategory.isNotEmpty(),
        budgetBasis = MonthlyAverages(
            // Income usually arrives once a month, so it is not scaled up.
            thisMonth.filter { it.type == TxType.INCOME }.sumOf { it.amount },
            scale(thisMonth.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }), 0,
        ),
    )
}

/** One-off read of the plan (for the widget and the reminder, outside any screen). */
suspend fun loadPlan(repo: FlowcastRepository, payday: Int?, today: LocalDate): PlanState {
    val b = Base(repo.wallets().first(), repo.categories().first(), repo.allTransactionsFlow().first(), repo.balances().first(), payday)
    val p = PlanData(repo.budgets().first(), repo.recurring().first(), repo.goals().first(), repo.deposits().first(), repo.debts().first())
    return buildPlan(b, p, null, today)
}
