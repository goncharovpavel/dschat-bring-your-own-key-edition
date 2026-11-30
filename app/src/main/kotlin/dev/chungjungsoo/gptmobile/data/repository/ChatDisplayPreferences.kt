package dev.chungjungsoo.gptmobile.data.repository

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class ChatDisplayPreferences internal constructor(private val preferences: SharedPreferences) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        context.getSharedPreferences("chat_display_settings", Context.MODE_PRIVATE)
    )

    private val _expandRepliesByDefault = MutableStateFlow(preferences.getBoolean(EXPAND_REPLIES_KEY, false))
    val expandRepliesByDefault = _expandRepliesByDefault.asStateFlow()

    @Synchronized
    fun setExpandRepliesByDefault(enabled: Boolean) {
        preferences.edit().putBoolean(EXPAND_REPLIES_KEY, enabled).apply()
        _expandRepliesByDefault.value = enabled
    }

    private companion object {
        const val EXPAND_REPLIES_KEY = "expand_replies_by_default"
    }
}
