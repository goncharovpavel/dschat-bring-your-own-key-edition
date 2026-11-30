package dev.chungjungsoo.gptmobile.data.billing

import dev.chungjungsoo.gptmobile.data.database.entity.DeepSeekRequestCost
import dev.chungjungsoo.gptmobile.data.dto.openai.response.ChatCompletionUsage
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.json.Json

data class DeepSeekCacheSummary(
    val cachedInputTokens: Long = 0,
    val inputTokens: Long = 0
) {
    val hasData: Boolean get() = inputTokens > 0

    val formattedPercent: String
        get() {
            if (!hasData) return ""
            val percent = BigDecimal.valueOf(cachedInputTokens)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(inputTokens), 2, RoundingMode.HALF_UP)
            return when {
                cachedInputTokens > 0 && percent.signum() == 0 -> "<0.01%"
                cachedInputTokens < inputTokens && percent.compareTo(BigDecimal.valueOf(100)) == 0 -> ">99.99%"
                else -> "${percent.stripTrailingZeros().toPlainString()}%"
            }
        }
}

private val usageJson = Json { ignoreUnknownKeys = true }

internal fun List<DeepSeekRequestCost>.cacheSummary(): DeepSeekCacheSummary {
    var cached = 0L
    var total = 0L
    forEach { attempt ->
        val usage = attempt.usageJson?.let { json ->
            runCatching { usageJson.decodeFromString<ChatCompletionUsage>(json) }.getOrNull()
        }
        val counts = usage?.cacheCounts() ?: return@forEach
        cached += counts.first
        total += counts.second
    }
    return DeepSeekCacheSummary(cached, total)
}

private fun ChatCompletionUsage.cacheCounts(): Pair<Long, Long>? {
    val total = promptTokens?.toLong()
    val hit = promptCacheHitTokens?.toLong()
    val detailedHit = promptTokensDetails?.cachedTokens?.toLong()
    val miss = promptCacheMissTokens?.toLong()
    if (listOfNotNull(total, hit, detailedHit, miss).any { it < 0 }) return null
    if (hit != null && detailedHit != null && hit != detailedHit) return null
    val reportedCached = hit ?: detailedHit
    val cached = reportedCached ?: if (total != null && miss != null) total - miss else return null
    val input = total ?: if (miss != null) cached + miss else return null
    if (input <= 0 || cached !in 0..input || (miss != null && cached + miss != input)) return null
    return cached to input
}
