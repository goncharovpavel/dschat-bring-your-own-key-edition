package dev.chungjungsoo.gptmobile.presentation.ui.chat

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.chungjungsoo.gptmobile.data.billing.DeepSeekCostSummary
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRun
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunStatus
import dev.chungjungsoo.gptmobile.data.database.entity.AgentRunTerminalError
import dev.chungjungsoo.gptmobile.data.database.entity.AssistantTimelineItem
import dev.chungjungsoo.gptmobile.data.database.entity.AssistantTimelineItemType
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DeepSeekOutputLimitPresentationInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun localizedLimitMessagesDistinguishEmptyAndPartialAnswers() {
        val error = AgentRunTerminalError.DEEPSEEK_OUTPUT_LIMIT
        composeRule.setContent {
            Column {
                WithLanguage("en") {
                    Text(localizedAssistantFailureContent("Error: $error"))
                    Text(localizedAssistantFailureContent("Partial answer\n\n[Response stopped: $error]"))
                    Text(localizedAssistantFailureContent("Error: ${AgentRunTerminalError.DEEPSEEK_CONTENT_FILTER}"))
                    Text(localizedAssistantFailureContent("Partial\n\n[Response stopped: Provider unavailable.]"))
                }
                WithLanguage("ru") {
                    Text(localizedAssistantFailureContent("Error: $error"))
                    Text(localizedAssistantFailureContent("Частичный ответ\n\n[Response stopped: $error]"))
                }
            }
        }

        composeRule.onNodeWithText("The model reached its output limit before starting the answer").assertExists()
        composeRule.onNodeWithText("Partial answer\n\n[Response incomplete: output limit reached.]").assertExists()
        composeRule.onNodeWithText("Error: The response was blocked by the provider.").assertExists()
        composeRule.onNodeWithText("Partial\n\n[Response stopped: Provider unavailable.]").assertExists()
        composeRule.onNodeWithText("Модель достигла лимита до начала ответа").assertExists()
        composeRule.onNodeWithText("Частичный ответ\n\n[Ответ неполный: достигнут лимит генерации.]").assertExists()
    }

    @Test
    fun limitRepliesKeepThinkingCostAndExplicitRetryAvailable() {
        var partial by mutableStateOf(false)
        var retries = 0
        val error = AgentRunTerminalError.DEEPSEEK_OUTPUT_LIMIT
        val run = AgentRun(
            runId = "run-1",
            chatId = 1,
            userMessageId = 1,
            assistantMessageId = 2,
            profileUid = "deepseek",
            providerSnapshot = "CUSTOM",
            modelSnapshot = "deepseek-flash",
            status = AgentRunStatus.FAILED,
            terminalError = error
        )

        composeRule.setContent {
            WithLanguage("en") {
                GPTMobileTheme {
                    val content = if (partial) "Partial answer\n\n[Response stopped: $error]" else "Error: $error"
                    OpponentChatBubble(
                        text = localizedAssistantFailureContent(content),
                        thoughts = "Reasoning",
                        timeline = listOf(AssistantTimelineItem(AssistantTimelineItemType.THINKING, content = "Reasoning")),
                        agentRun = run,
                        canRetry = true,
                        isLoading = false,
                        isError = !partial,
                        contentIdentity = "limit",
                        onRetryClick = { retries++ },
                        detailsContent = { ReplyCost(DeepSeekCostSummary(120_000L, 1, 0)) }
                    )
                }
            }
        }

        composeRule.onNodeWithText("The model reached its output limit before starting the answer").assertExists()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithText("Reply cost estimate", substring = true).assertExists()
        composeRule.onNodeWithText("View thinking process").performClick()
        composeRule.onNodeWithText("Reasoning").assertExists()
        composeRule.runOnIdle { assertEquals(0, retries) }
        composeRule.onNodeWithContentDescription("Retry").performClick()
        composeRule.runOnIdle {
            assertEquals(1, retries)
            partial = true
        }
        composeRule.onNodeWithText("Partial answer", substring = true).assertExists()
        composeRule.onNodeWithText("Response incomplete: output limit reached.", substring = true).assertExists()
        composeRule.onNodeWithText("Reasoning").assertExists()
        composeRule.onNodeWithText("Reply cost estimate", substring = true).assertExists()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun incompleteNoticeStaysVisibleOutsideAnUnclosedCodeFence() {
        val error = AgentRunTerminalError.DEEPSEEK_OUTPUT_LIMIT
        val run = AgentRun(
            runId = "run-1",
            chatId = 1,
            userMessageId = 1,
            assistantMessageId = 2,
            profileUid = "deepseek",
            providerSnapshot = "CUSTOM",
            modelSnapshot = "deepseek-flash",
            status = AgentRunStatus.FAILED,
            terminalError = error
        )
        composeRule.setContent {
            WithLanguage("en") {
                GPTMobileTheme {
                    OpponentChatBubble(
                        text = localizedAssistantFailureContent("```kotlin\nval answer = 1\n\n[Response stopped: $error]"),
                        agentRun = run,
                        canRetry = true,
                        isLoading = false
                    )
                }
            }
        }

        composeRule.onNodeWithText("[Response incomplete: output limit reached.]").assertExists()
        composeRule.onNodeWithText("Details").assertExists()
    }

    @Composable
    private fun WithLanguage(language: String, content: @Composable () -> Unit) {
        val context = LocalContext.current
        val configuration = LocalConfiguration.current
        val localizedConfiguration = remember(configuration, language) {
            Configuration(configuration).apply { setLocale(Locale.forLanguageTag(language)) }
        }
        val localized = remember(context, localizedConfiguration) {
            context.createConfigurationContext(localizedConfiguration)
        }
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalConfiguration provides localizedConfiguration,
            content = content
        )
    }
}
