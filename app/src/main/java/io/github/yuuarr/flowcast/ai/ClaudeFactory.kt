package io.github.yuuarr.flowcast.ai

import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.core.ai.AiError

/** Replaced by the Claude provider in the next task. */
internal fun claude(apiKey: String, model: String): AiProvider = throw AiError.BadResponse("Claude belum tersedia")
