package com.venue.companion

import androidx.compose.ui.graphics.Color
import com.venue.companion.ui.background.resolveBackgroundPalette
import com.venue.companion.ui.design.contrastRatio
import com.venue.companion.ui.design.readableOn
import com.venue.companion.ui.theme.PRESET_COLORS
import com.venue.companion.ui.theme.ThemeColorGenerator
import com.venue.companion.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSystemTest {

    @Test
    fun testEightPresetColorsAvailable() {
        assertEquals(8, PRESET_COLORS.size)
        val names = PRESET_COLORS.map { it.name }
        assertTrue(names.contains("One UI 蓝"))
        assertTrue(names.contains("翡翠绿"))
        assertTrue(names.contains("薰衣草紫"))
        assertTrue(names.contains("珊瑚粉"))
        assertTrue(names.contains("琥珀橙"))
        assertTrue(names.contains("青绿色"))
        assertTrue(names.contains("石墨灰"))
        assertTrue(names.contains("绯红色"))

        PRESET_COLORS.forEach { preset ->
            assertTrue(preset.hex.startsWith("#"))
            assertEquals(7, preset.hex.length)
        }
    }

    @Test
    fun testAmoledPureBlackScheme() {
        val seed = Color(0xFF2189FF)
        val scheme = ThemeColorGenerator.createAmoledColorScheme(seed)
        assertEquals(Color(0xFF000000), scheme.background)
        assertEquals(Color(0xFF000000), scheme.surface)
        assertEquals(Color(0xFFFFFFFF), scheme.onBackground)
    }

    @Test
    fun testContrastRatioCalculation() {
        val whiteOnBlack = contrastRatio(Color.White, Color.Black)
        assertTrue(whiteOnBlack >= 20f)

        val blackOnWhite = contrastRatio(Color.Black, Color.White)
        assertEquals(whiteOnBlack, blackOnWhite, 0.01f)

        val readableOnBlack = readableOn(Color.Black)
        assertEquals(Color.White, readableOnBlack)

        val readableOnWhite = readableOn(Color.White)
        assertEquals(Color.Black, readableOnWhite)
    }

    @Test
    fun testBackgroundPaletteResolution() {
        val seed = Color(0xFF2189FF)
        val lightScheme = ThemeColorGenerator.createLightColorScheme(seed)
        val lightPalette = resolveBackgroundPalette(ThemeMode.LIGHT, lightScheme, false)
        assertTrue(lightPalette.backgroundColor != Color.Black)

        val amoledScheme = ThemeColorGenerator.createAmoledColorScheme(seed)
        val amoledPalette = resolveBackgroundPalette(ThemeMode.AMOLED, amoledScheme, false)
        assertEquals(Color.Black, amoledPalette.backgroundColor)
    }
}