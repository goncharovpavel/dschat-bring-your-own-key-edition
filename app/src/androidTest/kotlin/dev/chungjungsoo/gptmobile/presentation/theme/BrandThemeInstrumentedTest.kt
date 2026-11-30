package dev.chungjungsoo.gptmobile.presentation.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import dev.chungjungsoo.gptmobile.data.model.DynamicTheme
import dev.chungjungsoo.gptmobile.data.model.ThemeMode
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BrandThemeInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun controlsAndSelectionsStayBlueInLightDarkAndDynamicThemes() {
        val modes = listOf(
            Mode("light", ThemeMode.LIGHT, DynamicTheme.OFF),
            Mode("dark", ThemeMode.DARK, DynamicTheme.OFF),
            Mode("dynamic-light", ThemeMode.LIGHT, DynamicTheme.ON),
            Mode("dynamic-dark", ThemeMode.DARK, DynamicTheme.ON)
        )
        val observed = mutableMapOf<String, Snapshot>()
        val dynamicSurfaces = mutableMapOf<ThemeMode, Pair<Color, Color>>()
        composeRule.setContent {
            val context = LocalContext.current
            val systemLight = dynamicLightColorScheme(context)
            val systemDark = dynamicDarkColorScheme(context)
            SideEffect {
                dynamicSurfaces[ThemeMode.LIGHT] = systemLight.background to systemLight.surface
                dynamicSurfaces[ThemeMode.DARK] = systemDark.background to systemDark.surface
            }
            Column(modifier = Modifier.statusBarsPadding()) {
                modes.forEach { mode ->
                    GPTMobileTheme(dynamicTheme = mode.dynamicTheme, themeMode = mode.themeMode) {
                        val scheme = MaterialTheme.colorScheme
                        val selection = LocalTextSelectionColors.current.backgroundColor
                        SideEffect { observed[mode.name] = Snapshot(scheme, selection) }
                        Surface(color = scheme.background) {
                            Row {
                                Button(onClick = {}, modifier = Modifier.testTag("${mode.name}-button")) { Text("Button") }
                                Switch(checked = true, onCheckedChange = {}, modifier = Modifier.testTag("${mode.name}-switch"))
                            }
                        }
                    }
                }
            }
        }

        composeRule.runOnIdle {
            for (mode in modes) {
                val snapshot = checkNotNull(observed[mode.name])
                assertBlue("${mode.name} selection", snapshot.selection)
                assertTrue(snapshot.selection.alpha > 0f)
                val scheme = snapshot.scheme
                listOf(scheme.primary, scheme.primaryContainer, scheme.secondary, scheme.secondaryContainer).forEach {
                    assertBlue("${mode.name} accent", it)
                }
                listOf(
                    scheme.primary to scheme.onPrimary,
                    scheme.primaryContainer to scheme.onPrimaryContainer,
                    scheme.secondary to scheme.onSecondary,
                    scheme.secondaryContainer to scheme.onSecondaryContainer
                ).forEach { (background, foreground) ->
                    val light = maxOf(background.luminance(), foreground.luminance())
                    val dark = minOf(background.luminance(), foreground.luminance())
                    assertTrue("${mode.name} contrast", (light + 0.05f) / (dark + 0.05f) >= 4.5f)
                }
                if (mode.dynamicTheme == DynamicTheme.ON) {
                    assertEquals(dynamicSurfaces[mode.themeMode], scheme.background to scheme.surface)
                }
            }
        }
        for (mode in modes) {
            val primary = checkNotNull(observed[mode.name]).scheme.primary
            val button = composeRule.onNodeWithTag("${mode.name}-button").captureToImage().toPixelMap()
            assertContainsColor("${mode.name} button", primary, button)
            val switch = composeRule.onNodeWithTag("${mode.name}-switch").captureToImage().toPixelMap()
            assertContainsColor("${mode.name} checked switch", primary, switch)
        }
    }

    private fun assertBlue(label: String, color: Color) {
        assertTrue("$label: $color", color.blue > color.red && color.blue > color.green)
    }

    private fun assertContainsColor(label: String, expected: Color, pixels: PixelMap) {
        var matching = 0
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                val actual = pixels[x, y]
                val difference = maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))
                if (difference < 0.03f) matching++
            }
        }
        val total = pixels.width * pixels.height
        assertTrue("$label: $matching of $total pixels match $expected", matching >= total / 6)
    }

    private data class Mode(val name: String, val themeMode: ThemeMode, val dynamicTheme: DynamicTheme)

    private data class Snapshot(val scheme: ColorScheme, val selection: Color)
}
