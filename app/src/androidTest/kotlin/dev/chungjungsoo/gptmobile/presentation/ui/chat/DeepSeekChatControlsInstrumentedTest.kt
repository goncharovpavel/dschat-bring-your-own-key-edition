package dev.chungjungsoo.gptmobile.presentation.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DeepSeekChatControlsInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun disabledToolsDisappearAndTheExistingDraftRemainsRemovable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var attachmentAllowed by mutableStateOf(true)
        var searchAllowed by mutableStateOf(true)
        var searchSelected by mutableStateOf(false)
        var removedPath: String? = null
        val draft = ChatAttachmentDraft("/missing/example.png", status = ChatAttachmentDraft.Status.Ready)

        composeRule.setContent {
            GPTMobileTheme {
                ChatInputBox(
                    selectedAttachments = listOf(draft),
                    attachmentsEnabled = attachmentAllowed,
                    showWebSearch = searchAllowed,
                    webSearchSelected = searchSelected,
                    onToggleWebSearch = { searchSelected = !searchSelected },
                    onFileRemoved = { removedPath = it }
                )
            }
        }

        val attachmentLabel = context.getString(R.string.attach_file)
        val searchLabel = context.getString(R.string.flash_web_search)
        composeRule.onNodeWithContentDescription(attachmentLabel).assertExists()
        composeRule.onNodeWithContentDescription(searchLabel).performClick().assertIsOn()
        composeRule.runOnIdle {
            attachmentAllowed = false
            searchAllowed = false
        }
        composeRule.onNodeWithContentDescription(attachmentLabel).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(searchLabel).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(context.getString(R.string.remove)).performClick()
        composeRule.runOnIdle {
            assertEquals(draft.sourceFilePath, removedPath)
            attachmentAllowed = true
            searchAllowed = true
        }
        composeRule.onNodeWithContentDescription(attachmentLabel).assertExists()
        composeRule.onNodeWithContentDescription(searchLabel).assertIsOn()
    }
}
