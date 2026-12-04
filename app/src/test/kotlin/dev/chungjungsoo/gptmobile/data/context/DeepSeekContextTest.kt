package dev.chungjungsoo.gptmobile.data.context

import dev.chungjungsoo.gptmobile.data.database.entity.MessageV2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DeepSeekContextTest {
    @Test
    fun `minimum context window keeps room for input and output`() {
        val prepared = prepare(window = DeepSeekContext.MIN_CONTEXT_WINDOW_TOKENS, question = "hello", desired = 131_072)

        assertNotNull(prepared)
        assertEquals(2_048, prepared!!.tokenBudget.outputReserve)
        assertEquals(4_097, prepared.tokenBudget.contextLimit)
    }

    @Test
    fun `reserve shrinks for the question only down to the old reserve`() {
        val fitsWithReducedReserve = prepare(window = 20_000, question = "x".repeat(47_688), desired = 131_072)
        val exceedsMinimumReserve = prepare(window = 20_000, question = "x".repeat(47_691), desired = 131_072)

        assertNotNull(fitsWithReducedReserve)
        assertEquals(4_096, fitsWithReducedReserve!!.tokenBudget.outputReserve)
        assertEquals(0, fitsWithReducedReserve.tokenBudget.remaining)
        assertNull(exceedsMinimumReserve)
    }

    @Test
    fun `a smaller explicit output ceiling remains usable`() {
        val prepared = prepare(window = 8_200, question = "x".repeat(20_000), desired = 128)

        assertNotNull(prepared)
        assertEquals(128, prepared!!.tokenBudget.outputReserve)
    }

    private fun prepare(window: Int, question: String, desired: Int): PreparedContext? = DeepSeekContext.prepare(
        turns = listOf(ConversationTurn(MessageV2(content = question, platformType = null), null, isCurrentTurn = true)),
        instructions = null,
        limit = window,
        desiredOutput = desired,
        toolDefinitionTokens = 0
    )
}
