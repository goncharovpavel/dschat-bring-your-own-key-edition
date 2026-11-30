package dev.chungjungsoo.gptmobile.data.billing

import dev.chungjungsoo.gptmobile.data.dto.openai.response.ChatCompletionUsage
import dev.chungjungsoo.gptmobile.data.dto.openai.response.PromptTokensDetails
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepSeekPricingTest {
    private val usage = ChatCompletionUsage(
        promptTokens = 1_000,
        completionTokens = 200,
        promptCacheHitTokens = 700,
        promptCacheMissTokens = 300
    )

    @Test
    fun calculatesFlashAndProAtPeakAndOffPeak() {
        val peak = Instant.parse("2026-11-26T06:00:00Z")
        val offPeak = Instant.parse("2026-11-26T04:00:00Z")

        assertEquals(334_200L, DeepSeekPricing.ratesFor("deepseek-flash", peak)?.estimateNanoUsd(usage))
        assertEquals(167_100L, DeepSeekPricing.ratesFor("deepseek-flash", offPeak)?.estimateNanoUsd(usage))
        assertEquals(1_218_800L, DeepSeekPricing.ratesFor("deepseek-v4-pro", peak)?.estimateNanoUsd(usage))
        assertEquals(609_400L, DeepSeekPricing.ratesFor("deepseek-v4-pro", offPeak)?.estimateNanoUsd(usage))
    }

    @Test
    fun appliesUtcWindowsWeekendsAndChineseHolidays() {
        val offPeak = DeepSeekRates(3, 150, 600)
        val peak = DeepSeekRates(6, 300, 1_200)
        fun ratesAt(time: String) = DeepSeekPricing.ratesFor("deepseek-flash", Instant.parse(time))

        assertEquals(offPeak, ratesAt("2026-11-26T00:59:59Z"))
        assertEquals(peak, ratesAt("2026-11-26T01:00:00Z"))
        assertEquals(peak, ratesAt("2026-11-26T03:59:59Z"))
        assertEquals(offPeak, ratesAt("2026-11-26T04:00:00Z"))
        assertEquals(peak, ratesAt("2026-11-26T06:00:00Z"))
        assertEquals(peak, ratesAt("2026-11-26T09:59:59Z"))
        assertEquals(offPeak, ratesAt("2026-11-26T10:00:00Z"))
        assertEquals(offPeak, ratesAt("2026-11-28T07:00:00Z"))
        assertEquals(offPeak, ratesAt("2026-10-01T07:00:00Z"))
        assertEquals(offPeak, ratesAt("2027-02-05T07:00:00Z"))
        assertNull(ratesAt("2028-11-27T07:00:00Z"))
    }

    @Test
    fun acceptsCacheBreakdownVariantsAndRejectsUnpricedUsage() {
        val rates = DeepSeekRates(3, 150, 600)

        assertEquals(167_100L, rates.estimateNanoUsd(usage.copy(promptCacheHitTokens = null)))
        assertEquals(167_100L, rates.estimateNanoUsd(usage.copy(promptCacheMissTokens = null)))
        assertEquals(
            167_100L,
            rates.estimateNanoUsd(
                usage.copy(
                    promptCacheHitTokens = null,
                    promptCacheMissTokens = null,
                    promptTokensDetails = PromptTokensDetails(cachedTokens = 700)
                )
            )
        )
        assertNull(rates.estimateNanoUsd(usage.copy(promptCacheHitTokens = null, promptCacheMissTokens = null)))
        assertNull(rates.estimateNanoUsd(usage.copy(promptCacheHitTokens = 800)))
        assertNull(rates.estimateNanoUsd(usage.copy(completionTokens = null)))
    }
}
