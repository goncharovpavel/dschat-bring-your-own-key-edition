package dev.chungjungsoo.gptmobile.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Keep device spending even when a corresponding chat or message is deleted.
@Entity(tableName = "deepseek_request_costs", indices = [Index(value = ["chat_id"])])
data class DeepSeekRequestCost(
    @PrimaryKey
    @ColumnInfo(name = "attempt_id")
    val attemptId: String,

    @ColumnInfo(name = "chat_id")
    val chatId: Int?,

    @ColumnInfo(name = "run_id")
    val runId: String?,

    @ColumnInfo(name = "requested_model")
    val requestedModel: String,

    @ColumnInfo(name = "started_at_millis")
    val startedAtMillis: Long,

    @ColumnInfo(name = "cached_input_rate")
    val cachedInputRate: Int?,

    @ColumnInfo(name = "uncached_input_rate")
    val uncachedInputRate: Int?,

    @ColumnInfo(name = "output_rate")
    val outputRate: Int?,

    @ColumnInfo(name = "usage_json")
    val usageJson: String? = null,

    @ColumnInfo(name = "estimated_cost_nano_usd")
    val estimatedCostNanoUsd: Long? = null
)
