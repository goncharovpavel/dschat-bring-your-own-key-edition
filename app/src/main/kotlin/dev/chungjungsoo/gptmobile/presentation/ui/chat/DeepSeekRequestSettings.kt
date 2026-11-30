package dev.chungjungsoo.gptmobile.presentation.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCacheSummary
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRun
import dev.chungjungsoo.gptmobile.data.model.DeepSeekReasoningEffort
import java.text.NumberFormat

@Composable
internal fun deepSeekModelLabel(model: String): String = when (model) {
    ModelConstants.DEEPSEEK_DEFAULT_MODEL -> stringResource(R.string.deepseek_model_flash)
    ModelConstants.DEEPSEEK_PRO_MODEL -> stringResource(R.string.deepseek_model_pro)
    else -> model
}

@Composable
internal fun deepSeekEffortLabel(effort: DeepSeekReasoningEffort): String = stringResource(
    when (effort) {
        DeepSeekReasoningEffort.OFF -> R.string.deepseek_effort_off
        DeepSeekReasoningEffort.LOW -> R.string.deepseek_effort_low
        DeepSeekReasoningEffort.HIGH -> R.string.deepseek_effort_high
        DeepSeekReasoningEffort.MAX -> R.string.deepseek_effort_max
    }
)

@Composable
internal fun DeepSeekRequestSettingsDialog(
    currentModel: String,
    currentEffort: DeepSeekReasoningEffort,
    models: List<String>,
    reasoningDisabledModels: Set<String>,
    onApply: (String, DeepSeekReasoningEffort) -> Unit,
    onDismiss: () -> Unit
) {
    var model by rememberSaveable(currentModel, models) {
        mutableStateOf(currentModel.takeIf { it in models } ?: models.first())
    }
    var effort by rememberSaveable(currentEffort) { mutableStateOf(currentEffort) }
    val reasoningDisabled = model in reasoningDisabledModels
    val displayedEffort = if (reasoningDisabled) DeepSeekReasoningEffort.OFF else effort
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.deepseek_request_settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.deepseek_request_model), style = MaterialTheme.typography.labelLarge)
                Column(Modifier.selectableGroup()) {
                    models.forEach { option ->
                        RequestOption(deepSeekModelLabel(option), option == model) { model = option }
                    }
                }
                Text(stringResource(R.string.deepseek_request_effort), style = MaterialTheme.typography.labelLarge)
                if (reasoningDisabled) {
                    Text(stringResource(R.string.deepseek_reasoning_disabled), style = MaterialTheme.typography.bodySmall)
                }
                Column(Modifier.selectableGroup()) {
                    DeepSeekReasoningEffort.entries.forEach { option ->
                        RequestOption(
                            deepSeekEffortLabel(option),
                            option == displayedEffort,
                            enabled = !reasoningDisabled
                        ) { effort = option }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(model, effort) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun RequestOption(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label, modifier = Modifier.padding(start = 12.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f))
    }
}

@Composable
internal fun DeepSeekReplyDetails(
    run: AgentRun?,
    identity: String,
    replyCache: DeepSeekCacheSummary,
    chatCache: DeepSeekCacheSummary
) {
    var showDetails by rememberSaveable(identity) { mutableStateOf(false) }
    TextButton(onClick = { showDetails = true }) {
        Text(stringResource(R.string.deepseek_reply_details))
    }
    if (showDetails) {
        val noData = stringResource(R.string.deepseek_reply_no_data)
        val requestedEffort = DeepSeekReasoningEffort.fromValue(run?.requestedEffort)
        val effortLabel = requestedEffort?.let { deepSeekEffortLabel(it) } ?: run?.requestedEffort ?: noData
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = { Text(stringResource(R.string.deepseek_reply_details)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.deepseek_reply_endpoint, run?.requestEndpoint ?: noData))
                    Text(stringResource(R.string.deepseek_reply_requested_model, run?.requestedModel ?: noData))
                    Text(stringResource(R.string.deepseek_reply_response_model, run?.responseModel ?: noData))
                    Text(stringResource(R.string.deepseek_reply_requested_effort, effortLabel))
                    Text(stringResource(R.string.deepseek_reply_cache, cacheDescription(replyCache)))
                    Text(stringResource(R.string.deepseek_chat_cache, cacheDescription(chatCache)))
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetails = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }
}

@Composable
private fun cacheDescription(cache: DeepSeekCacheSummary): String {
    if (!cache.hasData) return stringResource(R.string.deepseek_reply_no_data)
    val numberFormat = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
    return stringResource(
        R.string.deepseek_cache_counts,
        cache.formattedPercent,
        numberFormat.format(cache.cachedInputTokens),
        numberFormat.format(cache.inputTokens)
    )
}
