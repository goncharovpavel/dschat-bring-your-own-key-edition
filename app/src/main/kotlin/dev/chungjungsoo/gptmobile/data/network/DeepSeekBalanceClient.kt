package dev.chungjungsoo.gptmobile.data.network

import dev.chungjungsoo.gptmobile.data.ModelConstants
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import javax.inject.Inject
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DeepSeekBalance(
    val currency: String,
    @SerialName("total_balance") val totalBalance: String
)

@Serializable
private data class BalanceResponse(
    @SerialName("balance_infos") val balances: List<DeepSeekBalance>
)

class DeepSeekBalanceClient @Inject constructor(private val networkClient: NetworkClient) {
    suspend fun fetch(token: String): List<DeepSeekBalance> {
        val response = networkClient.withoutRedirects().get("${ModelConstants.DEEPSEEK_API_URL}/user/balance") {
            header(HttpHeaders.Authorization, "Bearer $token")
            timeout { requestTimeoutMillis = 30_000 }
        }
        check(response.status.isSuccess()) { "Balance request failed" }
        val balances = json.decodeFromString<BalanceResponse>(response.bodyAsText()).balances
        require(balances.isNotEmpty() && balances.size <= 20 && balances.all { balance ->
            balance.currency.matches(CURRENCY_PATTERN) && balance.totalBalance.length <= 64 &&
                balance.totalBalance.matches(AMOUNT_PATTERN)
        }) { "Invalid balance response" }
        return balances
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val CURRENCY_PATTERN = Regex("[A-Z]{3}")
        val AMOUNT_PATTERN = Regex("-?[0-9]+(?:\\.[0-9]+)?")
    }
}
