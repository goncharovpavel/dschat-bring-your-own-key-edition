package dev.chungjungsoo.gptmobile.presentation.ui.chat

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatContextDialogInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun englishCopyWrapsAndValidationUsesDisplayedBounds() {
        val copy = "Each request includes the most recent messages that fit in the context window. " +
            "The rest stay in the chat.\n\n" +
            "Enter between 4,097 and 1,000,000 tokens. Leave blank to use the maximum context window."
        var savedTokens: Int? = -1
        setDialog(Locale.ENGLISH, min = 4_097, max = 1_000_000) { savedTokens = it }

        assertCopyIsFullyLaidOut(copy)
        val field = composeRule.onNode(hasSetTextAction())
        val save = composeRule.onNodeWithText("Save")
        save.assertIsEnabled()

        field.performTextReplacement("4096")
        save.assertIsNotEnabled()
        field.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        composeRule.onNodeWithText(copy, useUnmergedTree = true).assertExists()

        field.performTextReplacement("4097")
        save.assertIsEnabled()
        field.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
        field.performTextReplacement("1000000")
        save.assertIsEnabled()
        field.performTextReplacement("1000001")
        save.assertIsNotEnabled()
        field.performTextReplacement("not a number")
        save.assertIsNotEnabled()
        field.performTextReplacement("")
        save.assertIsEnabled().performClick()
        composeRule.runOnIdle { assertEquals(null, savedTokens) }
    }

    @Test
    fun russianCopyUsesLocalizedGroupingAndWraps() {
        val copy = "В каждый запрос входят последние сообщения, которые помещаются в окно. " +
            "Остальные остаются в чате.\n\n" +
            "Введите от 4\u202f097 до 1\u202f000\u202f000 токенов. Пустое поле — максимальное окно."
        val locale = Locale.forLanguageTag("ru")
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
        val localizedResources = context.createConfigurationContext(configuration).resources
        assertEquals(copy, localizedResources.getString(R.string.deepseek_context_range, "4\u202f097", "1\u202f000\u202f000"))
        setDialog(locale, min = 4_097, max = 1_000_000)

        assertCopyIsFullyLaidOut(copy)
    }

    @Test
    fun displayedRangeFollowsSuppliedBounds() {
        setDialog(Locale.ENGLISH, min = 5_123, max = 987_654)

        composeRule.onNodeWithText(
            "Enter between 5,123 and 987,654 tokens.",
            substring = true,
            useUnmergedTree = true
        ).assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("5122")
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("5123")
        composeRule.onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun nonDeepSeekContextKeepsExistingHelperText() {
        val configuration = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val localizedContext = context.createConfigurationContext(configuration)
        composeRule.setContent {
            CompositionLocalProvider(LocalConfiguration provides configuration, LocalContext provides localizedContext) {
                GPTMobileTheme {
                    ChatContextDialog(
                        platformName = "Local",
                        model = "Model",
                        contextWindowTokens = 100_001,
                        detectedContextWindowTokens = 100_000,
                        resumableReplies = false,
                        supportsResumableReplies = false,
                        canCompact = false,
                        maxContextWindowTokens = 100_000,
                        onConfirm = { _, _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText(localizedContext.getString(R.string.chat_context_local_max, 100_000)).assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("500")
        composeRule.onNodeWithText(localizedContext.getString(R.string.chat_context_window_detected)).assertExists()
    }

    private fun setDialog(locale: Locale, min: Int, max: Int, onConfirm: (Int?) -> Unit = {}) {
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
        val localizedContext = context.createConfigurationContext(configuration)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalConfiguration provides configuration,
                LocalContext provides localizedContext,
                LocalDensity provides Density(density.density, fontScale = 1.5f)
            ) {
                GPTMobileTheme {
                    ChatContextDialog(
                        platformName = "DeepSeek",
                        model = "Flash",
                        contextWindowTokens = null,
                        detectedContextWindowTokens = max,
                        resumableReplies = false,
                        supportsResumableReplies = false,
                        canCompact = false,
                        maxContextWindowTokens = max,
                        minContextWindowTokens = min,
                        onConfirm = { tokens, _, _ -> onConfirm(tokens) },
                        onDismiss = {}
                    )
                }
            }
        }
    }

    private fun assertCopyIsFullyLaidOut(copy: String) {
        val actualTexts = composeRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.Text] }
            .map { it.text }
        val paragraphs = actualTexts.filter { "\n\n" in it }
        assertTrue("Expected: $copy\nActual paragraphs: $paragraphs", copy in actualTexts)
        val node = composeRule.onNodeWithText(copy, useUnmergedTree = true)
        node.performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        val getLayout = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
        composeRule.runOnIdle {
            assertTrue(getLayout?.invoke(layouts) == true)
            assertTrue(layouts.isNotEmpty())
            assertTrue(layouts.single().lineCount > 3)
            assertFalse(layouts.single().hasVisualOverflow)
        }
    }
}
