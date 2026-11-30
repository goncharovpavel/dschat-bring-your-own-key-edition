package dev.chungjungsoo.gptmobile.data.repository

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.chungjungsoo.gptmobile.data.ModelConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeepSeekModelSettingsPersistenceInstrumentedTest {
    @Test
    fun onboardingDefaultsPersistWithoutOverridingLaterChoices() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("deepseek-onboarding-defaults-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val flash = ModelConstants.DEEPSEEK_DEFAULT_MODEL
            val store = DeepSeekModelSettingsStore(preferences)
            assertFalse(store.settings.value.webSearchOnByDefault)
            store.initializeOnboardingDefaults()

            val restored = DeepSeekModelSettingsStore(preferences)
            assertTrue(restored.settings.value.webSearch(flash))
            assertTrue(restored.settings.value.webSearchOnByDefault)
            restored.setWebSearch(flash, false)

            val reopened = DeepSeekModelSettingsStore(preferences)
            assertFalse(reopened.initializeOnboardingDefaults().webSearch(flash))
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun choicesSurviveNewStoreAndKeepAtLeastOneModelEnabled() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("deepseek-model-settings-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val flash = ModelConstants.DEEPSEEK_DEFAULT_MODEL
            val pro = ModelConstants.DEEPSEEK_PRO_MODEL
            val store = DeepSeekModelSettingsStore(preferences)
            store.setWebSearch(flash, true)
            store.setAttachments(flash, false)
            store.setReasoning(flash, false)
            store.setReasoning(pro, true)
            store.setEnabled(flash, false)
            store.setEnabled(pro, false)
            store.setWebSearch(pro, true)
            store.setAttachments(pro, true)

            val restored = DeepSeekModelSettingsStore(preferences).settings.value
            assertEquals(listOf(pro), restored.enabledModels)
            assertTrue(restored.webSearch(flash))
            assertFalse(restored.attachments(flash))
            assertFalse(restored.webSearch(pro))
            assertFalse(restored.attachments(pro))
            assertFalse(restored.reasoning(flash, true))
            assertTrue(restored.reasoning(pro, false))
            assertEquals(restored, store.settings.value)
            assertFalse(restored.webSearchOnByDefault)
            assertEquals(restored, store.initializeOnboardingDefaults())
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
