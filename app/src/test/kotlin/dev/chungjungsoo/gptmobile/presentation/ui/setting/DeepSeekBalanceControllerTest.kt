package dev.chungjungsoo.gptmobile.presentation.ui.setting

import dev.chungjungsoo.gptmobile.data.network.DeepSeekBalance
import dev.chungjungsoo.gptmobile.data.network.DeepSeekBalanceClient
import dev.chungjungsoo.gptmobile.data.network.NetworkClient
import dev.chungjungsoo.gptmobile.data.repository.DeepSeekBalanceStore
import dev.chungjungsoo.gptmobile.data.security.SecretVault
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekBalanceControllerTest {
    @Test
    fun explicitRefreshPersistsByProfileAndKeyAndFailureKeepsTheLastSuccess() = runBlocking {
        var requests = 0
        var fail = false
        val vault = BalanceMemoryVault()
        val network = network { _ ->
            requests++
            if (fail) {
                respond("{}", HttpStatusCode.ServiceUnavailable)
            } else {
                respond(successResponse, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        try {
            val controller = DeepSeekBalanceController(DeepSeekBalanceClient(network), DeepSeekBalanceStore(vault))
            controller.selectProfile(this, "profile-a", "fixture-key-a")
            yield()
            assertEquals(0, requests)
            assertNull(controller.state.value.balances)

            controller.refresh(this)
            withTimeout(5_000) { controller.state.first { it.balances == expected && !it.isRefreshing } }
            assertEquals(1, requests)
            assertEquals(expected, controller.state.value.balances)
            assertNull(controller.state.value.error)
            assertFalse(controller.state.value.isRefreshing)
            assertTrue(vault.records.values.none { it.decodeToString().contains("fixture-key-a") })

            fail = true
            controller.refresh(this)
            withTimeout(5_000) { controller.state.first { it.error == DeepSeekBalanceError.REQUEST_FAILED && !it.isRefreshing } }
            assertEquals(expected, controller.state.value.balances)
            assertEquals(DeepSeekBalanceError.REQUEST_FAILED, controller.state.value.error)

            val reopened = DeepSeekBalanceController(DeepSeekBalanceClient(network), DeepSeekBalanceStore(vault))
            reopened.selectProfile(this, "profile-a", "fixture-key-a")
            withTimeout(5_000) { reopened.state.first { it.balances == expected } }
            assertEquals(expected, reopened.state.value.balances)
            assertEquals(2, requests)

            reopened.selectProfile(this, "profile-a", "fixture-key-b")
            yield()
            assertNull(reopened.state.value.balances)
            reopened.selectProfile(this, "profile-b", "fixture-key-a")
            yield()
            assertNull(reopened.state.value.balances)
            reopened.selectProfile(this, "profile-a", null)
            reopened.refresh(this)
            assertEquals(DeepSeekBalanceError.NO_KEY, reopened.state.value.error)
            assertEquals(2, requests)
        } finally {
            network.withoutRedirects().close()
        }
    }

    @Test
    fun lateResponseForPreviousKeyCannotReplaceNewKeyBalance() = runBlocking {
        val oldStarted = CompletableDeferred<Unit>()
        val releaseOld = CompletableDeferred<Unit>()
        val oldFinished = CompletableDeferred<Unit>()
        val vault = BalanceMemoryVault()
        val network = network { request ->
            when (request.headers[HttpHeaders.Authorization]) {
                "Bearer old-fixture-key" -> {
                    oldStarted.complete(Unit)
                    withContext(NonCancellable) {
                        releaseOld.await()
                        oldFinished.complete(Unit)
                    }
                    respond("""{"balance_infos":[{"currency":"USD","total_balance":"999.00"}]}""", HttpStatusCode.OK)
                }
                "Bearer new-fixture-key" -> respond(successResponse, HttpStatusCode.OK)
                else -> error("Unexpected key")
            }
        }
        try {
            val store = DeepSeekBalanceStore(vault)
            val controller = DeepSeekBalanceController(DeepSeekBalanceClient(network), store)
            controller.selectProfile(this, "profile-a", "old-fixture-key")
            controller.refresh(this)
            withTimeout(5_000) { oldStarted.await() }

            controller.selectProfile(this, "profile-a", "new-fixture-key")
            controller.refresh(this)
            withTimeout(5_000) { controller.state.first { it.balances == expected && !it.isRefreshing } }
            assertEquals(expected, controller.state.value.balances)
            releaseOld.complete(Unit)
            withTimeout(5_000) { oldFinished.await() }
            yield()
            assertEquals(expected, controller.state.value.balances)
            assertEquals(expected, store.read("profile-a", "new-fixture-key"))
            assertNull(store.read("profile-a", "old-fixture-key"))
        } finally {
            releaseOld.complete(Unit)
            network.withoutRedirects().close()
        }
    }

    private fun network(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): NetworkClient =
        NetworkClient(
            object : HttpClientEngineFactory<MockEngineConfig> {
                override fun create(block: MockEngineConfig.() -> Unit): HttpClientEngine = MockEngine.create {
                    block()
                    addHandler(handler)
                }
            }
        )

    private class BalanceMemoryVault : SecretVault {
        val records = mutableMapOf<String, ByteArray>()

        override suspend fun put(secretRef: String, secret: ByteArray) {
            records[secretRef] = secret.copyOf()
        }

        override suspend fun read(secretRef: String): ByteArray? = records[secretRef]?.copyOf()

        override suspend fun delete(secretRef: String) {
            records.remove(secretRef)
        }
    }

    private companion object {
        const val successResponse = """{"balance_infos":[{"currency":"USD","total_balance":"12.3400"}]}"""
        val expected = listOf(DeepSeekBalance("USD", "12.3400"))
    }
}
