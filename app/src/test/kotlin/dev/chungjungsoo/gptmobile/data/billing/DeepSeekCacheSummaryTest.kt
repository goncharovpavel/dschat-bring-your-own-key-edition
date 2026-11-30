package dev.chungjungsoo.gptmobile.data.billing

import dev.chungjungsoo.gptmobile.data.database.entity.DeepSeekRequestCost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DeepSeekCacheSummaryTest {
    @Test
    fun sumsOnlyRequestsWithValidCacheStatistics() {
        val summary = listOf(
            attempt("""{"prompt_tokens":1000,"prompt_cache_hit_tokens":750,"prompt_cache_miss_tokens":250}"""),
            attempt("""{"prompt_tokens":2000,"prompt_tokens_details":{"cached_tokens":1000}}"""),
            attempt("""{"prompt_tokens":4000,"prompt_cache_miss_tokens":3000}"""),
            attempt("""{"prompt_cache_hit_tokens":250,"prompt_cache_miss_tokens":750}"""),
            attempt("""{"prompt_tokens":9000}"""),
            attempt("""{"prompt_tokens":1000,"prompt_cache_hit_tokens":500,"prompt_cache_miss_tokens":100}"""),
            attempt("not json"),
            attempt(null)
        ).cacheSummary()

        assertEquals(3000L, summary.cachedInputTokens)
        assertEquals(8000L, summary.inputTokens)
        assertEquals("37.5%", summary.formattedPercent)
    }

    @Test
    fun unknownAndZeroInputAreNotZeroPercent() {
        val summary = listOf(
            attempt("""{"prompt_tokens":1000}"""),
            attempt("""{"prompt_tokens":0,"prompt_cache_hit_tokens":0}""")
        ).cacheSummary()

        assertFalse(summary.hasData)
    }

    @Test
    fun zeroRequiresKnownZeroHitsAndSmallPositiveShareDoesNotRoundToZero() {
        val zero = listOf(attempt("""{"prompt_tokens":2000,"prompt_cache_hit_tokens":0}""")).cacheSummary()
        val tiny = listOf(attempt("""{"prompt_tokens":10000000,"prompt_cache_hit_tokens":1}""")).cacheSummary()

        assertEquals("0%", zero.formattedPercent)
        assertEquals("<0.01%", tiny.formattedPercent)
    }

    @Test
    fun ignoresConflictingAndNegativeCacheCounts() {
        val summary = listOf(
            attempt("""{"prompt_tokens":200,"prompt_cache_hit_tokens":50,"prompt_tokens_details":{"cached_tokens":20}}"""),
            attempt("""{"prompt_tokens":100,"prompt_cache_miss_tokens":101}"""),
            attempt("""{"prompt_tokens":100,"prompt_cache_hit_tokens":-1}""")
        ).cacheSummary()

        assertFalse(summary.hasData)
    }

    private fun attempt(usage: String?) = DeepSeekRequestCost(
        attemptId = "attempt",
        chatId = 1,
        runId = "run",
        requestedModel = "deepseek-v4-flash",
        startedAtMillis = 0,
        cachedInputRate = null,
        uncachedInputRate = null,
        outputRate = null,
        usageJson = usage
    )
}
