package dev.chungjungsoo.gptmobile.presentation.ui.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.model.DynamicTheme
import dev.chungjungsoo.gptmobile.data.model.ThemeMode
import dev.chungjungsoo.gptmobile.presentation.common.ChatDisplayPreferencesViewModel
import dev.chungjungsoo.gptmobile.presentation.common.LocalDynamicTheme
import dev.chungjungsoo.gptmobile.presentation.common.LocalThemeMode
import dev.chungjungsoo.gptmobile.presentation.common.LocalThemeViewModel
import dev.chungjungsoo.gptmobile.presentation.common.RadioItem
import dev.chungjungsoo.gptmobile.presentation.common.SettingItem
import dev.chungjungsoo.gptmobile.presentation.common.SettingsSection
import dev.chungjungsoo.gptmobile.util.getClientTypeDisplayName
import dev.chungjungsoo.gptmobile.util.getDynamicThemeTitle
import dev.chungjungsoo.gptmobile.util.pinnedExitUntilCollapsedScrollBehavior

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingScreen(
    modifier: Modifier = Modifier,
    settingViewModel: SettingViewModelV2 = hiltViewModel(),
    modelSettingsViewModel: DeepSeekModelSettingsViewModel = hiltViewModel(),
    onNavigationClick: () -> Unit,
    onNavigateToAddPlatform: () -> Unit,
    onNavigateToPlatformSetting: (String) -> Unit,
    onNavigateToDeepSeekModelSetting: (String, String) -> Unit,
    onNavigateToLocalModels: () -> Unit,
    onNavigateToToolConnections: () -> Unit,
    onNavigateToAboutPage: () -> Unit
) {
    val chatDisplayPreferences: ChatDisplayPreferencesViewModel = hiltViewModel()
    val expandRepliesByDefault by chatDisplayPreferences.expandRepliesByDefault.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val scrollBehavior = pinnedExitUntilCollapsedScrollBehavior(
        canScroll = { scrollState.canScrollForward || scrollState.canScrollBackward }
    )
    val platformState by settingViewModel.platformState.collectAsStateWithLifecycle()
    val modelSettings by modelSettingsViewModel.settings.collectAsStateWithLifecycle()
    val dialogState by settingViewModel.dialogState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                settingViewModel.fetchPlatforms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SettingTopBar(
                scrollBehavior = scrollBehavior,
                navigationOnClick = onNavigationClick
            )
        }
    ) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            SettingsSection(title = stringResource(R.string.appearance)) {
                ThemeSetting { settingViewModel.openThemeDialog() }
                InterfaceLanguageSetting()
            }
            SettingsSection(title = stringResource(R.string.chat_settings_section)) {
                ListItem(
                    modifier = Modifier.toggleable(
                        value = expandRepliesByDefault,
                        role = Role.Switch,
                        onValueChange = chatDisplayPreferences::setExpandRepliesByDefault
                    ),
                    headlineContent = { Text(stringResource(R.string.expand_reply_details_by_default)) },
                    trailingContent = { Switch(checked = expandRepliesByDefault, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
            SettingsSection(title = stringResource(R.string.providers)) {
                SettingItem(
                    title = stringResource(R.string.add_platform),
                    description = stringResource(R.string.add_platform_description),
                    onItemClick = onNavigateToAddPlatform,
                    showTrailingIcon = false,
                    showLeadingIcon = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )
                if (platformState.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_platforms_configured),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                    )
                } else {
                    platformState.forEach { platform ->
                        PlatformItem(
                            platform = platform,
                            onItemClick = { onNavigateToPlatformSetting(platform.uid) }
                        )
                        if (ModelConstants.isDeepSeekEndpoint(platform.apiUrl)) {
                            listOf(ModelConstants.DEEPSEEK_DEFAULT_MODEL, ModelConstants.DEEPSEEK_PRO_MODEL).forEach { model ->
                                val label = stringResource(if (model == ModelConstants.DEEPSEEK_DEFAULT_MODEL) R.string.deepseek_model_flash else R.string.deepseek_model_pro)
                                val enabled = modelSettings.isEnabled(model)
                                val stateLabel = stringResource(if (enabled) R.string.enabled else R.string.disabled)
                                SettingItem(
                                    modifier = Modifier.semantics { stateDescription = stateLabel },
                                    title = label,
                                    onItemClick = { onNavigateToDeepSeekModelSetting(platform.uid, model) },
                                    showTrailingIcon = true,
                                    showLeadingIcon = true,
                                    leadingIcon = {
                                        if (enabled) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        } else {
                                            Spacer(Modifier.size(24.dp))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            SettingsSection(title = stringResource(R.string.settings_app)) {
                AboutPageItem(onItemClick = onNavigateToAboutPage)
            }

            if (dialogState.isThemeDialogOpen) {
                ThemeSettingsSheet(settingViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingTopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    navigationOnClick: () -> Unit
) {
    LargeTopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Text(
                modifier = Modifier.padding(4.dp),
                text = stringResource(R.string.settings),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(
                modifier = Modifier.padding(4.dp),
                onClick = navigationOnClick
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.go_back))
            }
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
fun ThemeSetting(
    onItemClick: () -> Unit
) {
    val themeMode = when (LocalThemeMode.current) {
        ThemeMode.SYSTEM -> stringResource(R.string.system_default)
        ThemeMode.DARK -> stringResource(R.string.dark)
        ThemeMode.LIGHT -> stringResource(R.string.light)
    }
    SettingItem(
        title = stringResource(R.string.theme_settings),
        description = stringResource(
            R.string.theme_summary,
            getDynamicThemeTitle(LocalDynamicTheme.current),
            themeMode
        ),
        onItemClick = onItemClick,
        showTrailingIcon = true,
        showLeadingIcon = false
    )
}

@Composable
fun AboutPageItem(
    onItemClick: () -> Unit
) {
    SettingItem(
        title = stringResource(R.string.about),
        description = stringResource(R.string.about_description),
        onItemClick = onItemClick,
        showTrailingIcon = true,
        showLeadingIcon = false
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSettingsSheet(
    settingViewModel: SettingViewModelV2 = hiltViewModel()
) {
    val themeViewModel = LocalThemeViewModel.current
    ModalBottomSheet(onDismissRequest = settingViewModel::closeThemeDialog) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_settings),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .semantics { heading() }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
            Text(
                text = stringResource(R.string.dynamic_theme),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            )
            DynamicTheme.entries.forEach { theme ->
                RadioItem(
                    title = getDynamicThemeTitle(theme),
                    description = null,
                    value = theme.name,
                    selected = LocalDynamicTheme.current == theme
                ) {
                    themeViewModel.updateDynamicTheme(theme)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.theme_mode),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            )
            ThemeMode.entries.forEach { theme ->
                RadioItem(
                    title = when (theme) {
                        ThemeMode.SYSTEM -> stringResource(R.string.system_default)
                        ThemeMode.DARK -> stringResource(R.string.dark)
                        ThemeMode.LIGHT -> stringResource(R.string.light)
                    },
                    description = null,
                    value = theme.name,
                    selected = LocalThemeMode.current == theme
                ) {
                    themeViewModel.updateThemeMode(theme)
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun PlatformItem(
    platform: PlatformV2,
    onItemClick: () -> Unit
) {
    SettingItem(
        title = platform.name,
        description = if (ModelConstants.isDeepSeekEndpoint(platform.apiUrl)) {
            stringResource(if (platform.enabled) R.string.enabled else R.string.disabled)
        } else {
            "${getClientTypeDisplayName(platform.compatibleType)} • ${if (platform.enabled) stringResource(R.string.enabled) else stringResource(R.string.disabled)}"
        },
        onItemClick = onItemClick,
        showTrailingIcon = true,
        showLeadingIcon = false
    )
}
