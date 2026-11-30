package dev.chungjungsoo.gptmobile.data.context

import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2

internal object DeepSeekContext {
    const val MAX_OUTPUT_TOKENS = 384_000
    private const val CONTEXT_WINDOW_TOKENS = 1_000_000
    private const val MESSAGE_ENVELOPE_TOKENS = 8

    fun modelLimit(platform: PlatformV2): Int? {
        if (!ModelConstants.isDeepSeekEndpoint(platform.apiUrl)) return null
        return when (platform.model) {
            "deepseek-flash", "deepseek-v4-pro", "deepseek-v4-flash", "deepseek-v4-flash-vision-exp" -> CONTEXT_WINDOW_TOKENS
            else -> null
        }
    }

    fun prepare(
        turns: List<ConversationTurn>,
        instructions: String?,
        limit: Int,
        outputReserve: Int,
        toolDefinitionTokens: Int
    ): PreparedContext? {
        val instructionTokens = if (instructions.isNullOrBlank()) {
            0
        } else {
            estimateText(instructions) + MESSAGE_ENVELOPE_TOKENS
        }
        val completed = turns.dropLast(1).filter { it.assistantMessage != null }
        // The last user message is the prompt for this attempt, including when retrying an answer.
        val current = turns.lastOrNull()?.copy(assistantMessage = null)
        val eligible = completed + listOfNotNull(current)
        var estimatedInput = instructionTokens.toLong() + toolDefinitionTokens + (current?.let(::estimateTurn) ?: 0L)
        if (estimatedInput + outputReserve > limit) return null

        var start = completed.size
        while (start > 0) {
            val turnTokens = estimateTurn(completed[start - 1])
            if (estimatedInput + turnTokens + outputReserve > limit) break
            estimatedInput += turnTokens
            start--
        }
        return PreparedContext(
            instructions = instructions,
            turns = eligible.drop(start),
            tokenBudget = TokenBudget(
                contextLimit = limit,
                estimatedInputTokens = estimatedInput.toInt(),
                outputReserve = outputReserve,
                instructionTokens = instructionTokens,
                toolDefinitionTokens = toolDefinitionTokens,
                remaining = limit - estimatedInput.toInt() - outputReserve
            ),
            coveredTurnCount = 0,
            sourcePrefixFingerprint = ""
        )
    }

    // DeepSeek estimates 0.3 tokens per English character. Use roughly one token
    // per three UTF-8 bytes and reuse the existing allowance for message attachments.
    private fun estimateText(text: String): Int = ((text.encodeToByteArray().size.toLong() + 2) / 3).toInt()

    private fun estimateTurn(turn: ConversationTurn): Long = sequenceOf(turn.userMessage, turn.assistantMessage)
        .filterNotNull()
        .sumOf { message ->
            estimateText(message.content).toLong() +
                message.attachments.sumOf { TokenEstimator.estimateAttachment(it).toLong() } +
                MESSAGE_ENVELOPE_TOKENS
        }
}
