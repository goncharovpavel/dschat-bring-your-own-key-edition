package dev.chungjungsoo.gptmobile.data.model

enum class DeepSeekReasoningEffort(val value: String, val wireEffort: String?) {
    OFF("off", null),
    LOW("low", "low"),
    HIGH("high", "high"),
    MAX("max", "max");

    companion object {
        fun fromValue(value: String?): DeepSeekReasoningEffort? = entries.firstOrNull { it.value == value }
    }
}
