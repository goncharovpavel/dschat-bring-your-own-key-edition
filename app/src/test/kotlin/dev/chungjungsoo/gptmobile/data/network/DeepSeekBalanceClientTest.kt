package dev.chungjungsoo.gptmobile.data.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DeepSeekBalanceClientTest {
    @Test
    fun requestsOfficialEndpointAndPreservesEachCurrencyAndExactAmount() = withResponse(
        body = """{"is_available":true,"balance_infos":[{"currency":"USD","total_balance":"12.3400"},{"currency":"CNY","total_balance":"0.00"}]}""",
        inspect = { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("https://api.deepseek.com/user/balance", request.url.toString())
            assertEquals("Bearer fixture-key", request.headers[HttpHeaders.Authorization])
        }
    ) { client ->
        assertEquals(
            listOf(DeepSeekBalance("USD", "12.3400"), DeepSeekBalance("CNY", "0.00")),
            client.fetch("fixture-key")
        )
    }

    @Test
    fun rejectsErrorsEmptyOrMalformedResultsAndDoesNotFollowRedirects() {
        val cases = listOf(
            Triple("{}", HttpStatusCode.Unauthorized, headersOf()),
            Triple("", HttpStatusCode.TemporaryRedirect, headersOf(HttpHeaders.Location, "https://other.example/steal")),
            Triple("""{"balance_infos":[]}""", HttpStatusCode.OK, headersOf()),
            Triple("""{"balance_infos":[{"currency":"USD","total_balance":"not money"}]}""", HttpStatusCode.OK, headersOf()),
            Triple("""{"balance_infos":[{"currency":"USD"}]}""", HttpStatusCode.OK, headersOf())
        )
        cases.forEach { (body, status, headers) ->
            withResponse(body, status, headers) { client ->
                assertNotNull(runCatching { client.fetch("fixture-key") }.exceptionOrNull())
            }
        }
    }

    private fun withResponse(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        headers: Headers = headersOf(),
        inspect: (HttpRequestData) -> Unit = {},
        block: suspend (DeepSeekBalanceClient) -> Unit
    ) = runBlocking {
        var count = 0
        val engine = object : HttpClientEngineFactory<MockEngineConfig> {
            override fun create(block: MockEngineConfig.() -> Unit): HttpClientEngine = MockEngine.create {
                block()
                addHandler { request ->
                    count++
                    inspect(request)
                    respond(body, status, headers)
                }
            }
        }
        val network = NetworkClient(engine)
        try {
            block(DeepSeekBalanceClient(network))
            assertEquals(1, count)
        } finally {
            network.withoutRedirects().close()
        }
    }
}
