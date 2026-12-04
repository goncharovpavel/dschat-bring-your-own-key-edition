package dev.chungjungsoo.gptmobile.data.network

import android.content.ContextWrapper
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.agent.ProviderEvent
import dev.chungjungsoo.gptmobile.data.agent.provider.OpenAICompatibleAdapter
import dev.chungjungsoo.gptmobile.data.agent.provider.ProviderAttachmentEncoder
import dev.chungjungsoo.gptmobile.data.context.ConversationTurn
import dev.chungjungsoo.gptmobile.data.database.dao.AgentRunDao
import dev.chungjungsoo.gptmobile.data.database.dao.DeepSeekRequestCostDao
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunTerminalError
import dev.chungjungsoo.gptmobile.data.database.entity.DeepSeekRequestCost
import dev.chungjungsoo.gptmobile.data.database.entity.MessageV2
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.dto.groq.request.GroqChatCompletionRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatCompletionRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatCompletionThinking
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatFunctionTool
import dev.chungjungsoo.gptmobile.data.dto.openai.response.ChatCompletionUsage
import dev.chungjungsoo.gptmobile.data.model.ClientType
import dev.chungjungsoo.gptmobile.data.model.DeepSeekReasoningEffort
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekRequestCostTest {
    private val config = ProviderRequestConfig("https://api.deepseek.com", null, chatId = 13, requestRunId = "run-1")
    private val request = ChatCompletionRequest("deepseek-flash", emptyList())
    private val streamEnd =
        """data: {"choices":[{"index":0,"finish_reason":"stop"}],"usage":{"prompt_tokens":1000,"prompt_cache_hit_tokens":700,"prompt_cache_miss_tokens":300,"completion_tokens":200,"completion_tokens_details":{"reasoning_tokens":50}}}"""

    @Test
    fun capturesModelAndAllFourThinkingModesWithoutDefaultSystemMessage() {
        val bodies = mutableListOf<JsonObject>()
        withResponse(
            "$streamEnd\n\ndata: [DONE]\n\n",
            inspect = { request ->
                assertEquals("Bearer fixture-key", request.headers[HttpHeaders.Authorization])
                val bytes = (request.body as OutgoingContent.ByteArrayContent).bytes()
                bodies += NetworkClient.openAIJson.parseToJsonElement(bytes.decodeToString()).jsonObject
            }
        ) { api, _ ->
            val unusedGroq = object : GroqAPI {
                override fun streamChatCompletion(
                    request: GroqChatCompletionRequest,
                    timeoutSeconds: Int,
                    config: ProviderRequestConfig
                ) = error("DeepSeek should use OpenAI-compatible completions")
            }
            val adapter = OpenAICompatibleAdapter(api, unusedGroq, ProviderAttachmentEncoder(ContextWrapper(null)))
            val user = MessageV2(content = "Fixture question", platformType = null)
            val turns = listOf(ConversationTurn(user, null, isCurrentTurn = true))
            val platform = PlatformV2(
                name = "DeepSeek",
                compatibleType = ClientType.CUSTOM,
                apiUrl = ModelConstants.DEEPSEEK_API_URL,
                token = "fixture-key",
                model = ModelConstants.DEEPSEEK_DEFAULT_MODEL,
                reasoning = true
            )
            val scenarios = listOf(
                Triple(ModelConstants.DEEPSEEK_DEFAULT_MODEL, DeepSeekReasoningEffort.HIGH, "high"),
                Triple(ModelConstants.DEEPSEEK_PRO_MODEL, DeepSeekReasoningEffort.MAX, "max"),
                Triple(ModelConstants.DEEPSEEK_PRO_MODEL, DeepSeekReasoningEffort.LOW, "low"),
                Triple(ModelConstants.DEEPSEEK_DEFAULT_MODEL, DeepSeekReasoningEffort.OFF, null)
            )
            scenarios.forEach { (model, effort, _) ->
                adapter.openSession(turns, platform.copy(model = model), deepSeekEffort = effort)
                    .streamRound(emptyList(), emptyList())
                    .toList()
            }

            assertEquals(scenarios.size, bodies.size)
            scenarios.zip(bodies).forEach { (scenario, body) ->
                val (model, _, effort) = scenario
                assertEquals(model, body.getValue("model").jsonPrimitive.content)
                assertEquals(
                    if (effort == null) "disabled" else "enabled",
                    body.getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content
                )
                assertEquals(effort, body["reasoning_effort"]?.jsonPrimitive?.content)
                val message = body.getValue("messages").jsonArray.single().jsonObject
                assertEquals("user", message.getValue("role").jsonPrimitive.content)
                assertEquals(user.content, message.getValue("content").jsonPrimitive.content)
            }
        }
    }

    @Test
    fun returnsStreamedReasoningAnswerAndReportedModel() {
        val metadata = mutableListOf<Pair<String, List<Any?>>>()
        val daoType = AgentRunDao::class.java
        val metadataDao = Proxy.newProxyInstance(daoType.classLoader, arrayOf(daoType)) { _, method, args ->
            metadata += method.name to args.dropLast(1)
            Unit
        } as AgentRunDao
        val response = """
            data: {"model":"fixture-returned-model","choices":[{"index":0,"delta":{"reasoning_content":"Checking."}}]}

            data: {"model":"fixture-returned-model","choices":[{"index":0,"delta":{"content":"Fixture reply."}}]}

            $streamEnd

            data: [DONE]

        """.trimIndent()
        withResponse(response, agentRunDao = metadataDao) { api, dao ->
            val highRequest = request.copy(reasoningEffort = "high", thinking = ChatCompletionThinking("enabled"))
            val events = api.streamChatCompletion(highRequest, 5, config).toList()

            assertEquals("Checking.", events[0].choices?.single()?.delta?.reasoning)
            assertEquals("Fixture reply.", events[1].choices?.single()?.delta?.content)
            assertEquals("fixture-returned-model", events[1].model)
            assertEquals(3, events.size)
            assertTrue(checkNotNull(dao.attempts.single().estimatedCostNanoUsd) > 0)
            assertEquals(
                listOf(
                    "recordDeepSeekRequest" to listOf("run-1", "https://api.deepseek.com/chat/completions", request.model, "high"),
                    "recordDeepSeekResponseModel" to listOf("run-1", "fixture-returned-model")
                ),
                metadata
            )
        }
    }

    @Test
    fun outputLimitPreservesDeltasAndFinalUsageWithoutAnotherRequest() {
        val unusedGroq = object : GroqAPI {
            override fun streamChatCompletion(
                request: GroqChatCompletionRequest,
                timeoutSeconds: Int,
                config: ProviderRequestConfig
            ) = error("DeepSeek should use OpenAI-compatible completions")
        }
        val platform = PlatformV2(
            name = "DeepSeek",
            compatibleType = ClientType.CUSTOM,
            apiUrl = ModelConstants.DEEPSEEK_API_URL,
            token = "fixture-key",
            model = ModelConstants.DEEPSEEK_DEFAULT_MODEL,
            reasoning = true
        )
        val turns = listOf(ConversationTurn(MessageV2(chatId = 13, content = "Question", platformType = null), null, isCurrentTurn = true))

        for (partial in listOf(false, true)) {
            val answerChunk = if (partial) {
                """data: {"choices":[{"index":0,"delta":{"content":"Partial answer"}}]}""" + "\n\n"
            } else {
                ""
            }
            val body = """data: {"choices":[{"index":0,"delta":{"reasoning_content":"Checking"}}]}""" + "\n\n" +
                answerChunk +
                """data: {"choices":[{"index":0,"delta":{},"finish_reason":"length"}]}""" + "\n\n" +
                """data: {"choices":[],"usage":{"prompt_tokens":1000,"prompt_cache_hit_tokens":700,"prompt_cache_miss_tokens":300,"completion_tokens":200,"completion_tokens_details":{"reasoning_tokens":50}}}""" +
                "\n\ndata: [DONE]\n\n"

            withResponse(body) { api, dao ->
                val adapter = OpenAICompatibleAdapter(api, unusedGroq, ProviderAttachmentEncoder(ContextWrapper(null)))
                val events = adapter.openSession(turns, platform, requestRunId = "run-1", deepSeekEffort = DeepSeekReasoningEffort.MAX)
                    .streamRound(emptyList(), emptyList())
                    .toList()
                val expected = buildList {
                    add(ProviderEvent.ThinkingDelta("Checking"))
                    if (partial) add(ProviderEvent.TextDelta("Partial answer"))
                    add(ProviderEvent.Usage(1000, 200))
                    add(ProviderEvent.Failed(AgentRunTerminalError.DEEPSEEK_OUTPUT_LIMIT))
                }

                assertEquals(expected, events)
                val attempt = dao.attempts.single()
                assertEquals("run-1", attempt.runId)
                val usage = NetworkClient.openAIJson.decodeFromString<ChatCompletionUsage>(checkNotNull(attempt.usageJson))
                assertEquals(50, usage.completionTokensDetails?.reasoningTokens)
                val expectedCost = 700L * checkNotNull(attempt.cachedInputRate) +
                    300L * checkNotNull(attempt.uncachedInputRate) + 200L * checkNotNull(attempt.outputRate)
                assertEquals(expectedCost, attempt.estimatedCostNanoUsd)
                // withResponse also verifies the number of HTTP requests equals the number of attempts.
            }
        }
    }

    @Test
    fun associatesTerminalUsageWithTheAttemptAndKeepsPaidRetrySeparate() {
        val body = "$streamEnd\n\n$streamEnd\n\ndata: [DONE]\n\n"
        withResponse(body) { api, dao ->
            api.streamChatCompletion(request, 5, config).toList()
            api.streamChatCompletion(request, 5, config.copy(requestRunId = "run-2")).toList()

            val (first, retry) = dao.attempts
            assertEquals(2, dao.attempts.size)
            assertNotEquals(first.attemptId, retry.attemptId)
            assertEquals(listOf("run-1", "run-2"), dao.attempts.map { it.runId })
            dao.attempts.forEach { attempt ->
                assertEquals(13, attempt.chatId)
                val usage = NetworkClient.openAIJson.decodeFromString<ChatCompletionUsage>(checkNotNull(attempt.usageJson))
                assertEquals(50, usage.completionTokensDetails?.reasoningTokens)
                val expected = 700L * checkNotNull(attempt.cachedInputRate) +
                    300L * checkNotNull(attempt.uncachedInputRate) + 200L * checkNotNull(attempt.outputRate)
                assertEquals(expected, attempt.estimatedCostNanoUsd)
            }
        }
    }

    @Test
    fun builtInSearchUsesFinalModelUsageWithoutPerSearchFees() {
        val searchRequest = request.copy(tools = listOf(ChatFunctionTool(type = "deepseek_web_search")))
        for (searchCount in listOf(0, 3)) {
            val calls = (0 until searchCount).joinToString(",") { index ->
                """{"index":$index,"id":"search-$index","type":"deepseek_web_search","kind":"search","action":{"type":"search","queries":["query $index"]},"status":"completed","sources":[{"url":"https://example.com/$index","title":"Source $index"}]}"""
            }
            val progress = (0 until searchCount).joinToString("") { index ->
                """data: {"choices":[{"index":0,"server_tool_event":{"type":"call_completed","step":0,"call":{"index":$index,"id":"search-$index","type":"deepseek_web_search","kind":"search","status":"completed"}}}]}""" + "\n\n"
            }
            val terminalDelta = if (searchCount == 0) {
                """{}"""
            } else {
                """{"server_tool_calls":[{"index":0,"calls":[$calls]}]}"""
            }
            val usage = """{"prompt_tokens":1000,"prompt_cache_hit_tokens":700,"prompt_cache_miss_tokens":300,"completion_tokens":200,"server_tool_use":{"tool_search":$searchCount,"tool_fetch":0,"tool_image_search":0}}"""
            val body = progress +
                """data: {"choices":[{"index":0,"delta":{"content":"Answer"}}]}""" + "\n\n" +
                """data: {"choices":[{"index":0,"delta":$terminalDelta,"finish_reason":"stop"}],"usage":$usage}""" + "\n\ndata: [DONE]\n\n"

            withResponse(
                body,
                inspect = { outgoing ->
                    val bytes = (outgoing.body as OutgoingContent.ByteArrayContent).bytes()
                    val json = NetworkClient.openAIJson.parseToJsonElement(bytes.decodeToString()).jsonObject
                    assertEquals("deepseek_web_search", json.getValue("tools").jsonArray.single().jsonObject.getValue("type").jsonPrimitive.content)
                }
            ) { api, dao ->
                val events = api.streamChatCompletion(searchRequest, 5, config).toList()
                assertEquals(searchCount, events.count { it.choices?.singleOrNull()?.serverToolEvent != null })
                assertEquals("Answer", events[searchCount].choices?.single()?.delta?.content)
                if (searchCount > 0) {
                    val steps = checkNotNull(events[searchCount + 1].choices?.single()?.delta?.serverToolCalls)
                    assertEquals(searchCount, steps.single().jsonObject.getValue("calls").jsonArray.size)
                }
                val attempt = dao.attempts.single()
                val recordedUsage = NetworkClient.openAIJson.decodeFromString<ChatCompletionUsage>(checkNotNull(attempt.usageJson))
                assertEquals(1000, recordedUsage.promptTokens)
                assertEquals(200, recordedUsage.completionTokens)
                val expected = 700L * checkNotNull(attempt.cachedInputRate) +
                    300L * checkNotNull(attempt.uncachedInputRate) + 200L * checkNotNull(attempt.outputRate)
                assertEquals(expected, attempt.estimatedCostNanoUsd)
            }
        }
    }

    @Test
    fun leavesInterruptedAttemptUnknownAndReportsMissingDone() {
        withResponse("data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"partial\"}}]}\n\n") { api, dao ->
            val events = api.streamChatCompletion(request, 5, config).toList()

            assertEquals("partial", events.first().choices?.single()?.delta?.content)
            assertEquals("network_error", events.last().error?.type)
            assertNull(dao.attempts.single().usageJson)
            assertNull(dao.attempts.single().estimatedCostNanoUsd)
        }
    }

    @Test
    fun retainsUsageIfConnectionClosesBeforeDone() {
        withResponse("$streamEnd\n\n") { api, dao ->
            val events = api.streamChatCompletion(request, 5, config).toList()

            assertEquals("network_error", events.last().error?.type)
            assertTrue(checkNotNull(dao.attempts.single().estimatedCostNanoUsd) > 0)
        }
    }

    @Test
    fun recordsReportedUsageBeforeEmittingStreamingOrHttpErrors() {
        val usage = """{"prompt_tokens":1000,"prompt_cache_hit_tokens":700,"prompt_cache_miss_tokens":300,"completion_tokens":200,"server_tool_use":{"tool_search":3}}"""
        val error = """{"error":{"message":"provider failure","type":"api_error"},"usage":$usage}"""
        val responses = listOf(
            ("data: $error\n\n" to HttpStatusCode.OK),
            (error to HttpStatusCode.ServiceUnavailable)
        )
        for ((body, status) in responses) {
            withResponse(body, status) { api, dao ->
                val events = api.streamChatCompletion(request, 5, config).toList()

                assertEquals("provider failure", events.single().error?.message)
                val attempt = dao.attempts.single()
                val recordedUsage = NetworkClient.openAIJson.decodeFromString<ChatCompletionUsage>(checkNotNull(attempt.usageJson))
                assertEquals(1000, recordedUsage.promptTokens)
                assertEquals(200, recordedUsage.completionTokens)
                val expected = 700L * checkNotNull(attempt.cachedInputRate) +
                    300L * checkNotNull(attempt.uncachedInputRate) + 200L * checkNotNull(attempt.outputRate)
                assertEquals(expected, attempt.estimatedCostNanoUsd)
            }
        }
    }

    @Test
    fun keepsAnAmbiguousHttpFailureAsOneUnknownAttempt() {
        withResponse("""{"error":{"message":"Service unavailable"}}""", HttpStatusCode.ServiceUnavailable) { api, dao ->
            val events = api.streamChatCompletion(request, 5, config).toList()

            assertEquals("503", events.single().error?.code)
            assertNull(dao.attempts.single().estimatedCostNanoUsd)
        }
    }

    @Test
    fun reportsAnUnauthorizedKeyWithoutExposingItInTheResponseError() {
        val token = "sk-test-token"
        withResponse("""{"error":{"message":"Invalid API key: $token"}}""", HttpStatusCode.Unauthorized) { api, dao ->
            val error = api.streamChatCompletion(request, 5, config.copy(token = token)).toList().single().error

            assertEquals("401", error?.code)
            assertEquals(AgentRunTerminalError.DEEPSEEK_API_KEY_REJECTED, error?.message)
            assertEquals(0L, dao.attempts.single().estimatedCostNanoUsd)
        }
    }

    private fun withResponse(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        agentRunDao: AgentRunDao? = null,
        inspect: (HttpRequestData) -> Unit = {},
        block: suspend (OpenAIAPIImpl, RecordingCostDao) -> Unit
    ) = runBlocking {
        var requests = 0
        val engine = object : HttpClientEngineFactory<MockEngineConfig> {
            override fun create(block: MockEngineConfig.() -> Unit): HttpClientEngine = MockEngine.create {
                block()
                addHandler { request ->
                    requests++
                    assertEquals("https://api.deepseek.com/chat/completions", request.url.toString())
                    inspect(request)
                    respond(body, status, headersOf(HttpHeaders.ContentType, "text/event-stream"))
                }
            }
        }
        val dao = RecordingCostDao()
        val network = NetworkClient(engine)
        try {
            block(OpenAIAPIImpl(network, dao, agentRunDao), dao)
            assertEquals(dao.attempts.size, requests)
        } finally {
            network().close()
        }
    }

    private class RecordingCostDao : DeepSeekRequestCostDao {
        val attempts = mutableListOf<DeepSeekRequestCost>()

        override suspend fun start(attempt: DeepSeekRequestCost) {
            attempts.add(attempt)
        }

        override suspend fun recordUsage(attemptId: String, usageJson: String?, costNanoUsd: Long?) {
            val index = attempts.indexOfFirst { it.attemptId == attemptId }
            val attempt = attempts[index]
            if (attempt.estimatedCostNanoUsd == null) {
                attempts[index] = attempt.copy(usageJson = usageJson, estimatedCostNanoUsd = costNanoUsd)
            }
        }

        override fun observeChat(chatId: Int) = error("Unused")
        override fun observeDeviceTotal() = error("Unused")
    }
}
