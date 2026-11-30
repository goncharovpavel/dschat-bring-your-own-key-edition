package dev.chungjungsoo.gptmobile.presentation.ui.setting

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import dev.chungjungsoo.gptmobile.R
import dev.chungjungsoo.gptmobile.presentation.common.RadioItem
import dev.chungjungsoo.gptmobile.presentation.common.SettingItem
import java.util.Locale

private enum class InterfaceLanguage(val tag: String, @param:StringRes val label: Int) {
    SYSTEM("", R.string.app_language_system),
    ENGLISH("en-US", R.string.app_language_english),
    RUSSIAN("ru", R.string.app_language_russian)
}

@Composable
internal fun InterfaceLanguageSetting() {
    val configuration = LocalConfiguration.current
    var selectedLocales by remember(configuration) { mutableStateOf(AppCompatDelegate.getApplicationLocales()) }
    var showLanguages by rememberSaveable { mutableStateOf(false) }
    val selectedLocale = selectedLocales[0]
    val selectedLanguage = InterfaceLanguage.entries.firstOrNull {
        Locale.forLanguageTag(it.tag).language == selectedLocale?.language.orEmpty()
    }

    val expansion = stringResource(if (showLanguages) R.string.collapse else R.string.expand)
    SettingItem(
        modifier = Modifier.semantics { stateDescription = expansion },
        title = stringResource(R.string.app_language),
        description = selectedLanguage?.let { stringResource(it.label) }
            ?: selectedLocale?.getDisplayName(selectedLocale),
        onItemClick = { showLanguages = !showLanguages },
        showTrailingIcon = true,
        showLeadingIcon = false
    )

    if (showLanguages) {
        Column(Modifier.padding(horizontal = 16.dp).selectableGroup()) {
            InterfaceLanguage.entries.forEach { language ->
                RadioItem(
                    title = stringResource(language.label),
                    description = null,
                    value = language.tag,
                    selected = language == selectedLanguage,
                    onSelected = { tag ->
                        showLanguages = false
                        selectedLocales = LocaleListCompat.forLanguageTags(tag)
                        AppCompatDelegate.setApplicationLocales(selectedLocales)
                    }
                )
            }
        }
    }
}
