package com.ldlywt.note.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiClientTest {

    @Test
    fun `sends OpenAI compatible request and parses content`() = runBlocking {
        var capturedPath = ""
        var capturedAuth = ""
        var capturedBody = ""

        val engine = MockEngine { request ->
            capturedPath = request.url.toString()
            capturedAuth = request.headers[HttpHeaders.Authorization].orEmpty()
            capturedBody = (request.body as TextContent).text
            respond(
                content = """{"choices":[{"message":{"role":"assistant","content":"完成事项：联调登录页"}}]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(AiJson) }
        }

        val result = AiClient(client).complete(
            apiKey = "sk-test",
            baseUrl = "https://api.example.com/v1",
            model = "test-model",
            timeoutSeconds = 60,
            systemPrompt = "system",
            userPrompt = "user",
        )

        assertTrue(result is AiResult.Success)
        assertEquals("完成事项：联调登录页", (result as AiResult.Success).content)
        assertEquals("https://api.example.com/v1/chat/completions", capturedPath)
        assertEquals("Bearer sk-test", capturedAuth)
        assertTrue(capturedBody.contains("\"model\":\"test-model\""))
        assertTrue(capturedBody.contains("\"max_tokens\":1200"))
        assertTrue(capturedBody.contains("\"role\":\"system\""))
        assertTrue(capturedBody.contains("\"content\":\"user\""))
    }

    @Test
    fun `sends images as content parts`() = runBlocking {
        var capturedBody = ""
        val engine = MockEngine { request ->
            capturedBody = (request.body as TextContent).text
            respond(
                content = """{"choices":[{"message":{"role":"assistant","content":"ok"}}]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(AiJson) }
        }

        AiClient(client).complete(
            apiKey = "sk-test",
            baseUrl = "https://api.example.com/v1",
            model = "vision-model",
            timeoutSeconds = 60,
            systemPrompt = "system",
            userPrompt = "user",
            images = listOf(
                ChatImage(dataUrl = "data:image/jpeg;base64,QUJD", caption = "图片1（09:00）：")
            ),
        )

        assertTrue(capturedBody.contains("\"type\":\"text\""))
        assertTrue(capturedBody.contains("图片1（09:00）："))
        assertTrue(capturedBody.contains("\"type\":\"image_url\""))
        assertTrue(capturedBody.contains("data:image/jpeg;base64,QUJD"))
        assertTrue(capturedBody.contains("\"detail\":\"low\""))
    }

    @Test
    fun `uses custom max tokens`() = runBlocking {
        var capturedBody = ""
        val engine = MockEngine { request ->
            capturedBody = (request.body as TextContent).text
            respond(
                content = """{"choices":[{"message":{"role":"assistant","content":"ok"}}]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(AiJson) }
        }

        AiClient(client).complete(
            apiKey = "sk-test",
            baseUrl = "https://api.example.com/v1",
            model = "test-model",
            timeoutSeconds = 60,
            systemPrompt = "system",
            userPrompt = "user",
            maxTokens = 3_000,
        )

        assertTrue(capturedBody.contains("\"max_tokens\":3000"))
    }

    @Test
    fun `maps unauthorized response`() = runBlocking {
        val engine = MockEngine {
            respond(
                content = """{"error":{"message":"invalid key"}}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(AiJson) }
        }

        val result = AiClient(client).complete(
            apiKey = "bad",
            baseUrl = "https://api.example.com/v1",
            model = "test-model",
            timeoutSeconds = 60,
            systemPrompt = "system",
            userPrompt = "user",
        )

        assertEquals(AiError.UNAUTHORIZED, (result as AiResult.Failure).error)
    }

    @Test
    fun `missing key short circuits`() = runBlocking {
        val engine = MockEngine { error("should not be called") }
        val client = HttpClient(engine)

        val result = AiClient(client).complete(
            apiKey = "",
            baseUrl = "https://api.example.com/v1",
            model = "test-model",
            timeoutSeconds = 60,
            systemPrompt = "system",
            userPrompt = "user",
        )

        assertEquals(AiError.NOT_CONFIGURED, (result as AiResult.Failure).error)
    }
}
