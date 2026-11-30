package dev.chungjungsoo.gptmobile.presentation.ui.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.presentation.common.SettingsSection

@Composable
internal fun DeepSeekBalanceSection(state: DeepSeekBalanceState, onRefresh: () -> Unit) {
    SettingsSection(title = stringResource(R.string.deepseek_balance_title)) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = {
                Text(
                    text = state.balances?.joinToString("\n") { "${it.totalBalance} ${it.currency}" }
                        ?: stringResource(R.string.deepseek_balance_no_data)
                )
            },
            supportingContent = state.error?.let { error ->
                {
                    Text(
                        text = stringResource(
                            when (error) {
                                DeepSeekBalanceError.NO_KEY -> R.string.deepseek_balance_no_key
                                DeepSeekBalanceError.REQUEST_FAILED -> R.string.deepseek_balance_request_error
                                DeepSeekBalanceError.SAVE_FAILED -> R.string.deepseek_balance_save_error
                            }
                        ),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                Text(
                    text = stringResource(
                        if (state.isRefreshing) R.string.deepseek_balance_refreshing else R.string.deepseek_balance_refresh
                    )
                )
            }
        }
    }
}
