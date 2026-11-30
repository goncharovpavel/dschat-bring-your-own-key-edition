package dev.chungjungsoo.gptmobile.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCostSummary
import dev.chungjungsoo.gptmobile.data.database.entity.DeepSeekRequestCost
import kotlinx.coroutines.flow.Flow

@Dao
interface DeepSeekRequestCostDao {
    @Insert
    suspend fun start(attempt: DeepSeekRequestCost)

    @Query(
        """
        UPDATE deepseek_request_costs
        SET usage_json = :usageJson, estimated_cost_nano_usd = :costNanoUsd
        WHERE attempt_id = :attemptId AND estimated_cost_nano_usd IS NULL
        AND (usage_json IS NULL OR :costNanoUsd IS NOT NULL)
        """
    )
    suspend fun recordUsage(attemptId: String, usageJson: String?, costNanoUsd: Long?)

    @Query("SELECT * FROM deepseek_request_costs WHERE chat_id = :chatId")
    fun observeChat(chatId: Int): Flow<List<DeepSeekRequestCost>>

    @Query(
        """
        SELECT COALESCE(SUM(estimated_cost_nano_usd), 0) AS estimatedNanoUsd,
            COUNT(estimated_cost_nano_usd) AS knownAttempts,
            COUNT(*) - COUNT(estimated_cost_nano_usd) AS unknownAttempts
        FROM deepseek_request_costs
        """
    )
    fun observeDeviceTotal(): Flow<DeepSeekCostSummary>
}
