package dev.chungjungsoo.gptmobile.presentation.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRun
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunStatus
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunTerminalError
import dev.chungjungsoo.gptmobile.util.formatAssistantErrorContent

@Composable
fun RunNoticeChips(notices: List<String>, modifier: Modifier = Modifier) {
    if (notices.isEmpty()) return
    Column(modifier = modifier) {
        notices.forEach { notice ->
            Card(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .semantics { contentDescription = notice },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun AgentRunStatusBlock(run: AgentRun?, modifier: Modifier = Modifier) {
    if (run == null ||
        run.status == AgentRunStatus.COMPLETED ||
        run.status == AgentRunStatus.QUEUED ||
        run.status == AgentRunStatus.RUNNING
    ) {
        return
    }

    val status = when (run.status) {
        AgentRunStatus.CANCELED -> stringResource(R.string.agent_run_canceled)
        AgentRunStatus.INTERRUPTED -> stringResource(R.string.agent_run_interrupted)
        else -> stringResource(R.string.agent_run_failed)
    }
    val duration = agentRunDurationSeconds(run)
        ?.let { " · ${pluralStringResource(R.plurals.duration_seconds, it.toInt(), it)}" }
        .orEmpty()
    val terminalError = run.terminalError
        ?.takeIf { it.isNotBlank() }
        ?.let { agentRunTerminalErrorText(it) }

    Card(
        modifier = modifier.semantics { contentDescription = listOfNotNull(status + duration, terminalError).joinToString(". ") },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = status + duration,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            terminalError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun agentRunTerminalErrorText(error: String): String =
    agentRunErrorResource(error)?.let { stringResource(it) } ?: error

@Composable
internal fun localizedAssistantFailureContent(content: String): String {
    val resources = LocalResources.current
    return formatAssistantErrorContent(content) { error, hasPartialResponse ->
        if (error == AgentRunTerminalError.DEEPSEEK_OUTPUT_LIMIT) {
            resources.getString(
                if (hasPartialResponse) {
                    R.string.deepseek_output_limit_partial_answer
                } else {
                    R.string.deepseek_output_limit_before_answer
                }
            )
        } else {
            val description = agentRunErrorResource(error)?.let(resources::getString) ?: error
            resources.getString(
                if (hasPartialResponse) R.string.assistant_response_stopped else R.string.assistant_error_message,
                description
            )
        }
    }
}

private fun agentRunErrorResource(error: String): Int? = when (error) {
    AgentRunTerminalError.SERVICE_STOPPED -> R.string.agent_run_error_service_stopped
    AgentRunTerminalError.DEEPSEEK_API_KEY_REJECTED -> R.string.deepseek_error_api_key_rejected
    AgentRunTerminalError.DEEPSEEK_OUTPUT_LIMIT -> R.string.deepseek_error_output_limit
    AgentRunTerminalError.DEEPSEEK_CONTENT_FILTER -> R.string.deepseek_error_content_filter
    AgentRunTerminalError.DEEPSEEK_STREAM_INTERRUPTED -> R.string.deepseek_error_stream_interrupted
    else -> null
}

internal fun agentRunDurationSeconds(run: AgentRun): Long? {
    val startedAt = run.startedAt ?: return null
    val completedAt = run.completedAt ?: return null
    return (completedAt - startedAt).coerceAtLeast(0)
}
