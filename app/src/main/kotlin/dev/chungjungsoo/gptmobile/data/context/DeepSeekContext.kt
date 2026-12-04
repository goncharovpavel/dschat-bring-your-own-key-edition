package dev.chungjungsoo.gptmobile.data.context

import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.model.DeepSeekReasoningEffort

internal object DeepSeekContext {
    const val MIN_CONTEXT_WINDOW_TOKENS = 4_097
    private const val LEGACY_OUTPUT_RESERVE = 4_096
    private const val CONTEXT_WINDOW_TOKENS = 1_000_000
    private const val MESSAGE_ENVELOPE_TOKENS = 8

    fun resolveEffort(platform: PlatformV2, requested: DeepSeekReasoningEffort?): DeepSeekReasoningEffort =
        requested ?: if (platform.reasoning) DeepSeekReasoningEffort.HIGH else DeepSeekReasoningEffort.OFF

    fun desiredOutputTokens(platform: PlatformV2, requested: DeepSeekReasoningEffort?): Int {
        val modeLimit = when (resolveEffort(platform, requested)) {
            DeepSeekReasoningEffort.OFF -> 8_192
            DeepSeekReasoningEffort.LOW, DeepSeekReasoningEffort.HIGH -> 65_536
            DeepSeekReasoningEffort.MAX -> 131_072
        }
        return platform.maxTokens?.takeIf { it > 0 }?.coerceAtMost(modeLimit) ?: modeLimit
    }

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
        desiredOutput: Int,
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
        // A restricted window should leave room for both the question and history.
        // Reserve at most half the window, but keep the old 4,096-token reserve
        // when possible. Shrink further only for the current question, never below
        // that old reserve (or the smaller desired/half-window amount).
        val targetOutput = minOf(desiredOutput, (limit / 2).coerceAtLeast(1))
        val minimumOutput = minOf(targetOutput, LEGACY_OUTPUT_RESERVE)
        val availableOutput = limit.toLong() - estimatedInput
        if (availableOutput < minimumOutput) return null
        val outputReserve = minOf(targetOutput.toLong(), availableOutput).toInt()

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
