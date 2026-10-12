package com.venue.companion.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton as MaterialTonalButton
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

fun contrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

fun readableOn(background: Color): Color {
    val white = contrastRatio(Color.White, background)
    val black = contrastRatio(Color.Black, background)
    return if (white >= black) Color.White else Color.Black
}

private fun readableEnabledText(background: Color, preferred: Color): Color =
    if (contrastRatio(preferred, background) >= 4.5f) preferred else readableOn(background)

fun accessibleColorScheme(scheme: ColorScheme): ColorScheme = scheme.copy(
    onPrimary = readableEnabledText(scheme.primary, scheme.onPrimary),
    onSecondary = readableEnabledText(scheme.secondary, scheme.onSecondary),
    onTertiary = readableEnabledText(scheme.tertiary, scheme.onTertiary),
    onPrimaryContainer = readableEnabledText(scheme.primaryContainer, scheme.onPrimaryContainer),
    onSecondaryContainer = readableEnabledText(scheme.secondaryContainer, scheme.onSecondaryContainer),
    onTertiaryContainer = readableEnabledText(scheme.tertiaryContainer, scheme.onTertiaryContainer),
    onError = readableEnabledText(scheme.error, scheme.onError),
    onErrorContainer = readableEnabledText(scheme.errorContainer, scheme.onErrorContainer)
)

@Composable
private fun buttonSurfaceColors(): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    val container = scheme.primary
    val disabledContainer = scheme.surfaceContainerHigh
    return ButtonDefaults.buttonColors(
        containerColor = container,
        contentColor = readableEnabledText(container, scheme.onPrimary),
        disabledContainerColor = disabledContainer,
        disabledContentColor = readableEnabledText(disabledContainer, scheme.onSurface)
            .copy(alpha = 0.78f)
    )
}

@Composable
private fun tonalSurfaceColors(): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    val container = scheme.primaryContainer
    val disabledContainer = scheme.surfaceContainerHigh
    return ButtonDefaults.filledTonalButtonColors(
        containerColor = container,
        contentColor = readableEnabledText(container, scheme.onPrimaryContainer),
        disabledContainerColor = disabledContainer,
        disabledContentColor = readableOn(disabledContainer).copy(alpha = 0.78f)
    )
}

@Composable
private fun secondarySurfaceColors(): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    val base = scheme.surfaceContainerHigh
    val c = readableOn(base)
    return ButtonDefaults.outlinedButtonColors(
        containerColor = base,
        contentColor = readableEnabledText(base, scheme.onSurface),
        disabledContainerColor = scheme.surfaceContainer,
        disabledContentColor = c.copy(alpha = 0.78f)
    )
}

@Composable
fun AccessibleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(15.dp),
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    MaterialButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors ?: buttonSurfaceColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun AccessibleOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(15.dp),
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    MaterialOutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors ?: secondarySurfaceColors(),
        elevation = elevation,
        border = border ?: BorderStroke(
            1.dp,
            if (enabled) scheme.onSurface.copy(alpha = 0.50f)
            else scheme.onSurface.copy(alpha = 0.26f)
        ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun AccessibleTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(12.dp),
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val container = scheme.surfaceContainerHigh
    MaterialTextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors ?: ButtonDefaults.textButtonColors(
            containerColor = container,
            contentColor = readableEnabledText(container, scheme.onSurface),
            disabledContainerColor = scheme.surfaceContainer,
            disabledContentColor = readableOn(scheme.surfaceContainer).copy(alpha = 0.78f)
        ),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun AccessibleTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(15.dp),
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    MaterialTonalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors ?: tonalSurfaceColors(),
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun AccessibleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val color = scheme.surfaceContainerHigh
    val outline = scheme.onSurface.copy(alpha = if (enabled) 0.36f else 0.20f)
    val shape = RoundedCornerShape(14.dp)
    MaterialIconButton(
        onClick = onClick,
        modifier = modifier.border(BorderStroke(0.8.dp, outline), shape),
        enabled = enabled,
        colors = colors ?: IconButtonDefaults.iconButtonColors(
            containerColor = color,
            contentColor = readableEnabledText(color, scheme.onSurface),
            disabledContainerColor = scheme.surfaceContainerHigh,
            disabledContentColor = readableOn(scheme.surfaceContainerHigh).copy(alpha = 0.78f)
        ),
        interactionSource = interactionSource,
        content = content
    )
}