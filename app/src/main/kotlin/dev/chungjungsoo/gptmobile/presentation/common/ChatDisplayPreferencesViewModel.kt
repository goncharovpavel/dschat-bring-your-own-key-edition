package dev.chungjungsoo.gptmobile.presentation.common

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.chungjungsoo.gptmobile.data.repository.ChatDisplayPreferences
import javax.inject.Inject

@HiltViewModel
class ChatDisplayPreferencesViewModel @Inject constructor(
    private val preferences: ChatDisplayPreferences
) : ViewModel() {
    val expandRepliesByDefault = preferences.expandRepliesByDefault

    fun setExpandRepliesByDefault(enabled: Boolean) = preferences.setExpandRepliesByDefault(enabled)
}
