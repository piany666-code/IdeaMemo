package com.ldlywt.note.ai

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** 与模型 API 交互统一使用：未知字段忽略、允许宽松 JSON、默认值也参与编码。 */
val AiJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
}

/** 内联到用户消息里的图片，[dataUrl] 形如 `data:image/jpeg;base64,...`。 */
data class ChatImage(
    val dataUrl: String,
    val caption: String = "",
    val detail: String = "low",
)

@Serializable(with = ChatMessageSerializer::class)
data class ChatMessage(
    val role: String = "",
    val content: String = "",
    val images: List<ChatImage> = emptyList(),
)

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.2,
    @SerialName("max_tokens") val maxTokens: Int = 1_200,
)

@Serializable
data class ChatResponse(
    val choices: List<ChatChoice> = emptyList(),
    val usage: Usage? = null,
)

@Serializable
data class Usage(
    @SerialName("prompt_tokens") val promptTokens: Int = 0,
    @SerialName("completion_tokens") val completionTokens: Int = 0,
    @SerialName("total_tokens") val totalTokens: Int = 0,
)

@Serializable
data class ChatChoice(
    val message: ChatMessage = ChatMessage(),
)

@Serializable
data class ApiErrorEnvelope(
    val error: ApiErrorBody? = null,
)

@Serializable
data class ApiErrorBody(
    val message: String = "",
    val type: String = "",
    val code: String? = null,
)

/**
 * 无图片时 content 是普通字符串；有图片时按 OpenAI 兼容格式输出
 * `content: [{type:text}, {type:image_url, image_url:{url,detail}}, ...]`。
 */
object ChatMessageSerializer : KSerializer<ChatMessage> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("ChatMessage")

    override fun serialize(encoder: Encoder, value: ChatMessage) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw SerializationException("ChatMessage can only be encoded as JSON")
        jsonEncoder.encodeJsonElement(
            buildJsonObject {
                put("role", value.role)
                if (value.images.isEmpty()) {
                    put("content", value.content)
                } else {
                    put(
                        "content",
                        buildContentArray(value),
                    )
                }
            }
        )
    }

    private fun buildContentArray(value: ChatMessage): JsonArray = buildJsonArray {
        if (value.content.isNotBlank()) {
            add(
                buildJsonObject {
                    put("type", "text")
                    put("text", value.content)
                }
            )
        }
        value.images.forEach { image ->
            if (image.caption.isNotBlank()) {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", image.caption)
                    }
                )
            }
            add(
                buildJsonObject {
                    put("type", "image_url")
                    putJsonObject("image_url") {
                        put("url", image.dataUrl)
                        if (image.detail.isNotBlank()) {
                            put("detail", image.detail)
                        }
                    }
                }
            )
        }
    }

    override fun deserialize(decoder: Decoder): ChatMessage {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw SerializationException("ChatMessage can only be decoded from JSON")
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val role = obj["role"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val content = when (val raw = obj["content"]) {
            is JsonPrimitive -> raw.contentOrNull.orEmpty()
            is JsonArray -> raw.mapNotNull { part ->
                (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
            }.joinToString("\n")

            else -> ""
        }
        return ChatMessage(role = role, content = content)
    }
}
