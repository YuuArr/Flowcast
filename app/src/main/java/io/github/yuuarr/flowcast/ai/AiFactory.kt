package io.github.yuuarr.flowcast.ai

import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.core.ai.GeminiProvider
import io.github.yuuarr.flowcast.security.AiProviderId
import io.github.yuuarr.flowcast.security.KeyVault
import io.github.yuuarr.flowcast.ui.settings.SettingsStore
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient

const val CLAUDE_DEFAULT_MODEL = "claude-opus-5-5"

/** Claude models offered in Settings with their price per million tokens (input / output, USD). */
val CLAUDE_MODELS = listOf(
    "claude-opus-5-5" to "\$4 / \$20",
    "claude-sonnet-5-5" to "\$2 / \$10",
    "claude-haiku-5-5" to "\$0.10 / \$0.50",
)

/** Builds the provider the user chose in Settings, with its decrypted key. */
class AiFactory(private val settings: SettingsStore, private val vault: KeyVault, private val http: OkHttpClient) {
    /** Throws [AiError.NoKey] when the chosen provider has no key yet. */
    suspend fun current(): AiProvider {
        val id = settings.aiProvider.first()
        val key = vault.get(id) ?: throw AiError.NoKey
        return when (id) {
            AiProviderId.GEMINI -> GeminiProvider(key, settings.geminiModel.first(), client = http)
            AiProviderId.CLAUDE -> claude(key, settings.claudeModel.first())
        }
    }
}
