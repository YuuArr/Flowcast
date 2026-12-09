package io.github.yuuarr.flowcast.ai

import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.core.ai.ClaudeProvider

internal fun claude(apiKey: String, model: String): AiProvider = ClaudeProvider(apiKey, model)
