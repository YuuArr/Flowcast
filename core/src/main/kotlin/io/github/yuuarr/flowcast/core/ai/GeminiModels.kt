package io.github.yuuarr.flowcast.core.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/** Used until the user picks a model from the live list in Settings. */
const val GEMINI_DEFAULT_MODEL = "gemini-flash-latest"

val GEMINI_BASE_URL: HttpUrl = "https://generativelanguage.googleapis.com/".toHttpUrl()

/** Model ids (without "models/") that support generateContent, as listed for this API key. */
suspend fun listGeminiModels(apiKey: String, baseUrl: HttpUrl = GEMINI_BASE_URL, client: OkHttpClient): List<String> {
    val url = baseUrl.newBuilder().addPathSegments("v1beta/models").addQueryParameter("pageSize", "1000").build()
    val body = geminiCall(client, Request.Builder().url(url).header("x-goog-api-key", apiKey).get().build(), apiKey)
    val models = runCatching { Json.parseToJsonElement(body).jsonObject["models"]?.jsonArray ?: JsonArray(emptyList()) }
        .getOrElse { throw AiError.BadResponse("daftar model tidak terbaca") }
    return models.map { it.jsonObject }
        .filter { m -> (m["supportedGenerationMethods"] as? JsonArray)?.any { it.jsonPrimitive.content == "generateContent" } == true }
        .map { it["name"]!!.jsonPrimitive.content.removePrefix("models/") }
}

/** Runs a Gemini request and maps failures to [AiError]; never puts [apiKey] in an error. */
internal suspend fun geminiCall(client: OkHttpClient, request: Request, apiKey: String): String = withContext(Dispatchers.IO) {
    val response: Response = try {
        client.newCall(request).execute()
    } catch (e: IOException) {
        throw ioError(e)
    }
    response.use { r ->
        val text = try { r.body?.string().orEmpty() } catch (e: IOException) { throw ioError(e) }
        when {
            r.code == 429 -> throw AiError.RateLimited
            r.code == 401 || r.code == 403 -> throw AiError.Unauthorized
            r.code == 400 && text.contains("API_KEY_INVALID") -> throw AiError.Unauthorized
            r.code in 500..599 -> throw AiError.Busy
            !r.isSuccessful -> throw AiError.BadResponse("HTTP ${r.code}: ${text.replace(apiKey, "***").take(200)}")
        }
        text
    }
}

internal fun JsonObject.obj(key: String) = this[key] as? JsonObject

/** A slow answer is not a missing connection: tell the two apart so the message points at the right fix. */
internal fun ioError(e: Throwable): AiError =
    if (generateSequence(e) { it.cause }.any { it is java.io.InterruptedIOException }) AiError.Timeout else AiError.Network
