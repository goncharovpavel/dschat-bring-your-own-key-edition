package dev.chungjungsoo.gptmobile.presentation.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCostSummary

@Composable
internal fun ChatCostTotals(chat: DeepSeekCostSummary, device: DeepSeekCostSummary) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        CostLabel(R.string.deepseek_chat_cost, chat)
        CostLabel(R.string.deepseek_device_cost, device)
    }
}

@Composable
internal fun ReplyCost(cost: DeepSeekCostSummary) {
    CostLabel(
        R.string.deepseek_reply_cost,
        cost,
        Modifier.padding(start = 8.dp, top = 4.dp)
    )
}

@Composable
private fun CostLabel(label: Int, cost: DeepSeekCostSummary, modifier: Modifier = Modifier) {
    val amount = if (cost.knownAttempts == 0 && cost.unknownAttempts > 0) {
        stringResource(R.string.deepseek_cost_unknown)
    } else {
        cost.formattedUsd
    }
    val description = stringResource(label, amount)
    Text(
        text = if (cost.unknownAttempts > 0) {
            stringResource(R.string.deepseek_cost_incomplete, description)
        } else {
            description
        },
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall
    )
}
