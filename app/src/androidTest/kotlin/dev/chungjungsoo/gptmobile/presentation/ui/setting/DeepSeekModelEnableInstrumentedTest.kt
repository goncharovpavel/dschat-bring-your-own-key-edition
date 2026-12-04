package dev.chungjungsoo.gptmobile.presentation.ui.setting

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.repository.DeepSeekModelSettingsStore
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class DeepSeekModelEnableInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("deepseek-model-enable-test", Context.MODE_PRIVATE)

    @After
    fun clearPreferences() {
        preferences.edit().clear().commit()
    }

    @Test
    fun lastEnabledModelIsLockedUntilAnotherModelIsEnabled() {
        preferences.edit().clear().commit()
        val store = DeepSeekModelSettingsStore(preferences)
        store.setEnabled(ModelConstants.DEEPSEEK_PRO_MODEL, false)
        val viewModel = DeepSeekModelSettingsViewModel(store)
        composeRule.setContent {
            GPTMobileTheme {
                DeepSeekModelSettingsScreen(
                    model = ModelConstants.DEEPSEEK_DEFAULT_MODEL,
                    platform = null,
                    onNavigationClick = {},
                    viewModel = viewModel
                )
            }
        }

        val label = context.getString(R.string.deepseek_model_toggle_description)
        composeRule.onNodeWithText(label).assertIsOn().assertIsNotEnabled()
        composeRule.runOnIdle { store.setEnabled(ModelConstants.DEEPSEEK_PRO_MODEL, true) }
        composeRule.onNodeWithText(label).assertIsEnabled().performClick().assertIsOff()
        composeRule.runOnIdle {
            assertFalse(DeepSeekModelSettingsStore(preferences).settings.value.flashEnabled)
        }
    }
}
