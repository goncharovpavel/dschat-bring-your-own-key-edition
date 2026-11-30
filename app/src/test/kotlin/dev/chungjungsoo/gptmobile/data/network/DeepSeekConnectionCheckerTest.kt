package dev.chungjungsoo.gptmobile.data.network

import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatCompletionRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.request.CompactResponsesRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ResponsesRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.response.ChatCompletionChunk
import dev.chungjungsoo.gptmobile.data.dto.openai.response.ResponsesStreamEvent
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeepSeekConnectionCheckerTest {
    @Test
    fun sendsOneShortOfficialRequestAndAcceptsAnActualAnswer() {
        val response = """data: {"choices":[{"index":0,"delta":{"content":"OK"}}]}

            |data: [DONE]
            |
            |""".trimMargin()
        withResponse(response, inspect = { request ->
            assertEquals("https://api.deepseek.com/chat/completions", request.url.toString())
            assertEquals("Bearer fixture-key", request.headers[HttpHeaders.Authorization])
            val bytes = (request.body as OutgoingContent.ByteArrayContent).bytes()
            val body = NetworkClient.openAIJson.parseToJsonElement(bytes.decodeToString()).jsonObject
            assertEquals("deepseek-flash", body.getValue("model").jsonPrimitive.content)
            assertEquals("true", body.getValue("stream").jsonPrimitive.content)
            assertEquals("16", body.getValue("max_tokens").jsonPrimitive.content)
            assertEquals("disabled", body.getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content)
            val message = body.getValue("messages").jsonArray.single().jsonObject
            assertEquals("user", message.getValue("role").jsonPrimitive.content)
            assertEquals("Reply with OK.", message.getValue("content").jsonPrimitive.content)
        }) { checker ->
            assertTrue(checker.check("fixture-key"))
        }
    }

    @Test
    fun emptyErrorAndTruncatedResponsesAreFailures() {
        val cases = listOf(
            "data: [DONE]\n\n" to HttpStatusCode.OK,
            "data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"   \"}}]}\n\ndata: [DONE]\n\n" to HttpStatusCode.OK,
            "data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"OK\"}}]}\n\n" to HttpStatusCode.OK,
            "{\"error\":\"unauthorized\"}" to HttpStatusCode.Unauthorized
        )
        cases.forEach { (body, status) ->
            withResponse(body, status = status) { checker ->
                assertFalse(checker.check("fixture-key"))
            }
        }
    }

    @Test
    fun redirectIsNotFollowedOrGivenTheKey() {
        withResponse(
            body = "",
            status = HttpStatusCode.TemporaryRedirect,
            headers = headersOf(HttpHeaders.Location, "https://other.example/steal")
        ) { checker ->
            assertFalse(checker.check("fixture-key"))
        }
    }

    @Test
    fun stalledResponseTimesOut() = runTest {
        val checker = DeepSeekConnectionChecker(StalledApi())
        val result = async { checker.check("fixture-key") }
        runCurrent()
        assertFalse(result.isCompleted)

        advanceTimeBy(30_000)
        runCurrent()

        assertFalse(result.await())
    }

    private fun withResponse(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        headers: Headers = headersOf(HttpHeaders.ContentType, "text/event-stream"),
        inspect: (HttpRequestData) -> Unit = {},
        block: suspend (DeepSeekConnectionChecker) -> Unit
    ) = runBlocking {
        var requestCount = 0
        val engine = object : HttpClientEngineFactory<MockEngineConfig> {
            override fun create(block: MockEngineConfig.() -> Unit): HttpClientEngine = MockEngine.create {
                block()
                addHandler { request ->
                    requestCount++
                    assertEquals("https://api.deepseek.com/chat/completions", request.url.toString())
                    inspect(request)
                    respond(body, status, headers)
                }
            }
        }
        val network = NetworkClient(engine)
        try {
            block(DeepSeekConnectionChecker(OpenAIAPIImpl(network)))
            assertEquals(1, requestCount)
        } finally {
            network.withoutRedirects().close()
        }
    }

    private class StalledApi : OpenAIAPI {
        override fun streamChatCompletion(
            request: ChatCompletionRequest,
            timeoutSeconds: Int,
            config: ProviderRequestConfig
        ): Flow<ChatCompletionChunk> = flow { awaitCancellation() }

        override fun streamResponses(
            request: ResponsesRequest,
            timeoutSeconds: Int,
            config: ProviderRequestConfig
        ): Flow<ResponsesStreamEvent> = error("Unexpected request")

        override suspend fun uploadFile(
            filePath: String,
            fileName: String,
            mimeType: String,
            config: ProviderRequestConfig
        ): UploadedProviderFile = error("Unexpected request")

        override suspend fun isFileAvailable(fileId: String, config: ProviderRequestConfig): Boolean = error("Unexpected request")

        override suspend fun compactResponses(
            request: CompactResponsesRequest,
            timeoutSeconds: Int,
            config: ProviderRequestConfig
        ) = error("Unexpected request")
    }
}
