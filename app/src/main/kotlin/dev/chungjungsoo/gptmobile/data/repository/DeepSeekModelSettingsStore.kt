package dev.chungjungsoo.gptmobile.data.repository

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.chungjungsoo.gptmobile.data.ModelConstants
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings are shared by every chat and remain separate for each DeepSeek model. */
data class DeepSeekModelSettings(
    val flashEnabled: Boolean = true,
    val proEnabled: Boolean = true,
    val flashWebSearch: Boolean = false,
    val flashAttachments: Boolean = true,
    val flashReasoning: Boolean? = null,
    val proReasoning: Boolean? = null,
    val webSearchOnByDefault: Boolean = false
) {
    val enabledModels: List<String>
        get() = buildList {
            if (flashEnabled) add(ModelConstants.DEEPSEEK_DEFAULT_MODEL)
            if (proEnabled) add(ModelConstants.DEEPSEEK_PRO_MODEL)
        }

    fun resolvedModel(model: String): String = model.takeIf { it in enabledModels } ?: enabledModels.first()

    fun isEnabled(model: String): Boolean = model in enabledModels

    fun canChangeEnabled(model: String): Boolean = !isEnabled(model) || enabledModels.size > 1

    fun withEnabled(model: String, enabled: Boolean): DeepSeekModelSettings {
        if (!enabled && isEnabled(model) && enabledModels.size <= 1) return this
        return when (model) {
            ModelConstants.DEEPSEEK_DEFAULT_MODEL -> copy(flashEnabled = enabled)
            ModelConstants.DEEPSEEK_PRO_MODEL -> copy(proEnabled = enabled)
            else -> this
        }
    }

    fun webSearch(model: String): Boolean = model == ModelConstants.DEEPSEEK_DEFAULT_MODEL && flashWebSearch

    fun attachments(model: String): Boolean = model == ModelConstants.DEEPSEEK_DEFAULT_MODEL && flashAttachments

    fun reasoningOverride(model: String): Boolean? = when (model) {
        ModelConstants.DEEPSEEK_DEFAULT_MODEL -> flashReasoning
        ModelConstants.DEEPSEEK_PRO_MODEL -> proReasoning
        else -> null
    }

    fun reasoning(model: String, fallback: Boolean): Boolean = reasoningOverride(model) ?: fallback
}

@Singleton
class DeepSeekModelSettingsStore internal constructor(private val preferences: SharedPreferences) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        context.getSharedPreferences("deepseek_model_settings", Context.MODE_PRIVATE)
    )

    private val _settings = MutableStateFlow(read())
    val settings = _settings.asStateFlow()

    @Synchronized
    fun initializeOnboardingDefaults(): DeepSeekModelSettings {
        if (!preferences.contains("flash_web_search")) {
            update { it.copy(flashWebSearch = true, webSearchOnByDefault = true) }
        }
        return _settings.value
    }

    @Synchronized
    fun setEnabled(model: String, enabled: Boolean) = update { it.withEnabled(model, enabled) }

    @Synchronized
    fun setWebSearch(model: String, enabled: Boolean) = update {
        if (model == ModelConstants.DEEPSEEK_DEFAULT_MODEL) it.copy(flashWebSearch = enabled) else it
    }

    @Synchronized
    fun setAttachments(model: String, enabled: Boolean) = update {
        if (model == ModelConstants.DEEPSEEK_DEFAULT_MODEL) it.copy(flashAttachments = enabled) else it
    }

    @Synchronized
    fun setReasoning(model: String, enabled: Boolean) = update {
        when (model) {
            ModelConstants.DEEPSEEK_DEFAULT_MODEL -> it.copy(flashReasoning = enabled)
            ModelConstants.DEEPSEEK_PRO_MODEL -> it.copy(proReasoning = enabled)
            else -> it
        }
    }

    private fun update(transform: (DeepSeekModelSettings) -> DeepSeekModelSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        preferences.edit().apply {
            putBoolean("flash_enabled", next.flashEnabled)
            putBoolean("pro_enabled", next.proEnabled)
            putBoolean("flash_web_search", next.flashWebSearch)
            putBoolean("web_search_on_by_default", next.webSearchOnByDefault)
            putBoolean("flash_attachments", next.flashAttachments)
            next.flashReasoning?.let { putBoolean("flash_reasoning", it) }
            next.proReasoning?.let { putBoolean("pro_reasoning", it) }
        }.apply()
        _settings.value = next
    }

    private fun read(): DeepSeekModelSettings {
        val flashEnabled = preferences.getBoolean("flash_enabled", true)
        val proEnabled = preferences.getBoolean("pro_enabled", true)
        return DeepSeekModelSettings(
            flashEnabled = flashEnabled || !proEnabled,
            proEnabled = proEnabled,
            flashWebSearch = preferences.getBoolean("flash_web_search", false),
            flashAttachments = preferences.getBoolean("flash_attachments", true),
            flashReasoning = optionalBoolean("flash_reasoning"),
            proReasoning = optionalBoolean("pro_reasoning"),
            webSearchOnByDefault = preferences.getBoolean("web_search_on_by_default", false)
        )
    }

    private fun optionalBoolean(key: String): Boolean? = if (preferences.contains(key)) preferences.getBoolean(key, false) else null
}
