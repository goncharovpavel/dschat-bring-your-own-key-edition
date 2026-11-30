package dev.chungjungsoo.gptmobile.data.repository

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatDisplayPreferencesPersistenceInstrumentedTest {
    @Test
    fun defaultIsCollapsedAndPreferenceSurvivesNewStore() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("chat-display-settings-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val store = ChatDisplayPreferences(preferences)
            assertFalse(store.expandRepliesByDefault.value)
            store.setExpandRepliesByDefault(true)
            assertTrue(ChatDisplayPreferences(preferences).expandRepliesByDefault.value)
            store.setExpandRepliesByDefault(false)
            assertFalse(ChatDisplayPreferences(preferences).expandRepliesByDefault.value)
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
