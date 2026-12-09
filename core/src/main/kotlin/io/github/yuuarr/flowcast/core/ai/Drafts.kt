package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.model.CategoryRule
import io.github.yuuarr.flowcast.core.model.TxType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.time.LocalDate

object Drafts {
    /** Largest single transaction the app accepts from the AI without a flag (Rp100 juta). */
    const val MAX_AMOUNT = 100_000_000L

    /**
     * Turns the provider's JSON (shared schema, see [Prompts]) into drafts. Malformed output throws
     * [AiError.BadResponse]; odd values are kept but flagged so the user must fix them before saving.
     * A learned [CategoryRule] whose keyword appears in the merchant or note beats the AI's category.
     */
    fun fromJson(json: String, ctx: AiContext, rules: List<CategoryRule>, categoryNames: Map<Long, String>): List<DraftTx> {
        val root = runCatching { Json.parseToJsonElement(stripFences(json)).jsonObject }
            .getOrElse { throw AiError.BadResponse("bukan JSON: ${json.take(80)}") }
        val items = root["transactions"] as? JsonArray ?: throw AiError.BadResponse("tidak ada 'transactions'")
        return items.map { el ->
            val o = el as? JsonObject ?: throw AiError.BadResponse("item bukan objek")
            draft(o, ctx, rules, categoryNames)
        }
    }

    private fun draft(o: JsonObject, ctx: AiContext, rules: List<CategoryRule>, categoryNames: Map<Long, String>): DraftTx {
        val problems = mutableListOf<String>()

        val type = when (o.str("type")?.uppercase()) {
            "EXPENSE" -> TxType.EXPENSE
            "INCOME" -> TxType.INCOME
            else -> TxType.EXPENSE.also { problems += "Jenis transaksi tidak jelas" }
        }

        val amountEl = o["amount"] as? JsonPrimitive
        val amount = amountEl?.takeIf { !it.isString }?.longOrNull
        if (amount == null || amount <= 0 || amount > MAX_AMOUNT) problems += "Nominal tidak wajar, periksa lagi"

        val merchant = o.str("merchant")?.trim()?.takeIf { it.isNotEmpty() }
        val note = o.str("note")?.trim().orEmpty()
        val haystack = listOfNotNull(merchant, note).joinToString(" ").lowercase()
        val ruleCategory = rules.firstOrNull { it.keyword.isNotBlank() && haystack.contains(it.keyword) }
            ?.let { categoryNames[it.categoryId] }
        val aiCategory = o.str("category")?.let { name -> ctx.categories.firstOrNull { it.equals(name.trim(), ignoreCase = true) } }
        val category = ruleCategory ?: aiCategory
        if (category == null) problems += "Kategori tidak dikenal, pilih kategori"

        val wallet = o.str("wallet")?.let { name -> ctx.wallets.firstOrNull { it.equals(name.trim(), ignoreCase = true) } }

        val date = o.str("date")?.let { runCatching { LocalDate.parse(it.trim()) }.getOrNull() } ?: ctx.today
        if (date.isAfter(ctx.today)) problems += "Tanggal di masa depan"

        return DraftTx(
            type = type,
            amount = amount?.coerceAtLeast(0) ?: 0,
            categoryName = category,
            walletName = wallet,
            merchant = merchant,
            note = note,
            occurredAt = date.atStartOfDay(),
            flagged = problems.isNotEmpty(),
            reason = problems.joinToString("; ").ifEmpty { null },
        )
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    private fun stripFences(text: String): String =
        text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
}
