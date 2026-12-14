package io.github.yuuarr.flowcast.core.ai

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ClaudeProviderTest {
    private val server = MockWebServer().apply { start() }
    private val key = "test-claude-key-not-real"
    private val provider = ClaudeProvider(key, "claude-opus-5-5", server.url("/").toString().removeSuffix("/"), maxRetries = 0)
    private val ctx = AiContext(LocalDate.of(2026, 12, 9), listOf("Makan", "Lainnya"), listOf("Tunai", "DANA"))

    @After fun tearDown() = server.shutdown()

    private fun message(text: String, stop: String = "end_turn") = MockResponse().setHeader("content-type", "application/json").setBody(
        """{"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-5",
           "content":[{"type":"text","text":${Json.encodeToString<String>(String.serializer(), text)}}],
           "stop_reason":"$stop","stop_sequence":null,
           "usage":{"input_tokens":10,"output_tokens":5}}""",
    )
    private val okDraft = """{"transactions":[{"type":"EXPENSE","amount":32000,"category":"Makan","wallet":"Tunai","merchant":"Warung","note":"makan siang","date":"2026-12-09"}]}"""

    @Test fun request_has_model_image_and_schema() = runBlocking {
        server.enqueue(message(okDraft))
        provider.extract(AiInput.Image(byteArrayOf(9, 8, 7), null), ctx)
        val req = server.takeRequest()
        assertTrue(req.path!!.startsWith("/v1/messages"))
        assertEquals("Bearer $key", req.getHeader("Authorization")) // SDK 3.16 sends API keys as a bearer token
        assertTrue(req.getHeader("anthropic-beta")!!.contains("server-side-fallback-2026-07-01"))
        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals("claude-opus-5-5", body["model"]!!.jsonPrimitive.content)
        assertTrue("fallbacks must be set", body.containsKey("fallbacks"))
        val schema = body["output_config"]!!.jsonObject["format"]!!.jsonObject
        assertEquals("json_schema", schema["type"]!!.jsonPrimitive.content)
        assertTrue(schema["schema"].toString().contains("transactions"))
        val user = body["messages"]!!.jsonArray.map { it.jsonObject }.single { it["role"]!!.jsonPrimitive.content == "user" }
        val content = user["content"]!!.jsonArray.map { it.jsonObject }
        val image = content.single { it["type"]!!.jsonPrimitive.content == "image" }["source"]!!.jsonObject
        assertEquals("image/jpeg", image["media_type"]!!.jsonPrimitive.content)
        assertEquals("CQgH", image["data"]!!.jsonPrimitive.content)
    }

    @Test fun refusal_maps_to_Refused() {
        server.enqueue(message("", stop = "refusal"))
        assertThrows(AiError.Refused::class.java) { runBlocking { provider.extract(AiInput.Text("x"), ctx) } }
    }

    @Test fun `429_maps_to_RateLimited`() {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("content-type", "application/json")
            .setBody("""{"type":"error","error":{"type":"rate_limit_error","message":"slow down"}}"""))
        assertThrows(AiError.RateLimited::class.java) { runBlocking { provider.answer("?", "Bulan ini", emptyList(), ctx) } }
        server.enqueue(MockResponse().setResponseCode(401).setHeader("content-type", "application/json")
            .setBody("""{"type":"error","error":{"type":"authentication_error","message":"bad key"}}"""))
        assertThrows(AiError.Unauthorized::class.java) { runBlocking { provider.answer("?", "Bulan ini", emptyList(), ctx) } }
    }

    @Test fun parses_json_text_block() = runBlocking {
        server.enqueue(message(okDraft))
        val d = provider.extract(AiInput.Text("makan siang di warung 32rb tunai"), ctx).single()
        assertEquals(32_000L, d.amount)
        assertEquals("Warung", d.merchant)
        assertFalse(d.flagged)
        assertFalse(provider.toString().contains(key))
    }

    @Test fun asks_for_low_effort_and_a_short_answer() = runBlocking {
        server.enqueue(message("ok"))
        provider.answer("?", "Bulan ini", emptyList(), ctx)
        val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("low", body["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
        assertTrue(body["max_tokens"]!!.jsonPrimitive.content.toInt() <= 4096)
    }

    @Test fun drops_effort_when_the_model_rejects_it() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400).setHeader("content-type", "application/json")
            .setBody("""{"type":"error","error":{"type":"invalid_request_error","message":"This model does not support the effort parameter."}}"""))
        server.enqueue(message("jawaban"))
        assertEquals("jawaban", provider.complete("halo"))
        server.takeRequest()
        assertFalse(server.takeRequest().body.readUtf8().contains("effort"))
    }

    @Test fun overloaded_maps_to_Busy() {
        server.enqueue(MockResponse().setResponseCode(529).setHeader("content-type", "application/json")
            .setBody("""{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}"""))
        assertThrows(AiError.Busy::class.java) { runBlocking { provider.complete("halo") } }
    }
}
