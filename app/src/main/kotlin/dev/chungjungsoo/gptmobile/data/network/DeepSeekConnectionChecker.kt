package dev.chungjungsoo.gptmobile.data.network

import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.dto.openai.common.Role
import dev.chungjungsoo.gptmobile.data.dto.openai.common.TextContent
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatCompletionRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatCompletionThinking
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatMessage
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withTimeoutOrNull

fun interface DeepSeekConnectionCheck {
    suspend fun check(token: String): Boolean
}

class DeepSeekConnectionChecker @Inject constructor(
    private val api: OpenAIAPI
) : DeepSeekConnectionCheck {
    override suspend fun check(token: String): Boolean = try {
        withTimeoutOrNull(CHECK_TIMEOUT_MILLIS) {
            var hasAnswer = false
            var hasError = false
            api.streamChatCompletion(
                request = ChatCompletionRequest(
                    model = ModelConstants.DEEPSEEK_DEFAULT_MODEL,
                    messages = listOf(ChatMessage(Role.USER, listOf(TextContent("Reply with OK.")))),
                    maxTokens = 16,
                    thinking = ChatCompletionThinking("disabled")
                ),
                timeoutSeconds = CHECK_TIMEOUT_SECONDS,
                config = ProviderRequestConfig(
                    apiUrl = ModelConstants.DEEPSEEK_API_URL,
                    token = token,
                    allowRedirects = false
                )
            ).collect { chunk ->
                if (chunk.error != null) hasError = true
                if (chunk.choices.orEmpty().any { !it.delta.content.isNullOrBlank() }) hasAnswer = true
            }
            hasAnswer && !hasError
        } ?: false
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }

    companion object {
        private const val CHECK_TIMEOUT_SECONDS = 30
        private const val CHECK_TIMEOUT_MILLIS = CHECK_TIMEOUT_SECONDS * 1_000L
    }
}
