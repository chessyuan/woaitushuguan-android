package com.venue.companion.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min

object ThemeColorGenerator {

    fun parseColor(hex: String, defaultColor: Color = Color(0xFF2189FF)): Color {
        val clean = hex.trim().removePrefix("#")
        return try {
            when (clean.length) {
                6, 8 -> Color(android.graphics.Color.parseColor("#$clean"))
                else -> defaultColor
            }
        } catch (_: Exception) {
            defaultColor
        }
    }

    data class Hsl(val h: Float, val s: Float, val l: Float)

    fun colorToHsl(color: Color): Hsl {
        val r = color.red
        val g = color.green
        val b = color.blue

        val max = max(r, max(g, b))
        val min = min(r, min(g, b))
        val delta = max - min

        var h = 0f
        var s = 0f
        val l = (max + min) / 2f

        if (delta != 0f) {
            s = if (l < 0.5f) delta / (max + min) else delta / (2f - max - min)
            h = when (max) {
                r -> ((g - b) / delta + (if (g < b) 6f else 0f)) * 60f
                g -> ((b - r) / delta + 2f) * 60f
                else -> ((r - g) / delta + 4f) * 60f
            }
        }
        return Hsl(h % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    fun hslToColor(h: Float, s: Float, l: Float, alpha: Float = 1f): Color {
        val normalizedH = (h % 360f + 360f) % 360f
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val x = c * (1f - kotlin.math.abs((normalizedH / 60f) % 2f - 1f))
        val m = l - c / 2f

        val (r1, g1, b1) = when ((normalizedH / 60f).toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    fun createLightColorScheme(seed: Color): ColorScheme {
        val hsl = colorToHsl(seed)
        val primary = hslToColor(hsl.h, hsl.s.coerceAtLeast(0.65f), 0.44f)
        val onPrimary = Color.White
        val primaryContainer = hslToColor(hsl.h, (hsl.s * 0.45f).coerceIn(0.2f, 0.45f), 0.90f)
        val onPrimaryContainer = hslToColor(hsl.h, hsl.s, 0.14f)

        val secHue = (hsl.h + 12f) % 360f
        val secondary = hslToColor(secHue, (hsl.s * 0.45f).coerceIn(0.2f, 0.5f), 0.45f)
        val onSecondary = Color.White
        val secondaryContainer = hslToColor(secHue, (hsl.s * 0.35f).coerceIn(0.15f, 0.35f), 0.91f)
        val onSecondaryContainer = hslToColor(secHue, hsl.s, 0.16f)

        val terHue = (hsl.h + 55f) % 360f
        val tertiary = hslToColor(terHue, (hsl.s * 0.55f).coerceIn(0.25f, 0.6f), 0.46f)
        val onTertiary = Color.White
        val tertiaryContainer = hslToColor(terHue, (hsl.s * 0.4f).coerceIn(0.15f, 0.4f), 0.90f)
        val onTertiaryContainer = hslToColor(terHue, hsl.s, 0.15f)

        return lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = Color(0xFFF7F9FB),
            onBackground = Color(0xFF191C1E),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF191C1E),
            surfaceVariant = Color(0xFFEDF1F7),
            onSurfaceVariant = Color(0xFF43474E),
            surfaceContainer = Color(0xFFF1F4F9),
            surfaceContainerHigh = Color(0xFFE9EDF3),
            surfaceContainerHighest = Color(0xFFE2E7EE),
            outline = Color(0xFFD4D8E0),
            outlineVariant = Color(0xFFE2E5EC)
        )
    }

    fun createDarkColorScheme(seed: Color): ColorScheme {
        val hsl = colorToHsl(seed)
        val primary = hslToColor(hsl.h, (hsl.s * 0.9f).coerceAtLeast(0.55f), 0.74f)
        val onPrimary = hslToColor(hsl.h, hsl.s, 0.16f)
        val primaryContainer = hslToColor(hsl.h, hsl.s, 0.30f)
        val onPrimaryContainer = hslToColor(hsl.h, (hsl.s * 0.6f).coerceIn(0.2f, 0.6f), 0.88f)

        val secHue = (hsl.h + 12f) % 360f
        val secondary = hslToColor(secHue, (hsl.s * 0.5f).coerceIn(0.2f, 0.5f), 0.73f)
        val onSecondary = hslToColor(secHue, hsl.s, 0.18f)
        val secondaryContainer = hslToColor(secHue, (hsl.s * 0.5f).coerceIn(0.2f, 0.4f), 0.32f)
        val onSecondaryContainer = hslToColor(secHue, hsl.s, 0.88f)

        val terHue = (hsl.h + 55f) % 360f
        val tertiary = hslToColor(terHue, (hsl.s * 0.6f).coerceIn(0.25f, 0.6f), 0.74f)
        val onTertiary = hslToColor(terHue, hsl.s, 0.18f)
        val tertiaryContainer = hslToColor(terHue, (hsl.s * 0.5f).coerceIn(0.2f, 0.45f), 0.32f)
        val onTertiaryContainer = hslToColor(terHue, hsl.s, 0.88f)

        return darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = Color(0xFF131418),
            onBackground = Color(0xFFE2E2E6),
            surface = Color(0xFF1C1E23),
            onSurface = Color(0xFFE2E2E6),
            surfaceVariant = Color(0xFF282A31),
            onSurfaceVariant = Color(0xFFC4C6D0),
            surfaceContainer = Color(0xFF202228),
            surfaceContainerHigh = Color(0xFF292B32),
            surfaceContainerHighest = Color(0xFF33353D),
            outline = Color(0xFF8D9099),
            outlineVariant = Color(0xFF43464F)
        )
    }

    fun createAmoledColorScheme(seed: Color): ColorScheme {
        val hsl = colorToHsl(seed)
        val primary = hslToColor(hsl.h, (hsl.s * 0.95f).coerceAtLeast(0.6f), 0.75f)
        val onPrimary = Color.Black
        val primaryContainer = hslToColor(hsl.h, (hsl.s * 0.8f).coerceAtLeast(0.4f), 0.22f)
        val onPrimaryContainer = hslToColor(hsl.h, (hsl.s * 0.5f).coerceIn(0.2f, 0.5f), 0.92f)

        val secHue = (hsl.h + 12f) % 360f
        val secondary = hslToColor(secHue, (hsl.s * 0.55f).coerceIn(0.2f, 0.55f), 0.74f)
        val onSecondary = Color.Black
        val secondaryContainer = hslToColor(secHue, (hsl.s * 0.6f).coerceIn(0.2f, 0.45f), 0.22f)
        val onSecondaryContainer = hslToColor(secHue, hsl.s, 0.90f)

        val terHue = (hsl.h + 55f) % 360f
        val tertiary = hslToColor(terHue, (hsl.s * 0.65f).coerceIn(0.25f, 0.65f), 0.75f)
        val onTertiary = Color.Black
        val tertiaryContainer = hslToColor(terHue, (hsl.s * 0.6f).coerceIn(0.2f, 0.5f), 0.22f)
        val onTertiaryContainer = hslToColor(terHue, hsl.s, 0.90f)

        return darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = Color(0xFF000000),
            onBackground = Color(0xFFFFFFFF),
            surface = Color(0xFF000000),
            onSurface = Color(0xFFEAEAEA),
            surfaceVariant = Color(0xFF141517),
            onSurfaceVariant = Color(0xFFC8CAD0),
            surfaceContainer = Color(0xFF101012),
            surfaceContainerHigh = Color(0xFF18191D),
            surfaceContainerHighest = Color(0xFF222328),
            outline = Color(0xFF383A40),
            outlineVariant = Color(0xFF24252A)
        )
    }
}