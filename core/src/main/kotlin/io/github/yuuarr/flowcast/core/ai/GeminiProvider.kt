package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.MonthSummary
import io.github.yuuarr.flowcast.core.model.Tx
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.delay
import java.util.Base64

/** Thinking budget (tokens) for short text answers: enough to reason, small enough to stay fast. */
const val GEMINI_LIGHT_THINKING = 512

private const val GEMINI_ATTEMPTS = 3

/** Google Gemini over plain HTTP (`generateContent`). The key travels only in the `x-goog-api-key` header. */
class GeminiProvider(
    private val apiKey: String,
    private val model: String,
    private val baseUrl: HttpUrl = GEMINI_BASE_URL,
    private val client: OkHttpClient,
    /** Pause before re-asking an overloaded server; tests pass 0. */
    private val retryDelayMs: Long = 1_500,
) : AiProvider {

    override suspend fun extract(input: AiInput, ctx: AiContext): List<DraftTx> {
        val parts = buildJsonArray {
            add(textPart(Prompts.extraction(ctx)))
            when (input) {
                is AiInput.Text -> add(textPart("Catatan pengguna:\n${input.text}"))
                is AiInput.Image -> {
                    add(textPart("Baca transaksi dari gambar ini." + (input.hint?.let { " Keterangan pengguna: $it" } ?: "")))
                    add(buildJsonObject {
                        putJsonObject("inline_data") {
                            put("mime_type", "image/jpeg")
                            put("data", Base64.getEncoder().encodeToString(input.jpeg))
                        }
                    })
                }
            }
        }
        // Thinking makes a receipt take minutes on some models; reading one needs none. Models that
        // cannot turn it off answer 400, and then we ask again with the model's default.
        return Drafts.fromJson(withThinking(parts, json = true, budget = 0), ctx, ctx.rules, ctx.categoryNames)
    }

    // Short answers need little thinking. Thinking models stay silent until they finish, and with
    // their default (often minutes) the request hit the read timeout; a small budget keeps them quick.
    override suspend fun answer(question: String, periodLabel: String, txs: List<Tx>, ctx: AiContext): String =
        withThinking(buildJsonArray { add(textPart(Prompts.answer(question, periodLabel, txs, ctx))) }, json = false)

    override suspend fun insight(summary: MonthSummary, plan: String?): String =
        withThinking(buildJsonArray { add(textPart(Prompts.insight(summary, plan))) }, json = false)

    override suspend fun complete(prompt: String): String =
        withThinking(buildJsonArray { add(textPart(prompt)) }, json = false)

    /**
     * Asks with a thinking [budget] (0 = none). Models that reject that budget answer 400, and then
     * we ask again with the model's default.
     */
    private suspend fun withThinking(parts: JsonArray, json: Boolean, budget: Int = GEMINI_LIGHT_THINKING): String =
        try {
            generate(parts, json, budget)
        } catch (e: AiError.BadResponse) {
            if (!e.detail.startsWith("HTTP 400") || !e.detail.contains("thinking", ignoreCase = true)) throw e
            generate(parts, json, null)
        }

    /** [thinkingBudget] null leaves the model's default. */
    private suspend fun generate(parts: JsonArray, json: Boolean, thinkingBudget: Int?): String {
        val body = buildJsonObject {
            putJsonArray("contents") { add(buildJsonObject { put("role", "user"); put("parts", parts) }) }
            if (json || thinkingBudget != null) putJsonObject("generationConfig") {
                if (json) {
                    put("responseMimeType", "application/json")
                    put("responseSchema", Prompts.geminiSchema)
                }
                if (thinkingBudget != null) putJsonObject("thinkingConfig") { put("thinkingBudget", thinkingBudget) }
            }
        }
        val url = baseUrl.newBuilder().addPathSegments("v1beta/models").addPathSegment("$model:generateContent").build()
        val request = Request.Builder().url(url).header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        val text = callWithRetry(request)

        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrElse { throw AiError.BadResponse("respons bukan JSON") }
        if (root.obj("promptFeedback")?.get("blockReason") != null) throw AiError.Refused
        val candidate = (root["candidates"] as? JsonArray)?.firstOrNull() as? JsonObject
            ?: throw AiError.BadResponse("tidak ada kandidat")
        val finish = (candidate["finishReason"] as? JsonPrimitive)?.contentOrNull
        if (finish in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION")) throw AiError.Refused
        val out = (candidate.obj("content")?.get("parts") as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.get("text") as? JsonPrimitive }.joinToString("") { it.content }
        if (out.isBlank()) throw AiError.BadResponse("jawaban kosong ($finish)")
        return out.trim()
    }

    /** "Model overloaded" (5xx) is common and short-lived: ask up to [GEMINI_ATTEMPTS] times, then report [AiError.Busy]. */
    private suspend fun callWithRetry(request: Request): String {
        repeat(GEMINI_ATTEMPTS - 1) { attempt ->
            try {
                return geminiCall(client, request, apiKey)
            } catch (e: AiError.Busy) {
                delay(retryDelayMs * (attempt + 1))
            }
        }
        return geminiCall(client, request, apiKey)
    }

    private fun textPart(text: String) = buildJsonObject { put("text", text) }

    override fun toString() = "GeminiProvider(model=$model)"
}
