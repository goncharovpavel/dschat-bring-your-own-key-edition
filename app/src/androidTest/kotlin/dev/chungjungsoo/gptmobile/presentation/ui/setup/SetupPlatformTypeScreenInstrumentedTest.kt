package dev.chungjungsoo.gptmobile.presentation.ui.setup

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.model.ClientType
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SetupPlatformTypeScreenInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun deepSeekIsTheOnlyOptionAndChangesToConnectedAfterSaving() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val platforms = mutableStateOf(listOf(platform("https://api.deepseek.com.example.org")))
        val isLoading = mutableStateOf(true)
        var selectedDeepSeek = 0

        composeRule.setContent {
            GPTMobileTheme {
                PlatformTypeContent(
                    platforms = platforms.value,
                    isLoading = isLoading.value,
                    selectedClientType = null,
                    isDeepSeekPreset = false,
                    onSelectDeepSeek = { selectedDeepSeek++ },
                    onSelectPlatformType = {},
                    onBackAction = {}
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.deepseek)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.setup_other_providers_unsupported)).assertIsDisplayed()
        composeRule.runOnIdle { isLoading.value = false }

        composeRule.onNodeWithText(context.getString(R.string.deepseek))
            .assertIsDisplayed()
            .assertHasClickAction()
            .performClick()
        composeRule.runOnIdle { assertEquals(1, selectedDeepSeek) }
        composeRule.onNodeWithText(context.getString(R.string.setup_other_providers_unsupported)).assertIsDisplayed()
        assertOtherProvidersAreHidden(context)

        composeRule.runOnIdle {
            platforms.value = platforms.value + platform(ModelConstants.DEEPSEEK_API_URL)
        }

        composeRule.onNodeWithText(context.getString(R.string.setup_deepseek_connected))
            .assertIsDisplayed()
            .assertHasNoClickAction()
        composeRule.onNodeWithText(context.getString(R.string.deepseek_description)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.setup_other_providers_unsupported)).assertIsDisplayed()
        assertOtherProvidersAreHidden(context)
    }

    private fun assertOtherProvidersAreHidden(context: Context) {
        val providerNames = listOf(
            R.string.openai,
            R.string.anthropic,
            R.string.google,
            R.string.groq,
            R.string.ollama,
            R.string.openrouter,
            R.string.custom_provider,
            R.string.litert_lm
        ).map { context.getString(it) }

        repeat(5) {
            providerNames.forEach { name -> composeRule.onNodeWithText(name).assertDoesNotExist() }
            composeRule.onNodeWithTag("setup-platform-types").performTouchInput { swipeUp() }
        }
    }

    private fun platform(apiUrl: String) = PlatformV2(
        name = "Existing provider",
        compatibleType = ClientType.CUSTOM,
        enabled = true,
        apiUrl = apiUrl,
        model = "model"
    )
}
