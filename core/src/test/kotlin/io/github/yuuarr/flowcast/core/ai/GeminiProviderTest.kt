package io.github.yuuarr.flowcast.core.ai

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Base64

class GeminiProviderTest {
    private val server = MockWebServer().apply { start() }
    private val key = "test-gemini-key-not-real-1234567890"
    private val client = OkHttpClient()
    private val provider = GeminiProvider(key, "gemini-test", server.url("/"), client, retryDelayMs = 0)
    private val ctx = AiContext(LocalDate.of(2026, 12, 9), listOf("Makan", "Lainnya"), listOf("Tunai", "DANA"))

    @After fun tearDown() = server.shutdown()

    private fun candidate(text: String) = MockResponse().setBody(
        """{"candidates":[{"content":{"parts":[{"text":${Json.encodeToString(String.serializer(), text)}}]},"finishReason":"STOP"}]}""",
    )
    private val okDraft = """{"transactions":[{"type":"EXPENSE","amount":15000,"category":"Makan","wallet":"DANA","merchant":null,"note":"nasi","date":null}]}"""

    @Test fun request_shape() = runBlocking {
        server.enqueue(candidate(okDraft))
        provider.extract(AiInput.Image(byteArrayOf(1, 2, 3), "struk makan"), ctx)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/v1beta/models/gemini-test:generateContent", req.path)
        assertEquals(key, req.getHeader("x-goog-api-key"))
        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        val gen = body["generationConfig"]!!.jsonObject
        assertEquals("application/json", gen["responseMimeType"]!!.jsonPrimitive.content)
        assertTrue(gen["responseSchema"].toString().contains("transactions"))
        val parts = body["contents"]!!.jsonArray[0].jsonObject["parts"]!!.jsonArray
        val inline = parts.map { it.jsonObject }.single { it.containsKey("inline_data") }["inline_data"]!!.jsonObject
        assertEquals("image/jpeg", inline["mime_type"]!!.jsonPrimitive.content)
        assertEquals(Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3)), inline["data"]!!.jsonPrimitive.content)
        assertTrue(parts.any { it.toString().contains("struk makan") })
    }

    @Test fun rate_limit_maps_to_RateLimited() {
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":{"status":"RESOURCE_EXHAUSTED"}}"""))
        assertThrows(AiError.RateLimited::class.java) { runBlocking { provider.extract(AiInput.Text("makan 15rb"), ctx) } }
    }

    @Test fun `401_403_map_to_Unauthorized`() {
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"code":400,"message":"API key not valid.","status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}"""))
        repeat(3) {
            assertThrows(AiError.Unauthorized::class.java) { runBlocking { provider.answer("?", "Bulan ini", emptyList(), ctx) } }
        }
    }

    @Test fun io_error_maps_to_Network() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertThrows(AiError.Network::class.java) { runBlocking { provider.extract(AiInput.Text("x"), ctx) } }
    }

    @Test fun read_timeout_maps_to_Timeout_not_Network() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val slow = OkHttpClient.Builder().readTimeout(300, java.util.concurrent.TimeUnit.MILLISECONDS).build()
        val p = GeminiProvider(key, "gemini-test", server.url("/"), slow)
        assertThrows(AiError.Timeout::class.java) { runBlocking { p.extract(AiInput.Text("x"), ctx) } }
    }

    private fun thinking(body: String) =
        Json.parseToJsonElement(body).jsonObject["generationConfig"]?.jsonObject?.get("thinkingConfig")?.jsonObject

    @Test fun extract_asks_for_minimal_thinking_text_answers_for_low() = runBlocking {
        server.enqueue(candidate(okDraft))
        provider.extract(AiInput.Text("makan 15rb"), ctx)
        assertEquals("minimal", thinking(server.takeRequest().body.readUtf8())!!["thinkingLevel"]!!.jsonPrimitive.content)
        server.enqueue(candidate("ok"))
        provider.answer("?", "Bulan ini", emptyList(), ctx)
        val body = server.takeRequest().body.readUtf8()
        assertEquals("low", thinking(body)!!["thinkingLevel"]!!.jsonPrimitive.content)
        assertFalse(Json.parseToJsonElement(body).jsonObject["generationConfig"]!!.jsonObject.containsKey("responseMimeType"))
    }

    private val rejectLevel = MockResponse().setResponseCode(400)
        .setBody("""{"error":{"code":400,"message":"Thinking level is not supported for this model.","status":"INVALID_ARGUMENT"}}""")

    @Test fun older_models_get_a_budget_and_the_choice_is_remembered() = runBlocking {
        server.enqueue(rejectLevel)
        server.enqueue(candidate("jawaban"))
        assertEquals("jawaban", provider.complete("halo"))
        server.takeRequest()
        assertEquals("$GEMINI_LIGHT_THINKING", thinking(server.takeRequest().body.readUtf8())!!["thinkingBudget"]!!.jsonPrimitive.content)
        server.enqueue(candidate("lagi"))
        assertEquals("lagi", provider.complete("halo"))
        assertEquals("$GEMINI_LIGHT_THINKING", thinking(server.takeRequest().body.readUtf8())!!["thinkingBudget"]!!.jsonPrimitive.content)
    }

    @Test fun model_rejecting_every_setting_gets_its_default() = runBlocking {
        repeat(4) { server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"code":400,"message":"Budget 0 is invalid. This model only works in thinking mode."}}""")) }
        server.enqueue(candidate(okDraft))
        assertEquals(15_000L, provider.extract(AiInput.Text("makan 15rb"), ctx).single().amount)
        repeat(4) { server.takeRequest() }
        assertNull(thinking(server.takeRequest().body.readUtf8()))
    }

    @Test fun overloaded_server_is_retried_then_reported_as_Busy() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"error":{"code":503,"message":"The model is overloaded."}}"""))
        server.enqueue(candidate("berhasil"))
        assertEquals("berhasil", provider.complete("halo"))
        assertEquals(2, server.requestCount)
        repeat(3) { server.enqueue(MockResponse().setResponseCode(503)) }
        assertThrows(AiError.Busy::class.java) { runBlocking { provider.complete("halo") } }
        assertEquals(5, server.requestCount)
    }

    @Test fun parses_candidate_text_json() = runBlocking {
        server.enqueue(candidate(okDraft))
        val d = provider.extract(AiInput.Text("makan nasi 15rb pakai dana"), ctx).single()
        assertEquals(15_000L, d.amount)
        assertEquals("DANA", d.walletName)
        assertFalse(d.flagged)
        server.enqueue(MockResponse().setBody("""{"promptFeedback":{"blockReason":"SAFETY"}}"""))
        assertThrows(AiError.Refused::class.java) { runBlocking { provider.extract(AiInput.Text("x"), ctx) } }
        Unit
    }

    @Test fun list_models_filters_generateContent() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"models":[
            {"name":"models/gemini-flash-latest","supportedGenerationMethods":["generateContent","countTokens"]},
            {"name":"models/text-embedding-004","supportedGenerationMethods":["embedContent"]},
            {"name":"models/gemini-pro-latest","supportedGenerationMethods":["generateContent"]}]}"""))
        assertEquals(listOf("gemini-flash-latest", "gemini-pro-latest"), listGeminiModels(key, server.url("/"), client))
        val req = server.takeRequest()
        assertTrue(req.path!!.startsWith("/v1beta/models"))
        assertEquals(key, req.getHeader("x-goog-api-key"))
    }

    @Test fun key_never_in_toString_or_logs() = runBlocking {
        assertFalse(provider.toString().contains(key))
        server.enqueue(candidate(okDraft))
        provider.extract(AiInput.Text("x"), ctx)
        assertFalse("key must not be in the URL", server.takeRequest().requestUrl.toString().contains(key))
        server.enqueue(MockResponse().setResponseCode(418).setBody("boom $key"))
        val e = runCatching { provider.extract(AiInput.Text("x"), ctx) }.exceptionOrNull()!!
        assertFalse(e.toString().contains(key))
        assertFalse((e as AiError.BadResponse).detail.contains(key))
    }
}
