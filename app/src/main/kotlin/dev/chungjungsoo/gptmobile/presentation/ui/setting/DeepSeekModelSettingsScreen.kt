package dev.chungjungsoo.gptmobile.presentation.ui.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.repository.DeepSeekModelSettingsStore
import dev.chungjungsoo.gptmobile.presentation.common.SettingsSection
import javax.inject.Inject

@HiltViewModel
class DeepSeekModelSettingsViewModel @Inject constructor(
    private val store: DeepSeekModelSettingsStore
) : ViewModel() {
    val settings = store.settings
    fun setEnabled(model: String, enabled: Boolean) = store.setEnabled(model, enabled)
    fun setWebSearch(model: String, enabled: Boolean) = store.setWebSearch(model, enabled)
    fun setAttachments(model: String, enabled: Boolean) = store.setAttachments(model, enabled)
    fun setReasoning(model: String, enabled: Boolean) = store.setReasoning(model, enabled)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeepSeekModelSettingsScreen(
    model: String,
    platform: PlatformV2?,
    onNavigationClick: () -> Unit,
    viewModel: DeepSeekModelSettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isFlash = model == ModelConstants.DEEPSEEK_DEFAULT_MODEL
    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(if (isFlash) R.string.deepseek_model_flash else R.string.deepseek_model_pro)) },
                navigationIcon = {
                    IconButton(onClick = onNavigationClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.go_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            SettingsSection(title = stringResource(R.string.model_and_generation)) {
                PreferenceListSwitch(
                    modifier = Modifier.heightIn(min = 64.dp),
                    title = stringResource(R.string.deepseek_model_toggle_description),
                    icon = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = R.drawable.ic_model),
                    enabled = settings.canChangeEnabled(model),
                    isChecked = settings.isEnabled(model),
                    onCheckedChange = { viewModel.setEnabled(model, it) }
                )
                ExtendedThinkingSwitch(
                    modifier = Modifier.heightIn(min = 64.dp),
                    enabled = true,
                    isChecked = settings.reasoning(model, platform?.reasoning ?: false),
                    showDescription = false,
                    onCheckedChange = { viewModel.setReasoning(model, it) }
                )
            }
            SettingsSection(title = stringResource(R.string.tools)) {
                PreferenceListSwitch(
                    modifier = Modifier.heightIn(min = 64.dp),
                    title = stringResource(R.string.deepseek_model_web_search),
                    description = if (isFlash) null else stringResource(R.string.deepseek_model_unsupported),
                    icon = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = R.drawable.ic_globe),
                    enabled = isFlash,
                    isChecked = settings.webSearch(model),
                    onCheckedChange = { viewModel.setWebSearch(model, it) }
                )
                if (isFlash) {
                    PreferenceListSwitch(
                        modifier = Modifier.heightIn(min = 64.dp),
                        title = stringResource(R.string.deepseek_model_attachments),
                        icon = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = R.drawable.ic_attach_file),
                        enabled = true,
                        isChecked = settings.attachments(model),
                        onCheckedChange = { viewModel.setAttachments(model, it) }
                    )
                }
            }
        }
    }
}
