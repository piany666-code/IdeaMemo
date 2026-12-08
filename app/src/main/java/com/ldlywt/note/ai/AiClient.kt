package com.ldlywt.note.ai

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

enum class AiError {
    NOT_CONFIGURED,
    UNAUTHORIZED,
    BAD_REQUEST,
    NOT_FOUND,
    RATE_LIMITED,
    SERVER,
    NETWORK,
    EMPTY_RESPONSE,
    UNKNOWN,
}

sealed interface AiResult {
    data class Success(val content: String) : AiResult
    data class Failure(val error: AiError) : AiResult
}

@Singleton
class AiClient @Inject constructor(
    private val client: HttpClient,
) {

    suspend fun complete(
        apiKey: String,
        baseUrl: String,
        model: String,
        timeoutSeconds: Long,
        systemPrompt: String,
        userPrompt: String,
        images: List<ChatImage> = emptyList(),
        maxTokens: Int = 1_200,
    ): AiResult {
        if (apiKey.isBlank() || baseUrl.isBlank() || model.isBlank()) {
            return AiResult.Failure(AiError.NOT_CONFIGURED)
        }
        val requestTimeout = timeoutSeconds.coerceAtLeast(30) * 1_000
        Log.i(TAG, "chat request: model=$model, images=${images.size}")
        return try {
            val response = client.post(chatEndpoint(baseUrl)) {
                contentType(ContentType.Application.Json)
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                timeout {
                    requestTimeoutMillis = requestTimeout
                    socketTimeoutMillis = requestTimeout
                }
                setBody(
                    ChatRequest(
                        model = model,
                        messages = listOf(
                            ChatMessage(role = "system", content = systemPrompt),
                            ChatMessage(role = "user", content = userPrompt, images = images),
                        ),
                        maxTokens = maxTokens,
                    )
                )
            }

            if (!response.status.isSuccess()) {
                val errorBody = runCatching { response.bodyAsText() }.getOrDefault("")
                Log.w(TAG, "AI request failed with HTTP ${response.status.value}: ${errorBody.take(300)}")
                return AiResult.Failure(classifyHttpError(response.status.value))
            }

            val body = runCatching { response.body<ChatResponse>() }.getOrNull()
            val content = body
                ?.choices
                ?.firstOrNull()
                ?.message
                ?.content
                ?.trim()
            body?.usage?.let {
                Log.i(TAG, "AI usage: prompt=${it.promptTokens}, completion=${it.completionTokens}, total=${it.totalTokens}")
            }
            if (content.isNullOrBlank()) {
                AiResult.Failure(AiError.EMPTY_RESPONSE)
            } else {
                AiResult.Success(content)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI request crashed", e)
            AiResult.Failure(AiError.NETWORK)
        }
    }

    private fun classifyHttpError(status: Int): AiError = when (status) {
        400, 422 -> AiError.BAD_REQUEST
        401, 403 -> AiError.UNAUTHORIZED
        404 -> AiError.NOT_FOUND
        429 -> AiError.RATE_LIMITED
        in 500..599 -> AiError.SERVER
        else -> AiError.UNKNOWN
    }

    private companion object {
        const val TAG = "AiClient"
    }
}

/** 允许用户只填到 /v1，或直接粘贴完整的 /chat/completions 地址。 */
internal fun chatEndpoint(baseUrl: String): String {
    val trimmed = baseUrl.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ""
    return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
}
