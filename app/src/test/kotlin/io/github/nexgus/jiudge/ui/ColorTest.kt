package io.github.nexgus.jiudge.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorTest {
    @Test
    fun colorSchemesMatchUxTable31() {
        assertEquals(Color(0xFF326941), LightColors.primary)
        assertEquals(Color(0xFF99D4A2), DarkColors.primary)
        assertEquals(Color(0xFFFFDAD6), LightColors.errorContainer)
        assertEquals(Color(0xFF93000A), DarkColors.errorContainer)
        assertEquals(Color(0xFFEBEFE7), LightColors.surfaceContainer)
        assertEquals(Color(0xFF313631), DarkColors.surfaceContainerHighest)
        assertEquals(Color(0xFF99D4A2), LightColors.inversePrimary)
    }

    @Test
    fun extendedColorsMatchUxTable32() {
        assertEquals(Color(0xFFB90C55), LightExtendedColors.record)
        assertEquals(Color(0xFFFFB1C2), DarkExtendedColors.record)
        assertEquals(Color(0xFFFFDDB5), LightExtendedColors.warningContainer)
        assertEquals(Color(0xFF643F00), DarkExtendedColors.warningContainer)
    }
}
