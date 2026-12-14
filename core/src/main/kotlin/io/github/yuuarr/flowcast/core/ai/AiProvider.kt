package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.MonthSummary
import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import java.time.LocalDate
import java.time.LocalDateTime

sealed interface AiInput {
    data class Text(val text: String) : AiInput
    class Image(val jpeg: ByteArray, val hint: String?) : AiInput
}

/** A transaction proposed by the AI. Never saved until the user reviews it. */
data class DraftTx(
    val type: TxType,
    val amount: Long,
    val categoryName: String?,
    val walletName: String?,
    val merchant: String?,
    val note: String,
    val occurredAt: LocalDateTime?,
    /** True when something looks wrong; the user must fix it before saving. */
    val flagged: Boolean,
    val reason: String?,
)

/**
 * What the AI may know: today's date and the user's category and wallet names.
 * The id → name maps let providers show names instead of ids in Ask-AI rows.
 */
data class AiContext(
    val today: LocalDate,
    val categories: List<String>,
    val wallets: List<String>,
    val categoryNames: Map<Long, String> = emptyMap(),
    val walletNames: Map<Long, String> = emptyMap(),
    /** Learned "merchant/keyword → category" rules; they beat the AI's category. */
    val rules: List<CategoryRule> = emptyList(),
    /** The user's plan ([PlanBrief.text]) for Ask AI; null when not shared. */
    val plan: String? = null,
    /** Month-by-month summary of the whole history ([AskScope.history]) for Ask AI; null when not sent. */
    val history: String? = null,
)

/** Failures a provider reports; each has an Indonesian message for the user. */
sealed class AiError(message: String) : Exception(message) {
    data object RateLimited : AiError("Batas pemakaian AI tercapai, coba lagi sebentar.")
    data object Unauthorized : AiError("API key ditolak. Periksa API key di Pengaturan → AI.")
    data object Network : AiError("Tidak ada koneksi internet. Coba lagi sebentar.")
    data object Timeout : AiError("AI terlalu lama menjawab. Coba lagi, atau pilih model yang lebih cepat di Pengaturan → AI.")
    data object Busy : AiError("Server AI sedang sibuk. Coba lagi sebentar.")
    data object Refused : AiError("AI menolak permintaan ini. Coba tulis ulang dengan kata lain.")
    data object NoKey : AiError("Belum ada API key. Isi dulu di Pengaturan → AI.")
    data class BadResponse(val detail: String) : AiError("Jawaban AI tidak bisa dibaca, coba lagi sebentar.")
}

interface AiProvider {
    /** Reads transactions from text or a photo. Throws [AiError]. */
    suspend fun extract(input: AiInput, ctx: AiContext): List<DraftTx>

    /** Answers a question using only [txs] (the chosen period's rows). Throws [AiError]. */
    suspend fun answer(question: String, periodLabel: String, txs: List<Tx>, ctx: AiContext): String

    /** A short Indonesian insight about a month the app already summed up, optionally with the plan. Throws [AiError]. */
    suspend fun insight(summary: MonthSummary, plan: String? = null): String

    /** Free-form text answer to a prompt built by the app (plan helpers). Throws [AiError]. */
    suspend fun complete(prompt: String): String
}
