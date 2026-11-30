package dev.chungjungsoo.gptmobile.presentation.ui.setting

import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.presentation.theme.GPTMobileTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AboutScreenInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun englishIdentityCopyAndLinks() {
        checkAboutScreen(
            locale = Locale.ENGLISH,
            versionLabel = "Version",
            copyPrompt = "Tap to copy",
            licenseLabel = "License",
            sourceLabel = "Source code",
            originalLabel = "Based on GPT Mobile",
            issueLabel = "Bug Report",
            feedbackLabel = "Feedback",
            feedbackDescription = "Write to the developer"
        )
    }

    @Test
    fun russianIdentityCopyAndLinks() {
        checkAboutScreen(
            locale = Locale.forLanguageTag("ru"),
            versionLabel = "Версия",
            copyPrompt = "Нажмите, чтобы скопировать",
            licenseLabel = "Лицензия",
            sourceLabel = "Исходный код",
            originalLabel = "На основе GPT Mobile",
            issueLabel = "Сообщение об ошибке",
            feedbackLabel = "Обратная связь",
            feedbackDescription = "Написать разработчику"
        )
    }

    private fun checkAboutScreen(
        locale: Locale,
        versionLabel: String,
        copyPrompt: String,
        licenseLabel: String,
        sourceLabel: String,
        originalLabel: String,
        issueLabel: String,
        feedbackLabel: String,
        feedbackDescription: String
    ) {
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
        val localizedContext = context.createConfigurationContext(configuration)
        val openedUris = mutableListOf<String>()
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                openedUris.add(uri)
            }
        }
        var openedLicense = false
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val previousClip = clipboard.primaryClip
        val installedVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        assertTrue(!installedVersion.isNullOrBlank())

        try {
            clipboard.setPrimaryClip(ClipData.newPlainText("test", "not the version"))
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalConfiguration provides configuration,
                    LocalContext provides localizedContext,
                    LocalUriHandler provides uriHandler
                ) {
                    GPTMobileTheme {
                        AboutScreen(onNavigationClick = {}, onNavigationToLicense = { openedLicense = true })
                    }
                }
            }

            composeRule.onNodeWithText("Simple BYOK Chat").assertExists()
            composeRule.onNodeWithText("DeepSeek Edition").assertExists()
            composeRule.onNodeWithText("$installedVersion · $copyPrompt").assertExists()
            composeRule.onNodeWithText(versionLabel).performClick()
            composeRule.runOnIdle {
                assertEquals(installedVersion, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
            }

            composeRule.onNodeWithText("F-Droid").assertDoesNotExist()
            composeRule.onNodeWithText("Play Store").assertDoesNotExist()
            composeRule.onNodeWithText(feedbackDescription).assertExists()

            composeRule.onNodeWithText(licenseLabel).performScrollTo().performClick()
            composeRule.runOnIdle { assertTrue(openedLicense) }
            listOf(sourceLabel, originalLabel, issueLabel, feedbackLabel).forEach { label ->
                composeRule.onNodeWithText(label).performScrollTo().performClick()
            }
            composeRule.runOnIdle {
                assertEquals(
                    listOf(
                        "https://github.com/goncharovpavel/simple-byok-chat",
                        "https://github.com/Taewan-P/gpt_mobile",
                        "https://github.com/goncharovpavel/simple-byok-chat/issues",
                        "https://t.me/pavel_goncharov"
                    ),
                    openedUris
                )
            }
        } finally {
            if (previousClip == null) {
                clipboard.clearPrimaryClip()
            } else {
                clipboard.setPrimaryClip(previousClip)
            }
        }
    }

    @Test
    fun licenseScreenShowsAppLicenseAndThirdPartyLibraries() {
        val licenseText = context.resources.openRawResource(R.raw.gpl_v3).bufferedReader().use { it.readText() }
        assertTrue(licenseText.contains("GNU GENERAL PUBLIC LICENSE"))
        assertTrue(licenseText.contains("Version 3, 29 June 2007"))

        composeRule.setContent {
            GPTMobileTheme { LicenseScreen(onNavigationClick = {}) }
        }

        composeRule.onNodeWithText(context.getString(R.string.about_third_party_licenses)).assertExists()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Activity").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(context.getString(R.string.about_gpl_title)).performClick()
        composeRule.onNodeWithText(licenseText).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.close)).performClick()
        composeRule.onNodeWithText(licenseText).assertDoesNotExist()
    }
}
