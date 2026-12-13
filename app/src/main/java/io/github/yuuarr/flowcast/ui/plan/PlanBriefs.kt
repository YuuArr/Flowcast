package io.github.yuuarr.flowcast.ui.plan

import io.github.yuuarr.flowcast.core.ai.PlanBrief
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.TxType

/** The plan as the AI sees it: computed numbers only, no names of people. */
fun PlanState.brief(): PlanBrief = PlanBrief(
    today = today,
    payday = payday,
    safe = safe,
    budgets = budgets.map { PlanBrief.BudgetLine(it.category.name, it.status.limit, it.status.spent) },
    bills = recurring.filter { it.active && it.type == TxType.EXPENSE }.map { PlanBrief.BillLine(it.name, it.amount, it.dayOfMonth) },
    goals = goals.map {
        PlanBrief.GoalLine(it.goal.name, it.goal.target, it.progress.saved, it.progress.eta, it.goal.deadline, it.progress.neededPerMonth)
    },
    debts = debts.filter { !it.settled }.map { PlanBrief.DebtLine(it.kind == DebtKind.OWE, it.amount, it.due) },
    averages = averages,
)
