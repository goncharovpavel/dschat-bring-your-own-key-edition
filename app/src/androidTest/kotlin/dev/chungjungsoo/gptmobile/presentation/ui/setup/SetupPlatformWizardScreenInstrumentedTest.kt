package dev.chungjungsoo.gptmobile.presentation.ui.setup

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.test.core.app.ApplicationProvider
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.model.ClientType
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import org.junit.Rule
import org.junit.Test

class SetupPlatformWizardScreenInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun deepSeekApiKeyStepShowsTheStorageDisclosure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val disclosure = AnnotatedString.fromHtml(context.getString(R.string.deepseek_key_storage_privacy)).text

        composeRule.setContent {
            GPTMobileTheme {
                ApiKeyStep(
                    clientType = ClientType.CUSTOM,
                    isDeepSeekPreset = true,
                    apiKey = "",
                    onApiKeyChange = {},
                    enabled = true
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.deepseek_api_key)).assertIsDisplayed()
        composeRule.onNodeWithText(disclosure, useUnmergedTree = true).assertExists()
    }

    @Test
    fun connectionResultDisplaysSuccessAndFailure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val didRespond = mutableStateOf(true)
        val showFlashDefaults = mutableStateOf(true)
        val flashDefaults = context.getString(
            R.string.deepseek_connection_flash_defaults,
            context.getString(R.string.deepseek_model_flash)
        )
        composeRule.setContent {
            GPTMobileTheme {
                DeepSeekConnectionResultStep(
                    didRespond = didRespond.value,
                    showFlashDefaults = showFlashDefaults.value
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.deepseek_connection_ok)).assertIsDisplayed()
        composeRule.onNodeWithText(flashDefaults).assertIsDisplayed()
        composeRule.runOnIdle { didRespond.value = false }
        composeRule.onNodeWithText(context.getString(R.string.deepseek_connection_no_response)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.deepseek_connection_ok)).assertDoesNotExist()
        composeRule.onNodeWithText(flashDefaults).assertDoesNotExist()
        composeRule.runOnIdle {
            didRespond.value = true
            showFlashDefaults.value = false
        }
        composeRule.onNodeWithText(context.getString(R.string.deepseek_connection_ok)).assertIsDisplayed()
        composeRule.onNodeWithText(flashDefaults).assertDoesNotExist()
    }
}
