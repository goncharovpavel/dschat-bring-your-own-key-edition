package dev.chungjungsoo.gptmobile.presentation.ui.chat

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider.getUriForFile
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCacheSummary
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCostSummary
import dev.chungjungsoo.gptmobile.data.context.DeepSeekContext
import dev.chungjungsoo.gptmobile.data.context.outputReserveTokens
import dev.chungjungsoo.gptmobile.data.database.entity.ACTIVE_REVISION_LATEST
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRun
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunStatus
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunTerminalError
import dev.chungjungsoo.gptmobile.data.database.entity.MessageV2
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.database.entity.ToolEvent
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveContent
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveRunId
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveThoughts
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveTimeline
import dev.chungjungsoo.gptmobile.data.database.entity.effectiveWebSources
import dev.chungjungsoo.gptmobile.data.model.DeepSeekReasoningEffort
import dev.chungjungsoo.gptmobile.presentation.common.ChatDisplayPreferencesViewModel
import dev.chungjungsoo.gptmobile.presentation.ui.setting.APIKeyDialog
import dev.chungjungsoo.gptmobile.util.isAssistantErrorMessage
import java.io.File
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    chatViewModel: ChatViewModel = hiltViewModel(),
    onBackAction: () -> Unit,
    onNavigateToLocalModels: () -> Unit = {}
) {
    val chatDisplayPreferences: ChatDisplayPreferencesViewModel = hiltViewModel()
    val expandRepliesByDefault by chatDisplayPreferences.expandRepliesByDefault.collectAsStateWithLifecycle()
    val containerSize = LocalWindowInfo.current.containerSize
    val screenWidthDp = with(LocalDensity.current) { containerSize.width.toDp() }
    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboard.current
    val systemChatMargin = 32.dp
    val maximumUserChatBubbleWidth = (screenWidthDp - systemChatMargin) * 0.8F
    val maximumOpponentChatBubbleWidth = screenWidthDp - systemChatMargin
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val chatRoom by chatViewModel.chatRoom.collectAsStateWithLifecycle()
    val deepSeekChatCost by chatViewModel.deepSeekChatCost.collectAsStateWithLifecycle()
    val deepSeekChatCache by chatViewModel.deepSeekChatCache.collectAsStateWithLifecycle()
    val deepSeekDeviceCost by chatViewModel.deepSeekDeviceCost.collectAsStateWithLifecycle()
    val deepSeekRunCosts by chatViewModel.deepSeekRunCosts.collectAsStateWithLifecycle()
    val deepSeekRunCaches by chatViewModel.deepSeekRunCaches.collectAsStateWithLifecycle()
    val groupedMessages by chatViewModel.groupedMessages.collectAsStateWithLifecycle()
    val listState = rememberChatListState(groupedMessages.userMessages.size)
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var isFollowingBottom by remember { mutableStateOf(true) }
    val agentRunsById by chatViewModel.agentRunsById.collectAsStateWithLifecycle()
    val runNoticesById by chatViewModel.runNoticesById.collectAsStateWithLifecycle()
    val toolEventsByRun by chatViewModel.toolEventsByRun.collectAsStateWithLifecycle()
    val indexStates by chatViewModel.indexStates.collectAsStateWithLifecycle()
    val loadingStates by chatViewModel.loadingStates.collectAsStateWithLifecycle()
    val deepSeekApiKeyRepair by chatViewModel.deepSeekApiKeyRepair.collectAsStateWithLifecycle()
    val isChatTitleDialogOpen by chatViewModel.isChatTitleDialogOpen.collectAsStateWithLifecycle()
    val isChatModelDialogOpen by chatViewModel.isChatModelDialogOpen.collectAsStateWithLifecycle()
    val chatContextState by chatViewModel.chatContextState.collectAsStateWithLifecycle()
    val isContextBusy by chatViewModel.isContextBusy.collectAsStateWithLifecycle()
    var isContextPlatformPickerOpen by rememberSaveable { mutableStateOf(false) }
    val messageEditSession by chatViewModel.messageEditSession.collectAsStateWithLifecycle()
    val isSelectTextSheetOpen by chatViewModel.isSelectTextSheetOpen.collectAsStateWithLifecycle()
    val selectedAttachments by chatViewModel.selectedAttachments.collectAsStateWithLifecycle()
    val attachmentNotice by chatViewModel.attachmentNotice.collectAsStateWithLifecycle()
    val needsLocalNetworkAccess by chatViewModel.needsLocalNetworkAccess.collectAsStateWithLifecycle()
    val appEnabledPlatforms by chatViewModel.enabledPlatformsInApp.collectAsStateWithLifecycle()
    val appAllPlatforms by chatViewModel.platformsInApp.collectAsStateWithLifecycle()
    val chatPlatformModels by chatViewModel.chatPlatformModels.collectAsStateWithLifecycle()
    val deepSeekModelSettings by chatViewModel.deepSeekModelSettings.collectAsStateWithLifecycle()
    val searchingRunIds by chatViewModel.searchingRunIds.collectAsStateWithLifecycle()
    val downloadedLocalModels by chatViewModel.downloadedLocalModels.collectAsStateWithLifecycle()
    val deepSeekPlatforms = appAllPlatforms.filter { ModelConstants.isDeepSeekEndpoint(it.apiUrl) }
    val deepSeekUids = deepSeekPlatforms.mapTo(mutableSetOf()) { it.uid }
    val enabledDeepSeekPlatforms = deepSeekPlatforms.filter {
        it.enabled && it.uid in chatViewModel.enabledPlatformsInChat
    }
    val attachmentsEnabled = enabledDeepSeekPlatforms.all {
        deepSeekModelSettings.attachments(resolvePlatformModel(it, chatPlatformModels, deepSeekModelSettings).model)
    }
    var deepSeekSettingsPlatformUid by rememberSaveable { mutableStateOf<String?>(null) }
    val enabledPlatformLookup = remember(appEnabledPlatforms) { appEnabledPlatforms.associateBy { it.uid } }
    val canUseChat = (chatViewModel.enabledPlatformsInChat.toSet() - appEnabledPlatforms.map { it.uid }.toSet()).isEmpty()
    val isIdle = loadingStates.all { it == ChatViewModel.LoadingState.Idle } && !isContextBusy
    val context = LocalContext.current
    val lastMessageIndex = groupedMessages.userMessages.lastIndex
    val firstContextUserMessageId = groupedMessages.assistantMessages.getOrNull(lastMessageIndex)
        ?.getOrNull(indexStates.getOrElse(lastMessageIndex) { 0 })
        ?.effectiveRunId()
        ?.let(agentRunsById::get)
        ?.firstContextUserMessageId
    var requestedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var sendAfterNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var sendAfterLocalNetworkPermission by rememberSaveable { mutableStateOf(false) }
    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && sendAfterLocalNetworkPermission) {
            chatViewModel.askQuestion()
            focusManager.clearFocus()
        } else if (!granted) {
            Toast.makeText(context, R.string.local_network_permission_required, Toast.LENGTH_SHORT).show()
        }
        sendAfterLocalNetworkPermission = false
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        requestedNotificationPermission = true
        if (sendAfterNotificationPermission) {
            if (needsLocalNetworkAccess &&
                Build.VERSION.SDK_INT >= 37 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
            ) {
                sendAfterLocalNetworkPermission = true
                localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            } else {
                chatViewModel.askQuestion()
                focusManager.clearFocus()
            }
        }
        sendAfterNotificationPermission = false
    }

    val scope = rememberCoroutineScope()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        chatViewModel.refreshLocalNetworkRequirement()
    }

    LaunchedEffect(isUserDragging, listState.isScrollInProgress, listState.canScrollForward, listState.lastScrolledBackward) {
        isFollowingBottom = nextFollowBottom(
            isFollowing = isFollowingBottom,
            isUserScrolling = isUserDragging || listState.isScrollInProgress,
            isScrollingAway = listState.lastScrolledBackward,
            canScrollForward = listState.canScrollForward
        )
    }

    LaunchedEffect(lastMessageIndex) {
        isFollowingBottom = true
    }

    ChatBottomAutoScroller(
        listState = listState,
        isEnabled = shouldAutoScrollToBottom(
            isFollowing = isFollowingBottom,
            isUserDragging = isUserDragging,
            isScrollInProgress = listState.isScrollInProgress,
            isScrollingAway = listState.lastScrolledBackward
        )
    )

    LaunchedEffect(attachmentNotice) {
        attachmentNotice?.let { notice ->
            Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
            chatViewModel.consumeAttachmentNotice()
        }
    }

    Scaffold(
        modifier = Modifier
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { focusManager.clearFocus() },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ChatTopBar(
                if (chatRoom.id == 0) stringResource(R.string.untitled_chat) else chatRoom.title,
                chatRoom.id > 0,
                chatViewModel.enabledPlatformsInChat.isNotEmpty(),
                onBackAction,
                scrollBehavior,
                chatViewModel::openChatTitleDialog,
                {
                    val deepSeekPlatformUid = enabledDeepSeekPlatforms.singleOrNull()?.uid
                    if (deepSeekPlatformUid != null && chatViewModel.enabledPlatformsInChat.size == 1) {
                        deepSeekSettingsPlatformUid = deepSeekPlatformUid
                    } else {
                        chatViewModel.openChatModelDialog()
                    }
                },
                onExportChatItemClick = { exportChat(context, chatViewModel) },
                onChatContextItemClick = {
                    val selected = chatViewModel.enabledPlatformsInChat
                    if (selected.size == 1) {
                        chatViewModel.openChatContextSettings(selected.single())
                    } else {
                        isContextPlatformPickerOpen = true
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (deepSeekDeviceCost.hasAttempts || chatViewModel.enabledPlatformsInChat.any { it in deepSeekUids }) {
                ChatCostTotals(deepSeekChatCost, deepSeekDeviceCost)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState
                ) {
                    itemsIndexed(
                        items = groupedMessages.userMessages,
                        key = { index, message -> chatMessagePairKey(message, index) }
                    ) { index, message ->
                        if (message.id == firstContextUserMessageId) {
                            ChatContextBoundary()
                        }
                        ChatMessagePair(
                            messageIndex = index,
                            message = message,
                            assistantMessages = groupedMessages.assistantMessages.getOrNull(index) ?: emptyList(),
                            agentRunsById = agentRunsById,
                            searchingRunIds = searchingRunIds,
                            deepSeekRunCosts = deepSeekRunCosts,
                            deepSeekRunCaches = deepSeekRunCaches,
                            deepSeekChatCache = deepSeekChatCache,
                            expandRepliesByDefault = expandRepliesByDefault,
                            deepSeekUids = deepSeekUids,
                            runNoticesById = runNoticesById,
                            toolEventsByRun = toolEventsByRun,
                            platformIndexState = indexStates.getOrElse(index) { 0 },
                            loadingStates = loadingStates,
                            enabledPlatformsInChat = chatViewModel.enabledPlatformsInChat,
                            enabledPlatformLookup = enabledPlatformLookup,
                            canUseChat = canUseChat,
                            isIdle = isIdle,
                            isActiveMessage = index == lastMessageIndex,
                            maximumUserChatBubbleWidth = maximumUserChatBubbleWidth,
                            maximumOpponentChatBubbleWidth = maximumOpponentChatBubbleWidth,
                            onEditQuestion = chatViewModel::openUserMessageEditDialog,
                            onEditAssistant = chatViewModel::openAssistantMessageEditDialog,
                            onCopyText = { copiedText ->
                                scope.launch {
                                    clipboardManager.setClipEntry(ClipEntry(ClipData.newPlainText(copiedText, copiedText)))
                                }
                            },
                            onPlatformClick = chatViewModel::updateChatPlatformIndex,
                            onSelectText = chatViewModel::openSelectTextSheet,
                            onRetry = chatViewModel::retryChat,
                            onReplaceDeepSeekApiKey = chatViewModel::openDeepSeekApiKeyRepair,
                            onShowPreviousRevision = chatViewModel::showPreviousAssistantRevision,
                            onShowNextRevision = chatViewModel::showNextAssistantRevision
                        )
                    }
                    if (groupedMessages.userMessages.isNotEmpty()) {
                        item(key = "chat-bottom-anchor") {
                            Spacer(Modifier.size(1.dp))
                        }
                    }
                }

                if (!isFollowingBottom && listState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 16.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        ScrollToBottomButton {
                            scope.launch {
                                listState.animateScrollToLatestChatMessage()
                                isFollowingBottom = true
                            }
                        }
                    }
                }
            }

            if (chatRoom.id >= 0 && enabledDeepSeekPlatforms.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    enabledDeepSeekPlatforms.forEach { platform ->
                        val resolvedPlatform = resolvePlatformModel(platform, chatPlatformModels, deepSeekModelSettings)
                        val model = resolvedPlatform.model
                        val effort = effectiveDeepSeekEffort(
                            resolvedPlatform,
                            DeepSeekReasoningEffort.fromValue(chatRoom.deepSeekReasoningEffort),
                            deepSeekModelSettings
                        ) ?: DeepSeekReasoningEffort.OFF
                        AssistChip(
                            onClick = { deepSeekSettingsPlatformUid = platform.uid },
                            label = {
                                Text(stringResource(R.string.deepseek_request_summary, deepSeekModelLabel(model), deepSeekEffortLabel(effort)))
                            }
                        )
                    }
                }
            }

            ChatInputBox(
                inputState = chatViewModel.question,
                chatEnabled = canUseChat && chatRoom.id >= 0,
                sendButtonEnabled = isIdle,
                isRunning = !isIdle,
                selectedAttachments = selectedAttachments,
                showWebSearch = chatRoom.id >= 0 && enabledDeepSeekPlatforms.any {
                    deepSeekModelSettings.webSearch(resolvePlatformModel(it, chatPlatformModels, deepSeekModelSettings).model)
                },
                webSearchSelected = chatRoom.webSearchEnabled,
                attachmentsEnabled = attachmentsEnabled,
                onToggleWebSearch = chatViewModel::toggleWebSearch,
                onFileSelected = { filePath -> chatViewModel.addSelectedFile(filePath) },
                onFileCopyFailed = chatViewModel::notifyAttachmentCopyFailed,
                onFileRemoved = { filePath -> chatViewModel.removeSelectedFile(filePath) },
                onCancelButtonClick = chatViewModel::cancelActiveRuns
            ) {
                if (!requestedNotificationPermission &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    sendAfterNotificationPermission = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (needsLocalNetworkAccess &&
                    Build.VERSION.SDK_INT >= 37 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
                ) {
                    sendAfterLocalNetworkPermission = true
                    localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                } else {
                    chatViewModel.askQuestion()
                    focusManager.clearFocus()
                }
            }
        }

        enabledDeepSeekPlatforms.firstOrNull { it.uid == deepSeekSettingsPlatformUid }?.let { platform ->
            val resolvedPlatform = resolvePlatformModel(platform, chatPlatformModels, deepSeekModelSettings)
            DeepSeekRequestSettingsDialog(
                currentModel = resolvedPlatform.model,
                currentEffort = resolvedPlatform.deepSeekEffort(chatRoom.deepSeekReasoningEffort),
                models = deepSeekModelSettings.enabledModels,
                reasoningDisabledModels = deepSeekModelSettings.enabledModels.filterTo(mutableSetOf()) {
                    deepSeekModelSettings.reasoningOverride(it) == false
                },
                onApply = { model, effort ->
                    chatViewModel.updateDeepSeekRequestSettings(platform.uid, model, effort)
                    deepSeekSettingsPlatformUid = null
                },
                onDismiss = { deepSeekSettingsPlatformUid = null }
            )
        }

        deepSeekApiKeyRepair?.let { repair ->
            APIKeyDialog(
                titleResId = R.string.replace_deepseek_api_key,
                isRequired = true,
                isSaving = repair.isSaving,
                errorMessage = if (repair.saveFailed) stringResource(R.string.deepseek_api_key_save_failed) else null,
                onConfirmRequest = chatViewModel::replaceDeepSeekApiKey,
                onDismissRequest = chatViewModel::closeDeepSeekApiKeyRepair
            )
        }

        if (isChatTitleDialogOpen) {
            ChatTitleDialog(
                initialTitle = chatRoom.title,
                onDefaultTitleMode = chatViewModel::generateDefaultChatTitle,
                onConfirmRequest = { title -> chatViewModel.updateChatTitle(title) },
                onDismissRequest = chatViewModel::closeChatTitleDialog
            )
        }

        if (isContextPlatformPickerOpen) {
            ChatContextPlatformPicker(
                platforms = appAllPlatforms.filter { it.uid in chatViewModel.enabledPlatformsInChat },
                onSelect = { uid ->
                    isContextPlatformPickerOpen = false
                    chatViewModel.openChatContextSettings(uid)
                },
                onDismiss = { isContextPlatformPickerOpen = false }
            )
        }
        chatContextState?.let { state ->
            val isDeepSeek = DeepSeekContext.modelLimit(state.platform) != null
            ChatContextDialog(
                platformName = state.platform.name,
                model = state.settings.model,
                contextWindowTokens = state.settings.overrideContextWindowTokens,
                detectedContextWindowTokens = state.settings.detectedContextWindowTokens,
                resumableReplies = state.settings.resumableReplies,
                supportsResumableReplies = state.settings.supportsResumableReplies,
                canCompact = chatRoom.id > 0 && isIdle && state.settings.canCompact,
                maxContextWindowTokens = state.settings.detectedContextWindowTokens.takeIf {
                    isDeepSeek || state.platform.compatibleType == dev.chungjungsoo.gptmobile.data.model.ClientType.LITERT_LM
                },
                minContextWindowTokens = if (isDeepSeek) outputReserveTokens(state.platform) + 1 else null,
                onConfirm = chatViewModel::saveChatContextSettings,
                onDismiss = chatViewModel::closeChatContextSettings
            )
        }
        if (isChatModelDialogOpen) {
            val platformNames = chatViewModel.enabledPlatformsInChat.associateWith { uid ->
                appAllPlatforms.find { it.uid == uid }?.name ?: stringResource(R.string.unknown)
            }
            ChatModelDialog(
                platformOrder = chatViewModel.enabledPlatformsInChat,
                initialModels = chatPlatformModels + deepSeekPlatforms.associate { platform ->
                    platform.uid to resolvePlatformModel(platform, chatPlatformModels, deepSeekModelSettings).model
                },
                platformNames = platformNames,
                platformClientTypes = appAllPlatforms.associate { it.uid to it.compatibleType },
                deepSeekPlatformUids = deepSeekUids,
                enabledDeepSeekModels = deepSeekModelSettings.enabledModels,
                downloadedLocalModels = downloadedLocalModels,
                onNavigateToLocalModels = onNavigateToLocalModels,
                onDismissRequest = chatViewModel::closeChatModelDialog,
                onConfirmRequest = { models ->
                    chatViewModel.updateChatPlatformModels(models)
                    chatViewModel.closeChatModelDialog()
                }
            )
        }

        messageEditSession?.let { session ->
            when (session.role) {
                ChatViewModel.MessageEditRole.USER -> {
                    UserMessageEditDialog(
                        initialQuestion = session.message,
                        attachments = session.attachments,
                        attachmentsEnabled = attachmentsEnabled,
                        onFileSelected = chatViewModel::addMessageEditFile,
                        onCopyFailed = chatViewModel::notifyAttachmentCopyFailed,
                        onFileRemoved = chatViewModel::removeMessageEditFile,
                        onDismissRequest = chatViewModel::discardMessageEditDialog,
                        onConfirmRequest = { question ->
                            if (chatViewModel.saveUserMessageEdit(question, session.attachments)) {
                                chatViewModel.finishMessageEditDialog()
                            }
                        }
                    )
                }

                ChatViewModel.MessageEditRole.ASSISTANT -> {
                    AssistantMessageEditDialog(
                        initialMessage = session.message,
                        attachments = session.attachments,
                        attachmentsEnabled = attachmentsEnabled,
                        onFileSelected = chatViewModel::addMessageEditFile,
                        onCopyFailed = chatViewModel::notifyAttachmentCopyFailed,
                        onFileRemoved = chatViewModel::removeMessageEditFile,
                        onDismissRequest = chatViewModel::discardMessageEditDialog,
                        onConfirmRequest = { message, thoughts ->
                            if (chatViewModel.saveAssistantMessageEdit(message, thoughts, session.attachments)) {
                                chatViewModel.finishMessageEditDialog()
                            }
                        }
                    )
                }
            }
        }

        if (isSelectTextSheetOpen) {
            val selectedText by chatViewModel.selectedText.collectAsStateWithLifecycle()
            ModalBottomSheet(onDismissRequest = chatViewModel::closeSelectTextSheet) {
                SelectionContainer(
                    modifier = Modifier
                        .padding(24.dp)
                        .heightIn(min = 200.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(selectedText)
                }
            }
        }
    }
}

@Composable
private fun ChatContextBoundary() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(R.string.deepseek_context_boundary),
            modifier = Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ChatMessagePair(
    messageIndex: Int,
    message: MessageV2,
    assistantMessages: List<MessageV2>,
    agentRunsById: Map<String, AgentRun>,
    searchingRunIds: Set<String>,
    deepSeekRunCosts: Map<String, DeepSeekCostSummary>,
    deepSeekRunCaches: Map<String, DeepSeekCacheSummary>,
    deepSeekChatCache: DeepSeekCacheSummary,
    expandRepliesByDefault: Boolean,
    deepSeekUids: Set<String>,
    runNoticesById: Map<String, List<ChatRunNotice>>,
    toolEventsByRun: Map<String, List<ToolEvent>>,
    platformIndexState: Int,
    loadingStates: List<ChatViewModel.LoadingState>,
    enabledPlatformsInChat: List<String>,
    enabledPlatformLookup: Map<String, PlatformV2>,
    canUseChat: Boolean,
    isIdle: Boolean,
    isActiveMessage: Boolean,
    maximumUserChatBubbleWidth: Dp,
    maximumOpponentChatBubbleWidth: Dp,
    onEditQuestion: (MessageV2) -> Unit,
    onEditAssistant: (Int, Int) -> Unit,
    onCopyText: (String) -> Unit,
    onPlatformClick: (Int, Int) -> Unit,
    onSelectText: (String) -> Unit,
    onRetry: (Int, Int) -> Unit,
    onReplaceDeepSeekApiKey: (String) -> Unit,
    onShowPreviousRevision: (Int, Int) -> Unit,
    onShowNextRevision: (Int, Int) -> Unit
) {
    val selectedAssistantMessage = assistantMessages.getOrNull(platformIndexState)
    val assistantContent = selectedAssistantMessage?.effectiveContent() ?: ""
    val assistantThoughts = selectedAssistantMessage?.effectiveThoughts() ?: ""
    val assistantTimeline = selectedAssistantMessage?.effectiveTimeline().orEmpty()
    val selectedRunId = selectedAssistantMessage?.effectiveRunId()
    val agentRun = selectedRunId?.let(agentRunsById::get)
    val toolEvents = selectedRunId?.let(toolEventsByRun::get).orEmpty()
    val canShowPreviousRevision = selectedAssistantMessage?.let { assistantMessage ->
        assistantMessage.revisions.isNotEmpty() &&
            assistantMessage.activeRevisionIndex < assistantMessage.revisions.lastIndex
    } ?: false
    val canShowNextRevision = selectedAssistantMessage?.let { assistantMessage ->
        assistantMessage.revisions.isNotEmpty() &&
            assistantMessage.activeRevisionIndex != ACTIVE_REVISION_LATEST
    } ?: false
    val selectedPlatformUid = enabledPlatformsInChat.getOrElse(platformIndexState) { "" }
    val isCurrentPlatformLoading =
        loadingStates.getOrElse(platformIndexState) { ChatViewModel.LoadingState.Idle } == ChatViewModel.LoadingState.Loading
    val canEdit = canUseChat && isIdle
    val canRetry = canUseChat && isActiveMessage && !isCurrentPlatformLoading
    val hasFailed = agentRun?.status == AgentRunStatus.FAILED
    val isError = hasFailed && isAssistantErrorMessage(assistantContent)
    val displayedAssistantContent = if (hasFailed) localizedAssistantFailureContent(assistantContent) else assistantContent
    val canReplaceDeepSeekApiKey = canRetry && isIdle &&
        selectedAssistantMessage?.activeRevisionIndex == ACTIVE_REVISION_LATEST &&
        agentRun?.terminalError == AgentRunTerminalError.DEEPSEEK_API_KEY_REJECTED &&
        enabledPlatformLookup[selectedPlatformUid]?.let { ModelConstants.isDeepSeekEndpoint(it.apiUrl) } == true

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            UserChatBubble(
                modifier = Modifier.widthIn(max = maximumUserChatBubbleWidth),
                text = message.content,
                files = message.attachments.map { it.filePathForDisplay },
                contentIdentity = chatMessagePairKey(message, messageIndex),
                canEdit = canEdit,
                onCopyClick = { onCopyText(message.content) },
                onEditClick = { onEditQuestion(message) }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (enabledPlatformsInChat.size > 1) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    enabledPlatformsInChat.forEachIndexed { platformIndex, uid ->
                        PlatformButton(
                            name = enabledPlatformLookup[uid]?.name ?: stringResource(R.string.unknown),
                            selected = platformIndexState == platformIndex,
                            onPlatformClick = { onPlatformClick(messageIndex, platformIndex) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
            }
            OpponentChatBubble(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .widthIn(max = maximumOpponentChatBubbleWidth),
                canEdit = canEdit,
                canRetry = canRetry,
                isLoading = isActiveMessage && isCurrentPlatformLoading,
                isError = isError,
                text = displayedAssistantContent,
                thoughts = assistantThoughts,
                timeline = assistantTimeline,
                attachments = selectedAssistantMessage?.attachments.orEmpty().map { it.filePathForDisplay },
                agentRun = agentRun,
                runNotices = selectedRunId?.let(runNoticesById::get).orEmpty(),
                toolEvents = toolEvents,
                contentIdentity = "$messageIndex:$selectedPlatformUid:${selectedRunId.orEmpty()}:${selectedAssistantMessage?.activeRevisionIndex}",
                detailsIdentity = "${chatMessagePairKey(message, messageIndex)}:$selectedPlatformUid",
                detailsExpandedByDefault = expandRepliesByDefault,
                revisionIndexLabel = selectedAssistantMessage?.let { assistantMessage ->
                    val totalRevisions = assistantMessage.revisions.size + 1
                    if (assistantMessage.activeRevisionIndex == ACTIVE_REVISION_LATEST) {
                        stringResource(
                            R.string.revision_counter,
                            totalRevisions,
                            totalRevisions
                        )
                    } else {
                        stringResource(
                            R.string.revision_counter,
                            assistantMessage.revisions.size - assistantMessage.activeRevisionIndex,
                            totalRevisions
                        )
                    }
                },
                canShowPreviousRevision = canShowPreviousRevision,
                canShowNextRevision = canShowNextRevision,
                onCopyClick = { onCopyText(displayedAssistantContent) },
                onSelectClick = { onSelectText(displayedAssistantContent) },
                onViewFull = onSelectText,
                onRetryClick = { onRetry(messageIndex, platformIndexState) },
                onEditClick = { onEditAssistant(messageIndex, platformIndexState) },
                onShowPreviousRevision = { onShowPreviousRevision(messageIndex, platformIndexState) },
                onShowNextRevision = { onShowNextRevision(messageIndex, platformIndexState) },
                detailsHeader = {
                    GPTMobileIcon(
                        loading = shouldShowReplyLoadingIndicator(
                            isActiveMessage = isActiveMessage,
                            loadingStates = loadingStates
                        )
                    )
                }
            ) {
                if (selectedRunId != null && selectedRunId in searchingRunIds && isCurrentPlatformLoading) {
                    Text(stringResource(R.string.web_search_searching), style = MaterialTheme.typography.bodySmall)
                }
                val uriHandler = LocalUriHandler.current
                val sources = selectedAssistantMessage?.effectiveWebSources().orEmpty()
                if (sources.isNotEmpty()) {
                    Text(stringResource(R.string.web_search_sources), style = MaterialTheme.typography.labelLarge)
                    sources.forEach { source ->
                        val domain = URI(source.url).host
                        TextButton(onClick = { runCatching { uriHandler.openUri(source.url) } }) {
                            Text(if (source.title == domain) domain else "${source.title} ($domain)")
                        }
                    }
                }
                if (canReplaceDeepSeekApiKey) {
                    TextButton(onClick = { onReplaceDeepSeekApiKey(selectedPlatformUid) }) {
                        Text(stringResource(R.string.replace_deepseek_api_key))
                    }
                }
                val replyCost = selectedRunId?.let(deepSeekRunCosts::get)
                if (replyCost != null && (!isCurrentPlatformLoading || replyCost.knownAttempts > 0)) {
                    ReplyCost(replyCost)
                }
                if (selectedAssistantMessage != null && (!isActiveMessage || !isCurrentPlatformLoading) &&
                    (agentRun?.requestEndpoint != null || selectedAssistantMessage.platformType in deepSeekUids || replyCost != null)
                ) {
                    DeepSeekReplyDetails(
                        run = agentRun,
                        identity = "$messageIndex:$selectedPlatformUid:${selectedRunId.orEmpty()}",
                        replyCache = selectedRunId?.let(deepSeekRunCaches::get) ?: DeepSeekCacheSummary(),
                        chatCache = deepSeekChatCache
                    )
                }
            }
        }
    }
}

private fun PlatformV2.deepSeekEffort(value: String?): DeepSeekReasoningEffort =
    DeepSeekReasoningEffort.fromValue(value) ?: if (reasoning) DeepSeekReasoningEffort.HIGH else DeepSeekReasoningEffort.OFF

private fun chatMessagePairKey(message: MessageV2, index: Int): String =
    "message-${message.createdAt}-$index"

internal fun shouldShowReplyLoadingIndicator(
    isActiveMessage: Boolean,
    loadingStates: List<ChatViewModel.LoadingState>
): Boolean = isActiveMessage && loadingStates.any { it == ChatViewModel.LoadingState.Loading }

@Composable
internal fun rememberChatListState(messageCount: Int): LazyListState = key(messageCount > 0) {
    rememberLazyListState(initialFirstVisibleItemIndex = messageCount)
}

internal fun nextFollowBottom(
    isFollowing: Boolean,
    isUserScrolling: Boolean,
    isScrollingAway: Boolean,
    canScrollForward: Boolean
): Boolean = when {
    !canScrollForward -> true
    isUserScrolling && isScrollingAway -> false
    else -> isFollowing
}

internal fun shouldAutoScrollToBottom(
    isFollowing: Boolean,
    isUserDragging: Boolean,
    isScrollInProgress: Boolean,
    isScrollingAway: Boolean
): Boolean = isFollowing &&
    !isUserDragging &&
    !(isScrollInProgress && isScrollingAway)

@Composable
internal fun ChatBottomAutoScroller(
    listState: LazyListState,
    isEnabled: Boolean
) {
    LaunchedEffect(listState, isEnabled) {
        if (!isEnabled) return@LaunchedEffect

        snapshotFlow { listState.layoutInfo }
            .collectLatest { layoutInfo ->
                val latestItemIndex = layoutInfo.totalItemsCount - 1
                if (latestItemIndex >= 0 && listState.canScrollForward) {
                    listState.requestScrollToItem(latestItemIndex)
                }
            }
    }
}

internal suspend fun LazyListState.animateScrollToLatestChatMessage() {
    val latestItemIndex = layoutInfo.totalItemsCount - 1
    if (latestItemIndex >= 0) {
        animateScrollToItem(latestItemIndex)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ChatTopBar(
    title: String,
    isMenuItemEnabled: Boolean,
    isModelItemEnabled: Boolean,
    onBackAction: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    onChatTitleItemClick: () -> Unit,
    onChatModelItemClick: () -> Unit,
    onExportChatItemClick: () -> Unit,
    onChatContextItemClick: () -> Unit
) {
    var isDropDownMenuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(
                onClick = onBackAction
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.go_back))
            }
        },
        actions = {
            IconButton(
                enabled = isModelItemEnabled,
                onClick = onChatModelItemClick
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = R.drawable.ic_model),
                    contentDescription = stringResource(R.string.chat_models)
                )
            }
            IconButton(
                onClick = { isDropDownMenuExpanded = isDropDownMenuExpanded.not() }
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.options))
            }

            ChatDropdownMenu(
                isDropdownMenuExpanded = isDropDownMenuExpanded,
                isMenuItemEnabled = isMenuItemEnabled,
                onDismissRequest = { isDropDownMenuExpanded = false },
                onChatTitleItemClick = {
                    onChatTitleItemClick.invoke()
                    isDropDownMenuExpanded = false
                },
                onExportChatItemClick = onExportChatItemClick,
                onChatContextItemClick = onChatContextItemClick
            )
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
fun ChatDropdownMenu(
    isDropdownMenuExpanded: Boolean,
    isMenuItemEnabled: Boolean,
    onDismissRequest: () -> Unit,
    onChatTitleItemClick: () -> Unit,
    onExportChatItemClick: () -> Unit,
    onChatContextItemClick: () -> Unit = {}
) {
    DropdownMenu(
        modifier = Modifier.wrapContentSize(),
        expanded = isDropdownMenuExpanded,
        onDismissRequest = onDismissRequest
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.chat_context_title)) },
            onClick = {
                onChatContextItemClick()
                onDismissRequest()
            }
        )
        DropdownMenuItem(
            enabled = isMenuItemEnabled,
            text = { Text(text = stringResource(R.string.update_chat_title)) },
            onClick = onChatTitleItemClick
        )
        /* Export Chat */
        DropdownMenuItem(
            enabled = isMenuItemEnabled,
            text = { Text(text = stringResource(R.string.export_chat)) },
            onClick = {
                onExportChatItemClick()
                onDismissRequest()
            }
        )
    }
}

private fun exportChat(context: Context, chatViewModel: ChatViewModel) {
    try {
        val (fileName, fileContent) = chatViewModel.exportChat(
            toolTraceLabels = context.toolTraceLabels(),
            legacyOrderNotice = context.getString(R.string.legacy_assistant_order_unavailable)
        )
        val file = File(context.getExternalFilesDir(null), fileName)
        file.writeText(fileContent)
        val uri = getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Chat Export").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resInfo = context.packageManager.queryIntentActivities(chooser, PackageManager.MATCH_DEFAULT_ONLY)
        resInfo.forEach { res ->
            context.grantUriPermission(res.activityInfo.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    } catch (e: Exception) {
        Log.e("ChatExport", "Failed to export chat", e)
        Toast.makeText(context, "Failed to export chat", Toast.LENGTH_SHORT).show()
    }
}

private fun Context.toolTraceLabels(): ToolTraceLabels = ToolTraceLabels(
    expandToolTrace = getString(R.string.tool_trace_expand_content_description),
    collapseToolTrace = getString(R.string.tool_trace_collapse_content_description),
    expand = getString(R.string.tool_trace_expand),
    collapse = getString(R.string.tool_trace_collapse),
    call = getString(R.string.tool_trace_call_singular),
    calls = getString(R.string.tool_trace_call_plural),
    running = getString(R.string.tool_trace_status_running),
    failed = getString(R.string.tool_trace_status_failed),
    completedWithErrors = getString(R.string.tool_trace_status_completed_with_errors),
    canceled = getString(R.string.tool_trace_status_canceled),
    completed = getString(R.string.tool_trace_status_completed),
    status = getString(R.string.tool_trace_status),
    callId = getString(R.string.tool_trace_call_id),
    connection = getString(R.string.tool_trace_connection),
    tool = getString(R.string.tool_trace_tool),
    modelTool = getString(R.string.tool_trace_model_tool),
    timing = getString(R.string.tool_trace_timing),
    error = getString(R.string.tool_trace_error),
    arguments = getString(R.string.tool_trace_arguments),
    result = getString(R.string.tool_trace_result),
    exportHeader = { count -> getString(R.string.tool_trace_export_header, count) },
    startedAt = getString(R.string.tool_trace_timing_started_at)
)

@Preview
@Composable
fun ChatInputBox(
    inputState: TextFieldState = rememberTextFieldState(),
    chatEnabled: Boolean = true,
    sendButtonEnabled: Boolean = true,
    isRunning: Boolean = false,
    selectedAttachments: List<ChatAttachmentDraft> = emptyList(),
    attachmentsEnabled: Boolean = true,
    showWebSearch: Boolean = false,
    webSearchSelected: Boolean = false,
    onToggleWebSearch: () -> Unit = {},
    onFileSelected: (String) -> Unit = {},
    onFileCopyFailed: () -> Unit = {},
    onFileRemoved: (String) -> Unit = {},
    onCancelButtonClick: () -> Unit = {},
    onSendButtonClick: () -> Unit = {}
) {
    val localStyle = LocalTextStyle.current
    val mergedStyle = localStyle.merge(TextStyle(color = LocalContentColor.current))
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chatInputLineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 5)
    val hasQuestionText = inputState.text.isNotEmpty()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch {
                val filePath = withContext(Dispatchers.IO) {
                    copyFileToAppDirectory(context, it)
                }
                if (filePath != null) onFileSelected(filePath) else onFileCopyFailed()
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 2.dp
    ) {
        Column {
            if (selectedAttachments.isNotEmpty()) {
                FileThumbnailRow(
                    selectedAttachments = selectedAttachments,
                    onFileRemoved = onFileRemoved
                )
            }
            BasicTextField(
                state = inputState,
                modifier = Modifier.fillMaxWidth(),
                enabled = chatEnabled,
                textStyle = mergedStyle,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                lineLimits = chatInputLineLimits,
                decorator = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (attachmentsEnabled) {
                            IconButton(
                                enabled = chatEnabled,
                                onClick = { filePickerLauncher.launch("image/*") }
                            ) {
                                Icon(
                                    imageVector = ImageVector.vectorResource(R.drawable.ic_attach_file),
                                    contentDescription = stringResource(R.string.attach_file)
                                )
                            }
                        }
                        if (showWebSearch) {
                            IconToggleButton(checked = webSearchSelected, enabled = chatEnabled && !isRunning, onCheckedChange = { onToggleWebSearch() }) {
                                Box(modifier = Modifier.size(26.dp)) {
                                    Icon(
                                        imageVector = ImageVector.vectorResource(R.drawable.ic_globe),
                                        contentDescription = stringResource(R.string.flash_web_search),
                                        modifier = Modifier.size(24.dp),
                                        tint = if (webSearchSelected) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                    )
                                    if (webSearchSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(14.dp)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                                                .testTag("web_search_check"),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp)
                        ) {
                            if (inputState.text.isEmpty()) {
                                Text(
                                    modifier = Modifier.alpha(0.38f),
                                    text = if (chatEnabled) stringResource(R.string.ask_a_question) else stringResource(R.string.some_platforms_disabled)
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                innerTextField()
                            }
                        }
                        IconButton(
                            enabled = isRunning || (chatEnabled && sendButtonEnabled && (hasQuestionText || selectedAttachments.any { it.status != ChatAttachmentDraft.Status.Failed })),
                            onClick = if (isRunning) onCancelButtonClick else onSendButtonClick
                        ) {
                            if (isRunning) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.cancel_active_runs)
                                )
                            } else {
                                Icon(
                                    imageVector = ImageVector.vectorResource(id = R.drawable.ic_send),
                                    contentDescription = stringResource(R.string.send)
                                )
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
internal fun FileThumbnailRow(
    selectedAttachments: List<ChatAttachmentDraft>,
    onFileRemoved: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        selectedAttachments.forEach { attachment ->
            FileThumbnail(
                attachment = attachment,
                onRemove = { onFileRemoved(attachment.sourceFilePath) }
            )
        }
    }
}

@Composable
internal fun FileThumbnail(
    attachment: ChatAttachmentDraft,
    onRemove: () -> Unit
) {
    val file = File(attachment.preparedFilePath ?: attachment.sourceFilePath)
    val isImage = isImageFile(file.extension)

    Column(
        modifier = Modifier.width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (isImage) {
                AttachmentImageThumbnail(
                    filePath = file.path,
                    fallbackTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxSize(),
                    fallbackModifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_file),
                    contentDescription = file.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(
                            MaterialTheme.colorScheme.error,
                            RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.remove),
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            if (attachment.status == ChatAttachmentDraft.Status.Preparing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .size(18.dp),
                    strokeWidth = 2.dp
                )
            }
        }

        Text(
            text = file.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .padding(top = 4.dp)
                .width(72.dp)
        )

        attachment.notice?.let { notice ->
            Text(
                text = notice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.width(72.dp)
            )
        }

        attachment.errorMessage?.let { errorMessage ->
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.width(72.dp)
            )
        }
    }
}

internal fun copyFileToAppDirectory(context: Context, uri: android.net.Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val rawFileName = getFileName(context, uri)
        val sanitizedFileName = sanitizeFileName(rawFileName)

        val attachmentsDir = File(context.filesDir, "attachments")
        attachmentsDir.mkdirs()

        var targetFile = File(attachmentsDir, sanitizedFileName)

        // If file exists, append timestamp to avoid overwrites
        if (targetFile.exists()) {
            val nameWithoutExt = sanitizedFileName.substringBeforeLast(".")
            val ext = sanitizedFileName.substringAfterLast(".", "")
            val uniqueName = if (ext.isNotEmpty()) {
                "${nameWithoutExt}_${System.currentTimeMillis()}.$ext"
            } else {
                "${sanitizedFileName}_${System.currentTimeMillis()}"
            }
            targetFile = File(attachmentsDir, uniqueName)
        }

        // Verify canonical path is within attachments directory to prevent path traversal
        val attachmentsDirCanonical = attachmentsDir.canonicalPath
        val targetFileCanonical = targetFile.canonicalPath
        if (!targetFileCanonical.startsWith(attachmentsDirCanonical + File.separator) &&
            targetFileCanonical != attachmentsDirCanonical
        ) {
            return null
        }

        inputStream.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        targetFile.absolutePath
    } catch (e: Exception) {
        null
    }
}

private fun getFileName(context: Context, uri: android.net.Uri): String {
    var fileName = "attachment_${System.currentTimeMillis()}"

    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && nameIndex != -1) {
            fileName = cursor.getString(nameIndex) ?: fileName
        }
    }

    return fileName
}

private fun sanitizeFileName(fileName: String): String {
    val maxLength = 200

    // Remove path separators and ".." segments
    val withoutPathTraversal = fileName
        .replace("..", "")
        .replace("/", "")
        .replace("\\", "")

    // Keep only safe characters: alphanumerics, dash, underscore, dot
    val sanitized = withoutPathTraversal
        .filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
        .take(maxLength)
        .trim('.')

    // If sanitized name is empty, generate a fallback
    return sanitized.ifEmpty { "attachment_${System.currentTimeMillis()}" }
}

private fun isImageFile(extension: String?): Boolean {
    val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp")
    return extension?.lowercase() in imageExtensions
}

@Composable
fun ScrollToBottomButton(onClick: () -> Unit) {
    SmallFloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    ) {
        Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.scroll_to_bottom_icon))
    }
}
