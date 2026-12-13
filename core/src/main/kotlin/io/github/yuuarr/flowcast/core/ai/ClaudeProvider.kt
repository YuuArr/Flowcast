package io.github.yuuarr.flowcast.core.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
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
    maxRetries: Int = 2,
) : AiProvider {
    private val client: AnthropicClient = AnthropicOkHttpClient.builder()
        .apiKey(apiKey)
        .maxRetries(maxRetries)
        .timeout(Duration.ofSeconds(120))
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
        val params = base(Prompts.extraction(ctx))
            .addUserMessageOfContentBlockParams(blocks)
            .outputConfig(
                BetaOutputConfig.builder().format(
                    BetaJsonOutputFormat.builder().schema(
                        BetaJsonOutputFormat.Schema.builder().apply {
                            Prompts.claudeSchema.forEach { (k, v) -> putAdditionalProperty(k, JsonValue.from(v.toPlain())) }
                        }.build(),
                    ).build(),
                ).build(),
            )
            .build()
        return Drafts.fromJson(send(params), ctx, ctx.rules, ctx.categoryNames)
    }

    override suspend fun answer(question: String, periodLabel: String, txs: List<Tx>, ctx: AiContext): String =
        send(base(null).addUserMessage(Prompts.answer(question, periodLabel, txs, ctx)).build())

    override suspend fun insight(summary: MonthSummary, plan: String?): String =
        send(base(null).addUserMessage(Prompts.insight(summary, plan)).build())

    override suspend fun complete(prompt: String): String =
        send(base(null).addUserMessage(prompt).build())

    private fun base(system: String?) = MessageCreateParams.builder()
        .model(model)
        .maxTokens(16_000)
        .fallbacksDefault()
        .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
        .apply { if (system != null) addSystemMessage(system) }

    private suspend fun send(params: MessageCreateParams): String = withContext(Dispatchers.IO) {
        val message = try {
            client.beta().messages().create(params)
        } catch (e: RateLimitException) {
            throw AiError.RateLimited
        } catch (e: UnauthorizedException) {
            throw AiError.Unauthorized
        } catch (e: PermissionDeniedException) {
            throw AiError.Unauthorized
        } catch (e: AnthropicIoException) {
            throw ioError(e)
        } catch (e: AnthropicServiceException) {
            throw AiError.BadResponse("HTTP ${e.statusCode()}")
        }
        if (message.stopReason().orElse(null) == BetaStopReason.REFUSAL) throw AiError.Refused
        val text = message.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("")
        if (text.isBlank()) throw AiError.BadResponse("jawaban kosong")
        text.trim()
    }

    override fun toString() = "ClaudeProvider(model=$model)"
}

/** kotlinx JSON → plain Kotlin values that the SDK's JsonValue.from understands. */
private fun JsonElement.toPlain(): Any? = when (this) {
    is JsonNull -> null
    is JsonObject -> mapValues { it.value.toPlain() }
    is JsonArray -> map { it.toPlain() }
    is JsonPrimitive -> if (isString) content else booleanOrNull ?: longOrNull ?: content.toDouble()
}
