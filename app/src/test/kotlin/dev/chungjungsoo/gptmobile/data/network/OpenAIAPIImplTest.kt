package dev.chungjungsoo.gptmobile.data.network

import com.sun.net.httpserver.HttpServer
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ChatCompletionRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.request.ResponsesRequest
import dev.chungjungsoo.gptmobile.data.dto.openai.response.ChatCompletionChunk
import dev.chungjungsoo.gptmobile.data.dto.openai.response.ResponseErrorEvent
import dev.chungjungsoo.gptmobile.data.dto.openai.response.UnknownEvent
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.cio.CIO
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAIAPIImplTest {
    @Test
    fun `stopping on a Responses error preserves the original error`() = withServer(
        "data: {\"type\":\"error\",\"message\":\"original API error\",\"code\":\"server_error\"}\n\n"
    ) { api, config ->
        val events = api.streamResponses(ResponsesRequest("gpt-5.6", emptyList()), 5, config).take(1).toList()

        assertEquals(listOf(ResponseErrorEvent(message = "original API error", code = "server_error")), events)
    }

    @Test
    fun `Responses collector failures propagate unchanged`() = withServer(
        "data: {\"type\":\"error\",\"message\":\"original API error\"}\n\n"
    ) { api, config ->
        val failure = IllegalStateException("collector failed")
        val actual = runCatching {
            api.streamResponses(ResponsesRequest("gpt-5.6", emptyList()), 5, config).collect { throw failure }
        }.exceptionOrNull()

        assertSame(failure, actual)
    }

    @Test
    fun `Chat Completions collector failures propagate unchanged`() = withServer(
        "data: {\"id\":\"chat_1\",\"choices\":[]}\n\n"
    ) { api, config ->
        val failure = IllegalStateException("collector failed")
        val actual = runCatching {
            api.streamChatCompletion(ChatCompletionRequest("model", emptyList()), 5, config).collect { throw failure }
        }.exceptionOrNull()

        assertSame(failure, actual)
    }

    @Test
    fun `malformed Responses events do not hide the next API error`() = withServer(
        "data: invalid JSON\n\ndata: {\"type\":\"error\",\"message\":\"original API error\"}\n\n"
    ) { api, config ->
        val events = api.streamResponses(ResponsesRequest("gpt-5.6", emptyList()), 5, config).toList()

        assertEquals(listOf(UnknownEvent, ResponseErrorEvent(message = "original API error")), events)
    }

    @Test
    fun `HTTP rejection survives early collection termination`() = withServer(
        "{\"error\":{\"message\":\"unsupported parameter\"}}",
        status = 400
    ) { api, config ->
        val events = api.streamResponses(ResponsesRequest("gpt-5.6", emptyList()), 5, config).take(1).toList()

        assertEquals(listOf(ResponseErrorEvent(message = "unsupported parameter", code = "400")), events)
    }

    @Test
    fun `malformed Chat Completions chunks are skipped`() = withServer(
        "data: invalid JSON\n\ndata: {\"id\":\"chat_1\",\"choices\":[]}\n\n"
    ) { api, config ->
        val events = api.streamChatCompletion(ChatCompletionRequest("model", emptyList()), 5, config).toList()

        assertEquals(listOf("chat_1"), events.map { it.id })
    }

    @Test
    fun `Chat Completions preserve split UTF-8 with source metadata and usage`() {
        val firstEventSeen = CountDownLatch(1)
        val serverDone = CountDownLatch(1)
        val serverFailure = AtomicReference<Throwable?>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            try {
                exchange.requestBody.use { it.readBytes() }
                exchange.responseHeaders.set("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, 0)
                exchange.responseBody.use { output ->
                    fun write(text: String) = output.write(text.toByteArray(Charsets.UTF_8))
                    write("data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"Начало: \"}}]}\r\n\r\n")
                    output.flush()
                    check(firstEventSeen.await(5, TimeUnit.SECONDS)) { "The client did not read the first event" }

                    val answer = "Привет 🌍".toByteArray(Charsets.UTF_8)
                    val emojiOffset = "Привет ".toByteArray(Charsets.UTF_8).size
                    write("data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"")
                    output.write(answer, 0, 1) // First byte of П.
                    output.flush()
                    Thread.sleep(300)
                    output.write(answer, 1, emojiOffset) // Finish П; stop after the first emoji byte.
                    output.flush()
                    Thread.sleep(300)
                    output.write(answer, emojiOffset + 1, answer.size - emojiOffset - 1)
                    write("\"}}]}\n\n")
                    write(
                        """data: {"choices":[{"index":0,"delta":{"server_tool_calls":[{"index":0,"calls":[{"id":"search-1","type":"deepseek_web_search","sources":[{"url":"https://example.com","title":"Источник"}]}]}],"annotations":[{"type":"url_citation","url_citation":{"url":"https://example.com"}}]},"finish_reason":"stop"}],"usage":{"prompt_tokens":1000,"prompt_cache_hit_tokens":700,"prompt_cache_miss_tokens":300,"completion_tokens":200}}""" + "\r\n\r\n"
                    )
                    write("data: [DONE]\r\n\r\ndata: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\"ignored\"}}]}\r\n\r\n")
                }
            } catch (error: Throwable) {
                serverFailure.set(error)
            } finally {
                serverDone.countDown()
            }
        }
        server.start()
        val network = NetworkClient(CIO)
        try {
            runBlocking(Dispatchers.IO) {
                val api = OpenAIAPIImpl(network)
                val config = ProviderRequestConfig("http://127.0.0.1:${server.address.port}/", null)
                val events = mutableListOf<ChatCompletionChunk>()
                api.streamChatCompletion(ChatCompletionRequest("model", emptyList()), 5, config).collect { event ->
                    events += event
                    firstEventSeen.countDown()
                    if (events.size == 3) check(serverDone.await(5, TimeUnit.SECONDS)) { "The streaming fixture did not finish" }
                }

                assertEquals(3, events.size)
                assertEquals(listOf("Начало: ", "Привет 🌍"), events.mapNotNull { it.choices?.singleOrNull()?.delta?.content })
                val metadata = checkNotNull(events[2].choices?.single()?.delta)
                assertTrue(metadata.serverToolCalls.toString().contains("Источник"))
                assertTrue(metadata.annotations.toString().contains("https://example.com"))
                assertEquals(1000, events[2].usage?.promptTokens)
                assertEquals(200, events[2].usage?.completionTokens)
                check(serverDone.await(5, TimeUnit.SECONDS)) { "The streaming fixture did not finish" }
                serverFailure.get()?.let { throw AssertionError("Streaming fixture failed", it) }
            }
        } finally {
            firstEventSeen.countDown()
            network().close()
            server.stop(0)
        }
    }

    @Test
    fun `plain text chat completion errors keep the HTTP status and body`() = withServer(
        "404 page not found",
        status = 404,
        contentType = "text/plain"
    ) { api, config ->
        val chunk = api.streamChatCompletion(ChatCompletionRequest("model", emptyList()), 5, config).toList().single()

        assertEquals("HTTP 404: 404 page not found", chunk.error?.message)
        assertEquals("404", chunk.error?.code)
    }

    @Test
    fun `plain text file upload errors keep the HTTP status and body`() {
        val image = File.createTempFile("upload", ".png").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            deleteOnExit()
        }
        withServer(
            "404 page not found",
            status = 404,
            contentType = "text/plain"
        ) { api, config ->
            val error = runCatching {
                api.uploadFile(image.absolutePath, image.name, "image/png", config)
            }.exceptionOrNull()

            assertTrue(error?.message?.contains("Unexpected JSON token") != true)
            assertEquals("HTTP 404: 404 page not found", error?.message)
        }
    }

    @Test
    fun `connection failures are still emitted as network errors`() = withServer("") { api, config ->
        val port = ServerSocket(0).use { it.localPort }
        val unreachable = config.copy(apiUrl = "http://127.0.0.1:$port/")
        val responses = api.streamResponses(ResponsesRequest("model", emptyList()), 5, unreachable).toList()
        val completions = api.streamChatCompletion(ChatCompletionRequest("model", emptyList()), 5, unreachable).toList()

        assertEquals("network_error", (responses.single() as ResponseErrorEvent).code)
        assertEquals("network_error", completions.single().error?.type)
    }

    @Test
    fun `fatal upstream errors propagate unchanged in both streams`() = runBlocking(Dispatchers.IO) {
        val failure = LinkageError("engine initialization failed")
        val engine = object : HttpClientEngineFactory<HttpClientEngineConfig> {
            override fun create(block: HttpClientEngineConfig.() -> Unit): HttpClientEngine = throw failure
        }
        val api = OpenAIAPIImpl(NetworkClient(engine))
        val config = ProviderRequestConfig("http://127.0.0.1/", null)
        val responses = runCatching {
            api.streamResponses(ResponsesRequest("model", emptyList()), 5, config).toList()
        }.exceptionOrNull()
        val completions = runCatching {
            api.streamChatCompletion(ChatCompletionRequest("model", emptyList()), 5, config).toList()
        }.exceptionOrNull()

        assertSame(failure, responses)
        assertSame(failure, completions)
    }

    private fun withServer(
        body: String,
        status: Int = 200,
        contentType: String? = null,
        block: suspend (OpenAIAPIImpl, ProviderRequestConfig) -> Unit
    ) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.requestBody.use { it.readBytes() }
            val responseType = contentType ?: if (status == 200) "text/event-stream" else "application/json"
            exchange.responseHeaders.set("Content-Type", responseType)
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val network = NetworkClient(CIO)
        try {
            // Match AgentRunCoordinator's dispatcher so flowOn does not buffer the abort.
            runBlocking(Dispatchers.IO) {
                block(OpenAIAPIImpl(network), ProviderRequestConfig("http://127.0.0.1:${server.address.port}/", null))
            }
        } finally {
            network().close()
            server.stop(0)
        }
    }
}
