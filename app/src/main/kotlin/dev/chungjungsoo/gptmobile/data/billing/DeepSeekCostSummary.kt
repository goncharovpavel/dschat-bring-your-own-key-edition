package dev.chungjungsoo.gptmobile.data.billing

import dev.chungjungsoo.gptmobile.data.database.entity.DeepSeekRequestCost
import java.math.BigDecimal

data class DeepSeekCostSummary(
    val estimatedNanoUsd: Long = 0,
    val knownAttempts: Int = 0,
    val unknownAttempts: Int = 0
) {
    val formattedUsd: String
        get() = "\$" + BigDecimal.valueOf(estimatedNanoUsd, 9)
            .stripTrailingZeros()
            .toPlainString()

    val hasAttempts: Boolean
        get() = knownAttempts != 0 || unknownAttempts != 0
}

internal fun List<DeepSeekRequestCost>.costSummary(): DeepSeekCostSummary {
    val knownAttempts = count { it.estimatedCostNanoUsd != null }
    return DeepSeekCostSummary(
        estimatedNanoUsd = sumOf { it.estimatedCostNanoUsd ?: 0L },
        knownAttempts = knownAttempts,
        unknownAttempts = size - knownAttempts
    )
}
