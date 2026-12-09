package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.MonthSummary
import io.github.yuuarr.flowcast.core.model.Tx

/** Scriptable provider for tests: returns [drafts]/[reply] or throws [error], and records calls. */
class FakeAiProvider(
    var drafts: List<DraftTx> = emptyList(),
    var reply: String = "jawaban",
    var error: AiError? = null,
) : AiProvider {
    val extractInputs = mutableListOf<AiInput>()
    val answeredTxs = mutableListOf<List<Tx>>()
    var insightCalls = 0

    override suspend fun extract(input: AiInput, ctx: AiContext): List<DraftTx> {
        extractInputs += input
        error?.let { throw it }
        return drafts
    }

    override suspend fun answer(question: String, periodLabel: String, txs: List<Tx>, ctx: AiContext): String {
        answeredTxs += txs
        error?.let { throw it }
        return reply
    }

    override suspend fun insight(summary: MonthSummary): String {
        insightCalls++
        error?.let { throw it }
        return reply
    }
}
