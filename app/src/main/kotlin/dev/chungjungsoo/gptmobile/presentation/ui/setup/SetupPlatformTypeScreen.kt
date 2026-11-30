package dev.chungjungsoo.gptmobile.presentation.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.model.ClientType
import dev.chungjungsoo.gptmobile.presentation.common.DestinationCard

data class PlatformTypeInfo(
    val clientType: ClientType,
    val titleResId: Int,
    val descriptionResId: Int
)

private val platformTypes = listOf(
    PlatformTypeInfo(
        clientType = ClientType.OPENAI,
        titleResId = R.string.openai,
        descriptionResId = R.string.openai_description
    ),
    PlatformTypeInfo(
        clientType = ClientType.ANTHROPIC,
        titleResId = R.string.anthropic,
        descriptionResId = R.string.anthropic_description
    ),
    PlatformTypeInfo(
        clientType = ClientType.GOOGLE,
        titleResId = R.string.google,
        descriptionResId = R.string.google_description
    ),
    PlatformTypeInfo(
        clientType = ClientType.GROQ,
        titleResId = R.string.groq,
        descriptionResId = R.string.groq_description
    ),
    PlatformTypeInfo(
        clientType = ClientType.OLLAMA,
        titleResId = R.string.ollama,
        descriptionResId = R.string.ollama_description
    ),
    PlatformTypeInfo(
        clientType = ClientType.OPENROUTER,
        titleResId = R.string.openrouter,
        descriptionResId = R.string.openrouter_description
    ),
    PlatformTypeInfo(
        clientType = ClientType.CUSTOM,
        titleResId = R.string.custom_provider,
        descriptionResId = R.string.custom_provider_description
    ),
    PlatformTypeInfo(
        clientType = ClientType.LITERT_LM,
        titleResId = R.string.litert_lm,
        descriptionResId = R.string.litert_lm_description
    )
)

// Add client types here to show their existing setup options again.
private val additionalVisiblePlatformTypes = emptySet<ClientType>()

@Composable
fun SetupPlatformTypeScreen(
    modifier: Modifier = Modifier,
    setupViewModel: SetupViewModelV2 = hiltViewModel(),
    onPlatformTypeSelected: () -> Unit,
    onBackAction: () -> Unit
) {
    val platforms by setupViewModel.platforms.collectAsStateWithLifecycle()
    val platformsLoaded by setupViewModel.platformsLoaded.collectAsStateWithLifecycle()
    val selectedClientType by setupViewModel.selectedClientType.collectAsStateWithLifecycle()
    val isDeepSeekPreset by setupViewModel.isDeepSeekPreset.collectAsStateWithLifecycle()

    PlatformTypeContent(
        modifier = modifier,
        platforms = platforms,
        isLoading = !platformsLoaded,
        selectedClientType = selectedClientType,
        isDeepSeekPreset = isDeepSeekPreset,
        onSelectDeepSeek = {
            setupViewModel.selectDeepSeek()
            onPlatformTypeSelected()
        },
        onSelectPlatformType = {
            setupViewModel.selectClientType(it)
            onPlatformTypeSelected()
        },
        onBackAction = onBackAction
    )
}

@Composable
internal fun PlatformTypeContent(
    platforms: List<PlatformV2>,
    isLoading: Boolean,
    selectedClientType: ClientType?,
    isDeepSeekPreset: Boolean,
    onSelectDeepSeek: () -> Unit,
    onSelectPlatformType: (ClientType) -> Unit,
    onBackAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDeepSeekConnected = platforms.any { ModelConstants.isDeepSeekEndpoint(it.apiUrl) }
    val visiblePlatformTypes = platformTypes.filter { it.clientType in additionalVisiblePlatformTypes }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { SetupAppBar(onBackAction) },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    text = stringResource(R.string.setup_other_providers_unsupported),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                PlatformTypeHeader(showDescription = !isLoading && !isDeepSeekConnected)
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("setup-platform-types")
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "deepseek") {
                            if (isDeepSeekConnected) {
                                ConnectedDeepSeekCard()
                            } else {
                                DestinationCard(
                                    title = stringResource(R.string.deepseek),
                                    description = stringResource(R.string.deepseek_description),
                                    selected = isDeepSeekPreset,
                                    onClick = onSelectDeepSeek
                                )
                            }
                        }
                        items(visiblePlatformTypes, key = { it.clientType }) { platformTypeInfo ->
                            DestinationCard(
                                title = stringResource(platformTypeInfo.titleResId),
                                description = stringResource(platformTypeInfo.descriptionResId),
                                selected = !isDeepSeekPreset && selectedClientType == platformTypeInfo.clientType,
                                onClick = { onSelectPlatformType(platformTypeInfo.clientType) }
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedDeepSeekCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = stringResource(R.string.setup_deepseek_connected),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun PlatformTypeHeader(showDescription: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(R.string.choose_platform_type),
            style = MaterialTheme.typography.headlineMedium
        )
        if (showDescription) {
            Text(
                modifier = Modifier.padding(top = 8.dp),
                text = stringResource(R.string.choose_platform_type_description),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
