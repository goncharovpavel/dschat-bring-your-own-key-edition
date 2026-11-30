package dev.chungjungsoo.gptmobile.data.billing

import dev.chungjungsoo.gptmobile.data.dto.openai.response.ChatCompletionUsage
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Rates in milli-USD per million tokens, equivalent to nano-USD per token.
 * https://api-docs.deepseek.com/quick_start/pricing/
 */
internal data class DeepSeekRates(
    val cachedInput: Int,
    val uncachedInput: Int,
    val output: Int
) {
    fun estimateNanoUsd(usage: ChatCompletionUsage): Long? {
        val outputTokens = usage.completionTokens?.takeIf { it >= 0 } ?: return null
        val promptTokens = usage.promptTokens
        val reportedCached = usage.promptCacheHitTokens ?: usage.promptTokensDetails?.cachedTokens
        val reportedUncached = usage.promptCacheMissTokens
        if (promptTokens != null && promptTokens < 0 ||
            reportedCached != null && reportedCached < 0 ||
            reportedUncached != null && reportedUncached < 0
        ) return null

        val cached = reportedCached
            ?: promptTokens?.let { total -> reportedUncached?.let { total - it } }
            ?: 0.takeIf { promptTokens == 0 }
            ?: return null
        val uncached = reportedUncached ?: promptTokens?.minus(cached) ?: return null
        val inputTokens = cached.toLong() + uncached
        if (cached < 0 || uncached < 0 || (promptTokens != null && promptTokens.toLong() != inputTokens)) return null
        return cached.toLong() * cachedInput + uncached.toLong() * uncachedInput + outputTokens.toLong() * output
    }
}

internal object DeepSeekPricing {
    private val chinaOffset = ZoneOffset.ofHours(8)

    // Published State Council holiday calendars:
    // https://www.gov.cn/zhengce/zhengceku/202511/content_7047091.htm
    // https://www.gov.cn/zhengce/content/202611/content_7085101.htm
    private val holidays = listOf(
        LocalDate.of(2026, 1, 1)..LocalDate.of(2026, 1, 3),
        LocalDate.of(2026, 2, 15)..LocalDate.of(2026, 2, 23),
        LocalDate.of(2026, 4, 4)..LocalDate.of(2026, 4, 6),
        LocalDate.of(2026, 5, 1)..LocalDate.of(2026, 5, 5),
        LocalDate.of(2026, 6, 19)..LocalDate.of(2026, 6, 21),
        LocalDate.of(2026, 9, 25)..LocalDate.of(2026, 9, 27),
        LocalDate.of(2026, 10, 1)..LocalDate.of(2026, 10, 7),
        LocalDate.of(2027, 1, 1)..LocalDate.of(2027, 1, 3),
        LocalDate.of(2027, 2, 5)..LocalDate.of(2027, 2, 13),
        LocalDate.of(2027, 4, 3)..LocalDate.of(2027, 4, 5),
        LocalDate.of(2027, 5, 1)..LocalDate.of(2027, 5, 5),
        LocalDate.of(2027, 6, 9)..LocalDate.of(2027, 6, 9),
        LocalDate.of(2027, 9, 15)..LocalDate.of(2027, 9, 15),
        LocalDate.of(2027, 10, 1)..LocalDate.of(2027, 10, 7)
    )

    fun ratesFor(model: String, requestTime: Instant): DeepSeekRates? {
        val offPeak = when (model) {
            "deepseek-flash", "deepseek-v4-flash", "deepseek-v4-flash-vision-exp" -> DeepSeekRates(3, 150, 600)
            "deepseek-v4-pro" -> DeepSeekRates(22, 660, 1_980)
            else -> return null
        }

        val utc = requestTime.atOffset(ZoneOffset.UTC)
        val isPeakHour = utc.hour in 1..3 || utc.hour in 6..9
        if (!isPeakHour || utc.dayOfWeek > DayOfWeek.FRIDAY) return offPeak

        val chinaDate = requestTime.atOffset(chinaOffset).toLocalDate()
        if (chinaDate.year !in 2026..2027) return null
        if (holidays.any { chinaDate in it }) return offPeak

        return DeepSeekRates(offPeak.cachedInput * 2, offPeak.uncachedInput * 2, offPeak.output * 2)
    }
}
