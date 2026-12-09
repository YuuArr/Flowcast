package io.github.yuuarr.flowcast.core.ai

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PromptsTest {
    @Test fun prompt_contains_categories_and_today() {
        val ctx = AiContext(LocalDate.of(2026, 12, 9), listOf("Makan", "Pulsa & Internet"), listOf("Tunai", "DANA"))
        val p = Prompts.extraction(ctx)
        listOf("Makan", "Pulsa & Internet", "Tunai", "DANA", "2026-12-09", "goceng", "5000").forEach {
            assertTrue("prompt must mention $it", p.contains(it))
        }
        assertTrue(Prompts.geminiSchema.toString().contains("transactions"))
        assertTrue(Prompts.claudeSchema.toString().contains("additionalProperties"))
    }
}
