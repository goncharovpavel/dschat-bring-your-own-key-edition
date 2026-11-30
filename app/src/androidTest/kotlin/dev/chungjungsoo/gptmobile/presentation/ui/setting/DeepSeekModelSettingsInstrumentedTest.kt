package dev.chungjungsoo.gptmobile.presentation.ui.setting

import android.content.Context
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.model.ClientType
import dev.chungjungsoo.gptmobile.data.repository.DeepSeekModelSettingsStore
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DeepSeekModelSettingsInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("deepseek-model-settings-ui-test", Context.MODE_PRIVATE)
    private val platform = PlatformV2(
        name = "DeepSeek",
        compatibleType = ClientType.CUSTOM,
        apiUrl = ModelConstants.DEEPSEEK_API_URL,
        model = ModelConstants.DEEPSEEK_DEFAULT_MODEL,
        reasoning = true
    )

    @After
    fun clearPreferences() {
        preferences.edit().clear().commit()
    }

    @Test
    fun flashShowsBothToolsAndUpdatesTheSharedModelPreference() {
        preferences.edit().clear().commit()
        val store = DeepSeekModelSettingsStore(preferences)
        val viewModel = DeepSeekModelSettingsViewModel(store)
        composeRule.setContent {
            GPTMobileTheme {
                DeepSeekModelSettingsScreen(ModelConstants.DEEPSEEK_DEFAULT_MODEL, platform, {}, viewModel)
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.deepseek_model_web_search)).assertIsOff().performClick().assertIsOn()
        composeRule.onNodeWithText(context.getString(R.string.deepseek_model_attachments)).assertIsOn()
        composeRule.onNodeWithText(context.getString(R.string.extended_thinking_description)).assertDoesNotExist()
        composeRule.runOnIdle { assertTrue(store.settings.value.webSearch(ModelConstants.DEEPSEEK_DEFAULT_MODEL)) }
    }

    @Test
    fun proShowsUnsupportedSearchAndHidesAttachments() {
        preferences.edit().clear().commit()
        val viewModel = DeepSeekModelSettingsViewModel(DeepSeekModelSettingsStore(preferences))
        composeRule.setContent {
            GPTMobileTheme {
                DeepSeekModelSettingsScreen(ModelConstants.DEEPSEEK_PRO_MODEL, platform, {}, viewModel)
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.deepseek_model_web_search)).assertIsNotEnabled()
        composeRule.onNodeWithText(context.getString(R.string.deepseek_model_unsupported)).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.deepseek_model_attachments)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.extended_thinking_description)).assertDoesNotExist()
    }
}
