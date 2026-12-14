package io.github.yuuarr.flowcast.core.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.BadRequestException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaBase64ImageSource
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaJsonOutputFormat
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import io.github.yuuarr.flowcast.core.MonthSummary
import io.github.yuuarr.flowcast.core.model.Tx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Duration
import java.util.Base64

/** Anthropic Claude through the official Java SDK, with server-side refusal fallbacks. */
class ClaudeProvider(
    apiKey: String,
    private val model: String = "claude-opus-5-5",
    baseUrl: String? = null,
    maxRetries: Int = 1,
) : AiProvider {
    // One retry (overload, dropped connection) at most: with two retries a slow model kept the
    // user waiting for minutes before an error.
    private val client: AnthropicClient = AnthropicOkHttpClient.builder()
        .apiKey(apiKey)
        .maxRetries(maxRetries)
        .timeout(Duration.ofSeconds(90))
        .apply { if (baseUrl != null) baseUrl(baseUrl) }
        .build()

    override suspend fun extract(input: AiInput, ctx: AiContext): List<DraftTx> {
        val blocks = when (input) {
            is AiInput.Text -> listOf(BetaContentBlockParam.ofText("Catatan pengguna:\n${input.text}"))
            is AiInput.Image -> listOf(
                BetaContentBlockParam.ofImage(
                    BetaBase64ImageSource.builder()
                        .mediaType(BetaBase64ImageSource.MediaType.IMAGE_JPEG)
                        .data(Base64.getEncoder().encodeToString(input.jpeg))
                        .build(),
                ),
                BetaContentBlockParam.ofText("Baca transaksi dari gambar ini." + (input.hint?.let { " Keterangan pengguna: $it" } ?: "")),
            )
        }
        val format = BetaJsonOutputFormat.builder().schema(
            BetaJsonOutputFormat.Schema.builder().apply {
                Prompts.claudeSchema.forEach { (k, v) -> putAdditionalProperty(k, JsonValue.from(v.toPlain())) }
            }.build(),
        ).build()
        return Drafts.fromJson(
            send(8_000, format) { addSystemMessage(Prompts.extraction(ctx)).addUserMessageOfContentBlockParams(blocks) },
            ctx, ctx.rules, ctx.categoryNames,
        )
    }

    override suspend fun answer(question: String, periodLabel: String, txs: List<Tx>, ctx: AiContext): String =
        send(TEXT_TOKENS) { addUserMessage(Prompts.answer(question, periodLabel, txs, ctx)) }

    override suspend fun insight(summary: MonthSummary, plan: String?): String =
        send(TEXT_TOKENS) { addUserMessage(Prompts.insight(summary, plan)) }

    override suspend fun complete(prompt: String): String =
        send(TEXT_TOKENS) { addUserMessage(prompt) }

    /**
     * Low effort keeps answers quick; the app's prompts are short and the numbers are already summed.
     * A model without the effort setting answers 400, and then we ask again without it.
     */
    private suspend fun send(
        maxTokens: Long,
        format: BetaJsonOutputFormat? = null,
        content: MessageCreateParams.Builder.() -> MessageCreateParams.Builder,
    ): String {
        fun params(effort: Boolean) = MessageCreateParams.builder()
            .model(model)
            .maxTokens(maxTokens)
            .fallbacksDefault()
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .content()
            .apply {
                if (effort || format != null) outputConfig(
                    BetaOutputConfig.builder()
                        .apply { if (effort) effort(BetaOutputConfig.Effort.LOW) }
                        .apply { if (format != null) format(format) }
                        .build(),
                )
            }
            .build()
        return try {
            send(params(effort = true))
        } catch (e: BadRequestException) {
            if (e.message?.contains("effort", ignoreCase = true) != true) throw AiError.BadResponse("HTTP 400")
            send(params(effort = false))
        }
    }

    private suspend fun send(params: MessageCreateParams): String = withContext(Dispatchers.IO) {
        val message = try {
            client.beta().messages().create(params)
        } catch (e: BadRequestException) {
            throw e
        } catch (e: RateLimitException) {
            throw AiError.RateLimited
        } catch (e: UnauthorizedException) {
            throw AiError.Unauthorized
        } catch (e: PermissionDeniedException) {
            throw AiError.Unauthorized
        } catch (e: AnthropicIoException) {
            throw ioError(e)
        } catch (e: AnthropicServiceException) {
            throw if (e.statusCode() >= 500) AiError.Busy else AiError.BadResponse("HTTP ${e.statusCode()}")
        }
        if (message.stopReason().orElse(null) == BetaStopReason.REFUSAL) throw AiError.Refused
        val text = message.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("")
        if (text.isBlank()) throw AiError.BadResponse("jawaban kosong")
        text.trim()
    }

    override fun toString() = "ClaudeProvider(model=$model)"

    private companion object {
        /** Ask AI, insights and plan helpers answer in a few sentences. */
        const val TEXT_TOKENS = 2_048L
    }
}

/** kotlinx JSON → plain Kotlin values that the SDK's JsonValue.from understands. */
private fun JsonElement.toPlain(): Any? = when (this) {
    is JsonNull -> null
    is JsonObject -> mapValues { it.value.toPlain() }
    is JsonArray -> map { it.toPlain() }
    is JsonPrimitive -> if (isString) content else booleanOrNull ?: longOrNull ?: content.toDouble()
}
