package dev.chungjungsoo.gptmobile.data.dto.openai.response

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

@Serializable
data class ChatCompletionChunk(
    @SerialName("id")
    val id: String? = null,

    @SerialName("object")
    val objectType: String? = null,

    @SerialName("created")
    val created: Long? = null,

    @SerialName("model")
    val model: String? = null,

    @SerialName("choices")
    val choices: List<Choice>? = null,

    @SerialName("usage")
    val usage: ChatCompletionUsage? = null,

    @SerialName("error")
    val error: ErrorDetail? = null
)

@Serializable
data class Choice(
    @SerialName("index")
    val index: Int,

    @SerialName("delta")
    val delta: Delta = Delta(),

    @SerialName("finish_reason")
    val finishReason: String? = null,

    @SerialName("server_tool_event")
    val serverToolEvent: JsonObject? = null
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Delta(
    @SerialName("role")
    val role: String? = null,

    @SerialName("content")
    val content: String? = null,

    @SerialName("reasoning")
    @JsonNames("reasoning_content")
    val reasoning: String? = null,

    @SerialName("tool_calls")
    val toolCalls: List<ChatToolCallDelta>? = null,

    @SerialName("server_tool_calls")
    val serverToolCalls: JsonArray? = null,

    @SerialName("annotations")
    val annotations: JsonArray? = null
)

@Serializable
data class ChatToolCallDelta(
    // Some compatible routers omit index on the delta that carries the function name.
    @SerialName("index")
    val index: Int? = null,
    @SerialName("id")
    val id: String? = null,
    @SerialName("type")
    val type: String? = null,
    @SerialName("function")
    val function: ChatFunctionDelta? = null
)

@Serializable
data class ChatFunctionDelta(
    @SerialName("name")
    val name: String? = null,
    @SerialName("arguments")
    val arguments: String? = null
)

@Serializable
data class ErrorDetail(
    @SerialName("message")
    val message: String,

    @SerialName("type")
    val type: String? = null,

    @SerialName("code")
    val code: String? = null
)

@Serializable
data class ChatCompletionUsage(
    @SerialName("prompt_tokens")
    val promptTokens: Int? = null,

    @SerialName("completion_tokens")
    val completionTokens: Int? = null,

    @SerialName("total_tokens")
    val totalTokens: Int? = null,

    @SerialName("prompt_tokens_details")
    val promptTokensDetails: PromptTokensDetails? = null,

    @SerialName("prompt_cache_hit_tokens")
    val promptCacheHitTokens: Int? = null,

    @SerialName("prompt_cache_miss_tokens")
    val promptCacheMissTokens: Int? = null,

    @SerialName("completion_tokens_details")
    val completionTokensDetails: CompletionTokensDetails? = null
)

@Serializable
data class CompletionTokensDetails(
    @SerialName("reasoning_tokens")
    val reasoningTokens: Int? = null,

    @SerialName("safety_tokens")
    val safetyTokens: Int? = null
)

@Serializable
data class PromptTokensDetails(
    @SerialName("cached_tokens")
    val cachedTokens: Int? = null
)
