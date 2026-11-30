package dev.chungjungsoo.gptmobile.presentation.ui.setting

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.presentation.common.SettingItem
import dev.chungjungsoo.gptmobile.presentation.common.SettingsSection
import kotlinx.coroutines.launch

private const val SOURCE_URL = "https://github.com/goncharovpavel/simple-byok-chat"
private const val ISSUES_URL = "https://github.com/goncharovpavel/simple-byok-chat/issues"
private const val FEEDBACK_URL = "https://t.me/pavel_goncharov"
private const val ORIGINAL_PROJECT_URL = "https://github.com/Taewan-P/gpt_mobile"

// Add this app's listing URLs after publication; an empty value keeps each store hidden.
private const val F_DROID_LISTING_URL = ""
private const val GOOGLE_PLAY_LISTING_URL = ""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onNavigationClick: () -> Unit,
    onNavigationToLicense: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName?.takeIf { it.isNotBlank() }
    val versionLabel = stringResource(R.string.about_version)
    val clipboardManager = LocalClipboard.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AboutTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationOnClick = onNavigationClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            SettingsSection(title = stringResource(R.string.app_identity)) {
                ListItem(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    headlineContent = { Text(stringResource(R.string.fork_app_name)) },
                    supportingContent = { Text(stringResource(R.string.about_edition)) },
                    leadingContent = {
                        Icon(
                            ImageVector.vectorResource(id = R.drawable.ic_info),
                            contentDescription = null
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
                SettingItem(
                    title = versionLabel,
                    description = if (version != null) {
                        stringResource(R.string.about_version_copy, version)
                    } else {
                        stringResource(R.string.about_version_unavailable)
                    },
                    enabled = version != null,
                    onItemClick = {
                        if (version != null) {
                            scope.launch {
                                clipboardManager.setClipEntry(ClipEntry(ClipData.newPlainText(versionLabel, version)))
                            }
                        }
                    },
                    showTrailingIcon = false,
                    showLeadingIcon = false
                )
            }
            SettingsSection(title = stringResource(R.string.legal)) {
                SettingItem(
                    title = stringResource(R.string.license),
                    description = stringResource(R.string.license_description),
                    onItemClick = onNavigationToLicense,
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = {
                        Icon(
                            ImageVector.vectorResource(id = R.drawable.ic_license),
                            contentDescription = null
                        )
                    }
                )
            }
            SettingsSection(title = stringResource(R.string.project_links)) {
                SettingItem(
                    title = stringResource(R.string.about_source_code),
                    onItemClick = { uriHandler.openUri(SOURCE_URL) },
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = {
                        Icon(
                            ImageVector.vectorResource(id = R.drawable.ic_github),
                            contentDescription = null
                        )
                    }
                )
                F_DROID_LISTING_URL.takeIf { it.isNotBlank() }?.let { listingUrl ->
                    SettingItem(
                        title = stringResource(R.string.f_droid),
                        onItemClick = { uriHandler.openUri(listingUrl) },
                        showTrailingIcon = true,
                        showLeadingIcon = true,
                        leadingIcon = {
                            Icon(
                                ImageVector.vectorResource(id = R.drawable.ic_f_droid),
                                contentDescription = null
                            )
                        }
                    )
                }
                GOOGLE_PLAY_LISTING_URL.takeIf { it.isNotBlank() }?.let { listingUrl ->
                    SettingItem(
                        title = stringResource(R.string.play_store),
                        onItemClick = { uriHandler.openUri(listingUrl) },
                        showTrailingIcon = true,
                        showLeadingIcon = true,
                        leadingIcon = {
                            Icon(
                                ImageVector.vectorResource(id = R.drawable.ic_play_store),
                                contentDescription = null
                            )
                        }
                    )
                }
                SettingItem(
                    title = stringResource(R.string.about_original_project),
                    onItemClick = { uriHandler.openUri(ORIGINAL_PROJECT_URL) },
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = {
                        Icon(
                            ImageVector.vectorResource(id = R.drawable.ic_github),
                            contentDescription = null
                        )
                    }
                )
            }
            SettingsSection(title = stringResource(R.string.support)) {
                SettingItem(
                    title = stringResource(R.string.bug_report),
                    description = stringResource(R.string.bug_report_description),
                    onItemClick = { uriHandler.openUri(ISSUES_URL) },
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = {
                        Icon(
                            ImageVector.vectorResource(id = R.drawable.ic_bug_report),
                            contentDescription = null
                        )
                    }
                )
                SettingItem(
                    title = stringResource(R.string.about_feedback),
                    description = stringResource(R.string.about_feedback_description),
                    onItemClick = { uriHandler.openUri(FEEDBACK_URL) },
                    showTrailingIcon = true,
                    showLeadingIcon = true,
                    leadingIcon = {
                        Icon(
                            ImageVector.vectorResource(id = R.drawable.ic_feedback),
                            contentDescription = null
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutTopAppBar(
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
                text = stringResource(R.string.about),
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
