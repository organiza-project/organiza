package org.organiza.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.organiza.domain.OverrideReason
import org.organiza.domain.Parsed
import org.organiza.testing.FakeHttpTransport

class AiVendorClientTest {
    private val sanitizer = Sanitizer()
    private val key = (ApiKey.parse("test_vendor_key_123") as Parsed.Valid).value
    private val prompt = Prompts.overrideReflection(ReflectionFacts(30, 0, OverrideReason.WORK, sanitizer.clean("Need to reply")))

    @Test
    fun `every openai-compatible free and paid vendor sends valid headers and parses replies`() {
        val compat = AiVendor.entries.filter { it.protocol == AiProtocol.OPENAI_COMPAT }
        assertTrue(compat.size >= 8)
        for (vendor in compat) {
            val transport = FakeHttpTransport()
            transport.respond(200, """{"choices":[{"message":{"role":"assistant","content":"{\"reply\":\"ok\"}"}}]}""")
            val client = GroqClient(transport, GroqEndpoint.forVendor(vendor), vendor.defaultModel, vendor)
            assertEquals(AiResult.Ok("""{"reply":"ok"}"""), client.complete(key, prompt), vendor.name)
            val req = transport.requests.single()
            assertEquals(vendor.chatUrl, req.url)
            assertEquals("Bearer test_vendor_key_123", req.headers["Authorization"])
            assertTrue("\"model\":\"${vendor.defaultModel}\"" in req.body, vendor.name)
            if (vendor == AiVendor.OPENROUTER) {
                assertTrue(req.headers.containsKey("HTTP-Referer"))
                assertEquals("Organiza", req.headers["X-Title"])
            }
        }
    }

    @Test
    fun `anthropic uses messages api with x-api-key header and strips json code fences`() {
        val transport = FakeHttpTransport()
        transport.respond(200, """{"content":[{"type":"text","text":"```json\n{\"reply\":\"steady\"}\n```"}]}""")
        val client = GroqClient(transport, GroqEndpoint.forVendor(AiVendor.ANTHROPIC), AiVendor.ANTHROPIC.defaultModel, AiVendor.ANTHROPIC)
        assertEquals(AiResult.Ok("""{"reply":"steady"}"""), client.complete(key, prompt))
        val req = transport.requests.single()
        assertEquals("https://api.anthropic.com/v1/messages", req.url)
        assertEquals("test_vendor_key_123", req.headers["x-api-key"])
        assertEquals("2023-06-01", req.headers["anthropic-version"])
        assertTrue("\"system\":" in req.body)
        assertTrue("\"max_tokens\":" in req.body)
    }

    @Test
    fun `voice transcription works on groq and openai and fails cleanly on chat-only vendors`() {
        val groqTransport = FakeHttpTransport()
        groqTransport.respond(200, """{"text":"add habit read"}""")
        val groq = GroqClient(groqTransport, GroqEndpoint.forVendor(AiVendor.GROQ), AiVendor.GROQ.defaultModel, AiVendor.GROQ)
        assertEquals(AiResult.Ok("add habit read"), groq.transcribe(key, ByteArray(16)))

        val openaiTransport = FakeHttpTransport()
        openaiTransport.respond(200, """{"text":"log 15 minutes"}""")
        val openai = GroqClient(openaiTransport, GroqEndpoint.forVendor(AiVendor.OPENAI), AiVendor.OPENAI.defaultModel, AiVendor.OPENAI)
        assertEquals(AiResult.Ok("log 15 minutes"), openai.transcribe(key, ByteArray(16)))
        assertEquals("https://api.openai.com/v1/audio/transcriptions", openaiTransport.requests.single().url)

        val geminiTransport = FakeHttpTransport()
        val gemini = GroqClient(geminiTransport, GroqEndpoint.forVendor(AiVendor.GEMINI), AiVendor.GEMINI.defaultModel, AiVendor.GEMINI)
        assertEquals(AiResult.Failed(AiFailure.VOICE_UNSUPPORTED), gemini.transcribe(key, ByteArray(16)))
        assertEquals(0, geminiTransport.requests.size)
    }

    @Test
    fun `openrouter omits response_format and extracts json wrapped in prose`() {
        val transport = FakeHttpTransport()
        transport.respond(
            200,
            """{"choices":[{"message":{"role":"assistant","content":"Sure, here is your review:\n```json\n{\"summary\":\"Solid week\",\"suggestions\":[\"Set a daily limit in Metrics\"]}\n```"}}]}""",
        )
        val client = GroqClient(transport, GroqEndpoint.forVendor(AiVendor.OPENROUTER), AiVendor.OPENROUTER.defaultModel, AiVendor.OPENROUTER)
        val result = client.complete(key, prompt)
        assertEquals(AiResult.Ok("""{"summary":"Solid week","suggestions":["Set a daily limit in Metrics"]}"""), result)
        assertTrue("response_format" !in transport.requests.single().body)
    }

    @Test
    fun `copilot chat prompt includes organiza capabilities and sanitized usage context`() {
        val facts = UsageFacts(
            screenMinutes = 140,
            minutesByCategory = mapOf("Social" to 85),
            focusMinutes = 60,
            habits = emptyList(),
            activeAppLimits = 2,
            focusListCount = 4,
            shortFormProtections = listOf("Reels 20m daily limit"),
            lockoutEnabled = true,
            habitPausesEnabled = true,
            overridesToday = 1,
            peakUsageHour = 21,
            dailiesDone = 2,
            dailiesTotal = 3,
            openTodos = 4,
            heroLevel = 5,
            heroHp = 42,
            heroMaxHp = 50,
        )
        val chatPrompt = Prompts.copilotChat(sanitizer.clean("How do I cut social screen time?"), emptyList(), facts, sanitizer)
        assertTrue("Distraction blocker" in chatPrompt.system)
        assertTrue("NEVER tell the user to use OS built-in screen timers" in chatPrompt.system)
        assertTrue("\"activeAppLimits\":2" in chatPrompt.user)
        assertTrue("\"peakUsageHour\":21" in chatPrompt.user)
        assertTrue("\"heroLevel\":5" in chatPrompt.user)
        assertTrue("Reels 20m daily limit" in chatPrompt.user)
    }
}
