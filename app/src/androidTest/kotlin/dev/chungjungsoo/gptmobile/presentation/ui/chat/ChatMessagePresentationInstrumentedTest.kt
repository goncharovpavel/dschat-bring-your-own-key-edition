package dev.chungjungsoo.gptmobile.presentation.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCacheSummary
import dev.chungjungsoo.gptmobile.data.database.entity.AssistantTimelineItem
import dev.chungjungsoo.gptmobile.data.database.entity.AssistantTimelineItemType
import dev.chungjungsoo.gptmobile.data.database.entity.ToolEvent
import dev.chungjungsoo.gptmobile.data.database.entity.ToolEventStatus
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatMessagePresentationInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun composerCanToggleWebSearchAndSendAnImageWithoutText() {
        var sent = false
        composeRule.setContent {
            GPTMobileTheme {
                var searchEnabled by remember { mutableStateOf(false) }
                ChatInputBox(
                    selectedAttachments = listOf(
                        ChatAttachmentDraft("/missing/example.png", status = ChatAttachmentDraft.Status.Ready)
                    ),
                    showWebSearch = true,
                    webSearchSelected = searchEnabled,
                    onToggleWebSearch = { searchEnabled = !searchEnabled },
                    onSendButtonClick = { sent = true }
                )
            }
        }

        composeRule.onNodeWithTag("web_search_check", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Search the web").assertIsOff().performClick().assertIsOn()
        composeRule.onNodeWithTag("web_search_check", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithContentDescription("Send").performClick()
        composeRule.runOnIdle { assertTrue(sent) }
        composeRule.onNodeWithContentDescription("Search the web").assertIsOn().performClick().assertIsOff()
        composeRule.onNodeWithTag("web_search_check", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun completedMessageShowsInlineToolbar() {
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Answer",
                    canRetry = false,
                    isLoading = false
                )
            }
        }

        composeRule.onNodeWithContentDescription("Message actions").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Copy Text").assertDoesNotExist()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithContentDescription("Copy Text").assertExists()
        composeRule.onNodeWithContentDescription("Select Text").assertExists()
    }

    @Test
    fun userMessageExposesLongPressActionsToAccessibility() {
        composeRule.setContent {
            GPTMobileTheme {
                UserChatBubble(
                    text = "Question",
                    canEdit = true
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Question").fetchSemanticsNodes().size == 1
        }
        composeRule
            .onNodeWithText("Question")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
            .performSemanticsAction(SemanticsActions.OnLongClick)
        composeRule.onNodeWithText("Copy Text").assertExists()
        composeRule.onNodeWithText("Edit").assertExists()
    }

    @Test
    fun streamingAssistantHidesActionsAndUsesExactlyOneSignal() {
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Answer",
                    canRetry = false,
                    isLoading = true
                )
            }
        }

        composeRule.onNodeWithContentDescription("Copy Text").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Message actions").assertDoesNotExist()
        composeRule.onNodeWithText("Answer").assertExists()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithText("Answer").assertExists()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.onNodeWithContentDescription("Tool in progress").assertDoesNotExist()
    }

    @Test
    fun activeToolKeepsOneStreamingIndicatorVisible() {
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Answer",
                    canRetry = false,
                    isLoading = true,
                    timeline = listOf(
                        AssistantTimelineItem(AssistantTimelineItemType.TEXT, content = "Answer"),
                        AssistantTimelineItem(AssistantTimelineItemType.TOOL, toolSequence = 0)
                    ),
                    toolEvents = listOf(toolEvent(status = ToolEventStatus.RUNNING))
                )
            }
        }

        composeRule.onNodeWithText("Details").assertExists()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.onNodeWithContentDescription("Tool in progress").assertDoesNotExist()
    }

    @Test
    fun streamingBeforeAndAfterAnswerKeepsOneIndicator() {
        var answer by mutableStateOf("")
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = answer,
                    canRetry = false,
                    isLoading = true,
                    contentIdentity = "streaming-reply",
                    detailsIdentity = "streaming-reply"
                )
            }
        }

        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        val collapsedDotTop = composeRule.onNodeWithContentDescription("Generating response").fetchSemanticsNode().boundsInRoot.top
        val collapsedDetailsTop = composeRule.onNodeWithText("Details").fetchSemanticsNode().boundsInRoot.top
        assertTrue(collapsedDotTop < collapsedDetailsTop)

        composeRule.onNodeWithText("Details").performClick()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        val expandedDetailsTop = composeRule.onNodeWithText("Details").fetchSemanticsNode().boundsInRoot.top
        val expandedDotTop = composeRule.onNodeWithContentDescription("Generating response").fetchSemanticsNode().boundsInRoot.top
        assertTrue(expandedDotTop < expandedDetailsTop)

        composeRule.runOnIdle { answer = "Answer in progress" }
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        val answerTop = composeRule.onNodeWithText("Answer in progress").fetchSemanticsNode().boundsInRoot.top
        val dotTop = composeRule.onNodeWithContentDescription("Generating response").fetchSemanticsNode().boundsInRoot.top
        val detailsTop = composeRule.onNodeWithText("Details").fetchSemanticsNode().boundsInRoot.top
        assertTrue(answerTop < dotTop)
        assertTrue(dotTop < detailsTop)
    }

    @Test
    fun indicatorDisappearsAfterCompletionErrorOrCancellation() {
        var loading by mutableStateOf(true)
        var error by mutableStateOf(false)
        var answer by mutableStateOf("")
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = answer,
                    canRetry = true,
                    isLoading = loading,
                    isError = error,
                    contentIdentity = "lifecycle"
                )
            }
        }
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.runOnIdle { answer = "Completed answer"; loading = false }
        composeRule.onNodeWithContentDescription("Generating response").assertDoesNotExist()
        composeRule.runOnIdle { loading = true }
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.runOnIdle { error = true; loading = false }
        composeRule.onNodeWithContentDescription("Generating response").assertDoesNotExist()
        composeRule.runOnIdle { error = false; loading = true }
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.runOnIdle { loading = false }
        composeRule.onNodeWithContentDescription("Generating response").assertDoesNotExist()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
    }

    @Test
    fun loadingLogoShowsProgressRing() {
        composeRule.setContent {
            GPTMobileTheme {
                GPTMobileIcon(loading = true)
            }
        }

        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
    }

    @Test
    fun expandedPostToolStreamingRetainsOneTrailingDot() {
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Answer",
                    canRetry = false,
                    isLoading = true,
                    timeline = listOf(
                        AssistantTimelineItem(AssistantTimelineItemType.TEXT, content = "Answer"),
                        AssistantTimelineItem(AssistantTimelineItemType.TOOL, toolSequence = 0)
                    ),
                    toolEvents = listOf(toolEvent()),
                    attachments = listOf("cache/notes.txt"),
                    contentIdentity = "post-tool"
                )
            }
        }

        composeRule.onNodeWithContentDescription("notes.txt").assertExists()
        composeRule.onNodeWithText("Details").performClick()

        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.onNodeWithContentDescription("Tool in progress").assertDoesNotExist()
        val dotTop = composeRule.onNodeWithContentDescription("Generating response").fetchSemanticsNode().boundsInRoot.top
        val attachmentTop = composeRule.onNodeWithContentDescription("notes.txt").fetchSemanticsNode().boundsInRoot.top
        assertTrue(attachmentTop < dotTop)
    }

    @Test
    fun expandedStreamingThinkingPlacesIndicatorBelowContent() {
        composeRule.setContent {
            GPTMobileTheme {
                ThinkingBlock(
                    thoughts = "Detailed reasoning",
                    contentIdentity = "thinking-stream",
                    isLoading = true
                )
            }
        }

        composeRule.onNode(hasClickAction()).performClick()

        composeRule.onNodeWithText("Detailed reasoning").assertExists()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertDoesNotExist()
    }

    @Test
    fun failedRetryStaysOnToolbarWithoutCopy() {
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Error: failed",
                    canRetry = true,
                    isLoading = false,
                    isError = true,
                    canEdit = true
                )
            }
        }

        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithContentDescription("Message actions").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Copy Text").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Retry").assertExists()
        composeRule.onNodeWithText("Retry may run assigned tools again.").assertExists()
    }

    @Test
    fun successfulRetryOnToolbarShowsToolsWarningOnce() {
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Answer",
                    canRetry = true,
                    isLoading = false
                )
            }
        }

        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithContentDescription("Copy Text").assertExists()
        composeRule.onNodeWithContentDescription("Retry").assertExists()
        composeRule.onAllNodesWithText("Retry may run assigned tools again.").assertCountEquals(1)
    }

    @Test
    fun expandedDetailsKeepProcessesBelowSingleAnswer() {
        val thoughts = "Thought process " + "additional reasoning ".repeat(2)
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Answer",
                    thoughts = thoughts,
                    timeline = listOf(
                        AssistantTimelineItem(AssistantTimelineItemType.THINKING, content = thoughts),
                        AssistantTimelineItem(AssistantTimelineItemType.TEXT, content = "Answer"),
                        AssistantTimelineItem(AssistantTimelineItemType.TOOL, toolSequence = 0)
                    ),
                    toolEvents = listOf(toolEvent()),
                    attachments = listOf("cache/notes.txt"),
                    canRetry = false,
                    isLoading = false,
                    contentIdentity = "message-1",
                    detailsHeader = { Text("Reply indicator") },
                    detailsContent = { Text("Reply details and cost") }
                )
            }
        }

        composeRule.onAllNodesWithText("Answer").assertCountEquals(1)
        val collapsedAnswerTop = composeRule.onNodeWithText("Answer").fetchSemanticsNode().boundsInRoot.top
        val collapsedAttachmentTop = composeRule.onNodeWithContentDescription("notes.txt").fetchSemanticsNode().boundsInRoot.top
        val collapsedDetailsTop = composeRule.onNodeWithText("Details").fetchSemanticsNode().boundsInRoot.top
        assertTrue(collapsedAnswerTop < collapsedAttachmentTop)
        assertTrue(collapsedAttachmentTop < collapsedDetailsTop)
        composeRule.onNodeWithText("Reply indicator").assertDoesNotExist()
        composeRule.onNodeWithText("Reply details and cost").assertDoesNotExist()
        composeRule.onNodeWithText("View thinking process").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Expand tool trace").assertDoesNotExist()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onAllNodesWithText("Answer").assertCountEquals(1)
        composeRule.onNodeWithText("Thought process", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("View thinking process").performClick()
        val answerTop = composeRule.onNodeWithText("Answer").fetchSemanticsNode().boundsInRoot.top
        val attachmentTop = composeRule.onNodeWithContentDescription("notes.txt").fetchSemanticsNode().boundsInRoot.top
        val detailsTop = composeRule.onNodeWithText("Details").fetchSemanticsNode().boundsInRoot.top
        val headerTop = composeRule.onNodeWithText("Reply indicator").fetchSemanticsNode().boundsInRoot.top
        val thinkingTop = composeRule.onNodeWithText("Hide thinking").fetchSemanticsNode().boundsInRoot.top
        val toolTop = composeRule.onNodeWithContentDescription("Expand tool trace").fetchSemanticsNode().boundsInRoot.top
        val actionsTop = composeRule.onNodeWithContentDescription("Copy Text").fetchSemanticsNode().boundsInRoot.top
        val footerTop = composeRule.onNodeWithText("Reply details and cost").fetchSemanticsNode().boundsInRoot.top
        assertTrue(answerTop < attachmentTop)
        assertTrue(attachmentTop < detailsTop)
        assertTrue(detailsTop < headerTop)
        assertTrue(headerTop < thinkingTop)
        assertTrue(thinkingTop < toolTop)
        assertTrue(toolTop < actionsTop)
        assertTrue(actionsTop < footerTop)
        composeRule.onNodeWithText("Thought process", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("Expand tool trace").performClick()
        composeRule.onNodeWithText("Arguments:").assertExists()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onAllNodesWithText("Answer").assertCountEquals(1)
        composeRule.onNodeWithContentDescription("notes.txt").assertExists()
        composeRule.onNodeWithText("Reply indicator").assertDoesNotExist()
        composeRule.onNodeWithText("Reply details and cost").assertDoesNotExist()
        composeRule.onNodeWithText("Thought process", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Arguments:").assertDoesNotExist()
    }

    @Test
    fun expandedLegacyDetailsKeepThinkingHiddenUntilRequested() {
        val thoughts = "Legacy reasoning " + "additional reasoning ".repeat(8)
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Legacy answer",
                    thoughts = thoughts,
                    toolEvents = listOf(toolEvent()),
                    canRetry = false,
                    isLoading = false,
                    contentIdentity = "legacy-message",
                    detailsExpandedByDefault = true,
                    detailsHeader = { Text("Reply indicator") },
                    detailsContent = { Text("Reply details and cost") }
                )
            }
        }

        composeRule.onNodeWithText("Legacy answer").assertExists()
        composeRule.onNodeWithText("Reply indicator").assertExists()
        composeRule.onNodeWithText("Reply details and cost").assertExists()
        composeRule.onNodeWithContentDescription("Expand tool trace").assertExists()
        composeRule.onNodeWithText("Legacy reasoning", substring = true, useUnmergedTree = true).assertDoesNotExist()
        val answerTop = composeRule.onNodeWithText("Legacy answer").fetchSemanticsNode().boundsInRoot.top
        val detailsTop = composeRule.onNodeWithText("Details").fetchSemanticsNode().boundsInRoot.top
        val headerTop = composeRule.onNodeWithText("Reply indicator").fetchSemanticsNode().boundsInRoot.top
        val thinkingTop = composeRule.onNodeWithText("View thinking process").fetchSemanticsNode().boundsInRoot.top
        val toolTop = composeRule.onNodeWithContentDescription("Expand tool trace").fetchSemanticsNode().boundsInRoot.top
        val footerTop = composeRule.onNodeWithText("Reply details and cost").fetchSemanticsNode().boundsInRoot.top
        assertTrue(answerTop < detailsTop)
        assertTrue(detailsTop < headerTop)
        assertTrue(headerTop < thinkingTop)
        assertTrue(thinkingTop < toolTop)
        assertTrue(toolTop < footerTop)
        composeRule.onNodeWithText("View thinking process").performClick()
        composeRule.onNodeWithText("Legacy reasoning", substring = true).assertExists()
        composeRule.onNodeWithText("Hide thinking").performClick()
        composeRule.onNodeWithText("Legacy reasoning", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun timelineThinkingStaysHiddenWhileStreamingUntilRequested() {
        assertStreamingThinkingBehavior(useTimeline = true)
    }

    @Test
    fun legacyThinkingStaysHiddenWhileStreamingUntilRequested() {
        assertStreamingThinkingBehavior(useTimeline = false)
    }

    private fun assertStreamingThinkingBehavior(useTimeline: Boolean) {
        var thoughts by mutableStateOf("Streamed reasoning")
        var answer by mutableStateOf("")
        var contentIdentity by mutableStateOf("first-run")
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = answer,
                    thoughts = thoughts,
                    timeline = if (useTimeline) {
                        listOf(AssistantTimelineItem(AssistantTimelineItemType.THINKING, content = thoughts))
                    } else {
                        emptyList()
                    },
                    canRetry = false,
                    isLoading = true,
                    contentIdentity = contentIdentity,
                    detailsIdentity = "stable-reply"
                )
            }
        }

        composeRule.onAllNodesWithText("●", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.onNodeWithText("View thinking process").assertDoesNotExist()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithText("View thinking process").assertExists()
        composeRule.onNodeWithText("Streamed reasoning", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onAllNodesWithText("●", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.runOnIdle { thoughts = "Streamed reasoning grows" }
        composeRule.onNodeWithText("Streamed reasoning", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("View thinking process").performClick()
        composeRule.onNodeWithText("Streamed reasoning grows").assertExists()
        composeRule.onAllNodesWithText("●", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()

        composeRule.runOnIdle { thoughts = "Streamed reasoning grows again" }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Streamed reasoning grows again").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Hide thinking").assertExists()

        composeRule.runOnIdle { contentIdentity = "second-run" }
        composeRule.onNodeWithText("View thinking process").assertExists()
        composeRule.onNodeWithText("Streamed reasoning", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onAllNodesWithText("●", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        composeRule.onNodeWithText("View thinking process").performClick()
        composeRule.onNodeWithText("Streamed reasoning grows again").assertExists()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithText("View thinking process").assertExists()
        composeRule.onNodeWithText("Streamed reasoning", substring = true, useUnmergedTree = true).assertDoesNotExist()

        composeRule.runOnIdle { answer = "Answer in progress" }
        composeRule.onNodeWithText("Answer in progress").assertExists()
        composeRule.onNodeWithText("Streamed reasoning", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onAllNodesWithText("●", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
        val answerTop = composeRule.onNodeWithText("Answer in progress").fetchSemanticsNode().boundsInRoot.top
        val detailsTop = composeRule.onNodeWithText("Details").fetchSemanticsNode().boundsInRoot.top
        val thinkingTop = composeRule.onNodeWithText("View thinking process").fetchSemanticsNode().boundsInRoot.top
        assertTrue(answerTop < detailsTop)
        assertTrue(detailsTop < thinkingTop)
    }

    @Test
    fun replyExpansionDefaultsAndOverridesAreIndependent() {
        var expandedByDefault by mutableStateOf(false)
        composeRule.setContent {
            GPTMobileTheme {
                Column {
                    OpponentChatBubble(
                        text = "First answer",
                        canRetry = true,
                        isLoading = false,
                        detailsIdentity = "first",
                        detailsExpandedByDefault = expandedByDefault,
                        revisionIndexLabel = "1 / 2",
                        detailsHeader = { Text("Reply indicator") }
                    ) {
                        Text("Reply details and cost")
                    }
                    OpponentChatBubble(
                        text = "Second answer",
                        canRetry = false,
                        isLoading = false,
                        detailsIdentity = "second",
                        detailsExpandedByDefault = expandedByDefault,
                        detailsHeader = { Text("Second reply details") }
                    )
                }
            }
        }

        composeRule.onNodeWithText("First answer").assertExists()
        composeRule.onNodeWithText("Second answer").assertExists()
        composeRule.onNodeWithText("Reply details and cost").assertDoesNotExist()
        composeRule.onNodeWithText("Reply indicator").assertDoesNotExist()
        composeRule.onNodeWithText("1 / 2").assertDoesNotExist()
        composeRule.onAllNodesWithText("Details")[0].performClick()
        composeRule.onNodeWithText("First answer").assertExists()
        composeRule.onNodeWithText("Reply details and cost").assertExists()
        composeRule.onNodeWithText("Reply indicator").assertExists()
        composeRule.onNodeWithText("1 / 2").assertExists()
        composeRule.onNodeWithText("Retry may run assigned tools again.").assertExists()
        composeRule.onNodeWithText("Second answer").assertExists()
        composeRule.onNodeWithText("Second reply details").assertDoesNotExist()

        composeRule.runOnIdle { expandedByDefault = true }
        composeRule.onNodeWithText("Second reply details").assertExists()
        composeRule.onAllNodesWithText("Details")[0].performClick()
        composeRule.onNodeWithText("First answer").assertExists()
        composeRule.onNodeWithText("Reply details and cost").assertDoesNotExist()
        composeRule.runOnIdle { expandedByDefault = false }
        composeRule.onNodeWithText("Second reply details").assertDoesNotExist()
        composeRule.runOnIdle { expandedByDefault = true }
        composeRule.onNodeWithText("First answer").assertExists()
        composeRule.onNodeWithText("Second answer").assertExists()
        composeRule.onNodeWithText("Reply details and cost").assertDoesNotExist()
        composeRule.onNodeWithText("Second reply details").assertExists()
    }

    @Test
    fun expandedStreamingReplyStaysOpenAsItsContentIdentityChanges() {
        var text by mutableStateOf("Part one")
        var contentIdentity by mutableStateOf("pending")
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = text,
                    canRetry = false,
                    isLoading = true,
                    detailsIdentity = "stable-reply",
                    contentIdentity = contentIdentity,
                    detailsHeader = { Text("Reply indicator") }
                )
            }
        }
        composeRule.onNodeWithText("Details").performClick()
        composeRule.runOnIdle {
            text = "Part one and two"
            contentIdentity = "persisted-run"
        }
        composeRule.onNodeWithText("Part one and two").assertExists()
        composeRule.onNodeWithText("Reply indicator").assertExists()
        composeRule.onAllNodesWithText("●").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Generating response").assertExists()
    }

    @Test
    fun replyDetailsShowReplyAndChatCacheStatistics() {
        composeRule.setContent {
            GPTMobileTheme {
                DeepSeekReplyDetails(
                    run = null,
                    identity = "reply",
                    replyCache = DeepSeekCacheSummary(1500, 2000),
                    chatCache = DeepSeekCacheSummary()
                )
            }
        }
        composeRule.onNodeWithText("Reply details").performClick()
        composeRule.onNodeWithText("DeepSeek cache — 75% (1,500 of 2,000 input tokens)").assertExists()
        composeRule.onNodeWithText("DeepSeek cache for chat — No data").assertExists()
    }

    @Test
    fun missingToolReferenceIsVisibleInDetails() {
        composeRule.setContent {
            GPTMobileTheme {
                OpponentChatBubble(
                    text = "Answer",
                    timeline = listOf(
                        AssistantTimelineItem(AssistantTimelineItemType.TEXT, content = "Answer"),
                        AssistantTimelineItem(AssistantTimelineItemType.TOOL, toolSequence = 9)
                    ),
                    canRetry = false,
                    isLoading = false,
                    contentIdentity = "message-2"
                )
            }
        }

        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithText("Details unavailable").assertExists()
    }

    @Test
    fun truncatedToolValueCanOpenItsFullOriginalText() {
        val fullValue = "a".repeat(1025)
        var selected = ""
        composeRule.setContent {
            GPTMobileTheme {
                ToolTraceBlock(
                    events = listOf(toolEvent().copy(arguments = fullValue, result = null)),
                    onViewFull = { selected = it }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Expand tool trace").performClick()
        composeRule.onNodeWithText("View full").performClick()

        assertEquals(fullValue, selected)
    }

    @Test
    fun composerKeepsAttachAndSendInOneSurface() {
        composeRule.setContent {
            GPTMobileTheme {
                ChatInputBox(inputState = rememberTextFieldState("Hello"))
            }
        }

        composeRule.onNodeWithContentDescription("Attach File").assertExists()
        composeRule.onNodeWithContentDescription("Send").assertExists()
    }

    @Test
    fun runningComposerReplacesSendWithStop() {
        composeRule.setContent {
            GPTMobileTheme {
                ChatInputBox(isRunning = true)
            }
        }

        composeRule.onNodeWithContentDescription("Attach File").assertExists()
        composeRule.onNodeWithContentDescription("Cancel active runs").assertExists()
        composeRule.onNodeWithContentDescription("Send").assertDoesNotExist()
    }

    private fun toolEvent(status: String = ToolEventStatus.COMPLETED) = ToolEvent(
        eventId = "event-0",
        runId = "run-0",
        sequence = 0,
        callId = "call-0",
        connectionUidSnapshot = "web",
        connectionNameSnapshot = "Web",
        toolName = "search",
        modelToolName = "web_search",
        arguments = "{}",
        result = "result",
        resultType = null,
        status = status,
        isError = false,
        startedAt = 1L,
        completedAt = if (status == ToolEventStatus.COMPLETED) 2L else null,
        error = null
    )
}
