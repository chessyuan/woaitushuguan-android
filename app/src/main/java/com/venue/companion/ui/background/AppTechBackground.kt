package com.venue.companion.ui.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.venue.companion.ui.theme.LocalThemeState
import com.venue.companion.ui.theme.ThemeMode
import kotlin.math.cos
import kotlin.math.sin

data class TechBackgroundPalette(
    val backgroundColor: Color,
    val primaryColor: Color,
    val secondaryColor: Color,
    val gridColor: Color,
    val blob1Alpha: Float,
    val blob2Alpha: Float,
    val watermarkColor: Color,
    val foregroundWatermarkColor: Color
)

fun resolveBackgroundPalette(
    themeMode: ThemeMode,
    colorScheme: ColorScheme,
    isSystemInDarkTheme: Boolean = false
): TechBackgroundPalette {
    val isAmoled = themeMode == ThemeMode.AMOLED
    val isDark = isAmoled || themeMode == ThemeMode.DARK || (themeMode == ThemeMode.SYSTEM && (isSystemInDarkTheme || colorScheme.background.luminance() < 0.5f))
    val bg = if (isAmoled) Color.Black else colorScheme.background
    val primary = colorScheme.primary
    val secondary = colorScheme.secondary
    val grid = colorScheme.outlineVariant.copy(alpha = if (isAmoled) 0.055f else 0.065f)
    val b1 = if (isAmoled) 0.105f else 0.11f
    val b2 = if (isAmoled) 0.075f else 0.085f
    val watermarkAlpha = if (isAmoled) 0.14f else if (isDark) 0.135f else 0.13f
    val foregroundAlpha = if (isAmoled) 0.105f else if (isDark) 0.095f else 0.09f
    val watermarkColor = if (isDark) Color.White.copy(alpha = watermarkAlpha) else Color.Black.copy(alpha = watermarkAlpha)
    val foregroundWatermarkColor = if (isDark) Color.White.copy(alpha = foregroundAlpha) else Color.Black.copy(alpha = foregroundAlpha)
    return TechBackgroundPalette(
        backgroundColor = bg,
        primaryColor = primary,
        secondaryColor = secondary,
        gridColor = grid,
        blob1Alpha = b1,
        blob2Alpha = b2,
        watermarkColor = watermarkColor,
        foregroundWatermarkColor = foregroundWatermarkColor
    )
}

fun calculateWatermarkGridMetrics(
    width: Float,
    height: Float,
    stepX: Float = 260f,
    stepY: Float = 170f
): List<Offset> {
    if (width <= 0f || height <= 0f) return emptyList()
    val offsets = mutableListOf<Offset>()
    val startX = -width * 0.2f
    val endX = width * 1.3f
    val startY = -height * 0.2f
    val endY = height * 1.3f

    var rowIndex = 0
    var y = startY
    while (y < endY) {
        val rowOffsetX = if (rowIndex % 2 == 1) stepX / 2f else 0f
        var x = startX + rowOffsetX
        while (x < endX) {
            offsets.add(Offset(x, y))
            x += stepX
        }
        y += stepY
        rowIndex++
    }
    return offsets
}

fun DrawScope.drawWatermarkTiles(
    textMeasurer: TextMeasurer,
    watermarkText: String,
    watermarkColor: Color,
    angleDegrees: Float = -30f
) {
    if (watermarkText.isBlank()) return
    val textLayoutResult = textMeasurer.measure(
        text = watermarkText,
        style = TextStyle(
            color = watermarkColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    )
    val textWidth = textLayoutResult.size.width.toFloat()
    val textHeight = textLayoutResult.size.height.toFloat()
    val stepX = (textWidth + 86.dp.toPx()).coerceAtLeast(170.dp.toPx())
    val stepY = (textHeight + 66.dp.toPx()).coerceAtLeast(88.dp.toPx())

    val gridOffsets = calculateWatermarkGridMetrics(size.width, size.height, stepX, stepY)
    for (offset in gridOffsets) {
        rotate(degrees = angleDegrees, pivot = offset) {
            drawText(
                textLayoutResult = textLayoutResult,
                topLeft = offset
            )
        }
    }
}

@Composable
fun AppStaticWatermarkLayer(
    watermarkText: String,
    watermarkColor: Color,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    Spacer(
        modifier = modifier.drawWithCache {
            val textLayoutResult = textMeasurer.measure(
                text = watermarkText,
                style = TextStyle(
                    color = watermarkColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            val textWidth = textLayoutResult.size.width.toFloat()
            val textHeight = textLayoutResult.size.height.toFloat()
            val stepX = (textWidth + 86.dp.toPx()).coerceAtLeast(170.dp.toPx())
            val stepY = (textHeight + 66.dp.toPx()).coerceAtLeast(88.dp.toPx())
            val gridOffsets = calculateWatermarkGridMetrics(size.width, size.height, stepX, stepY)

            onDrawBehind {
                for (offset in gridOffsets) {
                    rotate(degrees = -30f, pivot = offset) {
                        drawText(
                            textLayoutResult = textLayoutResult,
                            topLeft = offset
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun AppDynamicBlobsCanvas(
    palette: TechBackgroundPalette,
    isAnimated: Boolean,
    modifier: Modifier = Modifier
) {
    val phase1: Float
    val phase2: Float

    if (isAnimated) {
        val transition = rememberInfiniteTransition(label = "techBackgroundTransition")
        val p1 by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase1"
        )
        val p2 by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase2"
        )
        phase1 = p1
        phase2 = p2
    } else {
        phase1 = 0f
        phase2 = 0f
    }

    Canvas(modifier = modifier) {
        drawRect(color = palette.backgroundColor)
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val longRadius = maxOf(w, h) * 0.72f
        val phaseDrift = sin(phase1)
        val phaseBreath = sin(phase2)
        val isDarkBackdrop = palette.backgroundColor.luminance() < 0.48f
        val auroraTeal = lerp(palette.primaryColor, if (isDarkBackdrop) Color(0xFF19F5CE) else Color(0xFF00AFA1), 0.86f)
        val auroraViolet = lerp(palette.secondaryColor, if (isDarkBackdrop) Color(0xFFA569FF) else Color(0xFF7044C4), 0.86f)
        val auroraBlue = if (isDarkBackdrop) Color(0xFF339AFF) else Color(0xFF3981CF)
        val glowTeal = if (isDarkBackdrop) 0.42f else 0.26f
        val glowViolet = if (isDarkBackdrop) 0.40f else 0.25f
        val bandTeal = if (isDarkBackdrop) 0.50f else 0.33f
        val bandViolet = if (isDarkBackdrop) 0.48f else 0.33f

        val upperGlow = Offset(
            w * (0.78f + 0.18f * cos(phase1)),
            h * (0.14f + 0.11f * phaseDrift)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    auroraTeal.copy(alpha = glowTeal * (0.88f + 0.12f * phaseBreath)),
                    auroraBlue.copy(alpha = glowTeal * 0.17f),
                    Color.Transparent
                ),
                center = upperGlow,
                radius = longRadius
            ),
            center = upperGlow,
            radius = longRadius
        )

        val lowerGlow = Offset(
            w * (0.15f + 0.16f * sin(phase2)),
            h * (0.83f + 0.10f * cos(phase2))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    auroraViolet.copy(alpha = glowViolet * (0.88f + 0.12f * phaseDrift)),
                    auroraBlue.copy(alpha = glowViolet * 0.20f),
                    Color.Transparent
                ),
                center = lowerGlow,
                radius = longRadius * 0.90f
            ),
            center = lowerGlow,
            radius = longRadius * 0.90f
        )

        val centerGlow = Offset(
            w * (0.50f + 0.08f * sin(phase1 + phase2)),
            h * (0.52f + 0.08f * cos(phase1))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    auroraBlue.copy(alpha = if (isDarkBackdrop) 0.18f else 0.11f),
                    Color.Transparent
                ),
                center = centerGlow,
                radius = longRadius * 0.60f
            ),
            center = centerGlow,
            radius = longRadius * 0.60f
        )

        val topY = h * (0.30f + 0.07f * phaseDrift)
        val topWidth = h * 0.19f
        val upperAurora = Path().apply {
            moveTo(-0.35f * w, topY)
            cubicTo(0.05f * w, topY - 0.19f * h, 0.55f * w, topY + 0.15f * h, 1.35f * w, topY - 0.06f * h)
            lineTo(1.35f * w, topY + topWidth)
            cubicTo(0.55f * w, topY + 0.15f * h + topWidth, 0.05f * w, topY - 0.19f * h + topWidth, -0.35f * w, topY + topWidth)
            close()
        }
        drawPath(
            path = upperAurora,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    auroraTeal.copy(alpha = bandTeal),
                    auroraBlue.copy(alpha = bandTeal * 0.40f),
                    Color.Transparent
                ),
                startY = topY - 0.18f * h,
                endY = topY + topWidth + 0.18f * h
            )
        )

        val bottomY = h * (0.69f + 0.07f * phaseBreath)
        val bottomWidth = h * 0.16f
        val lowerAurora = Path().apply {
            moveTo(-0.30f * w, bottomY + 0.06f * h)
            cubicTo(0.21f * w, bottomY + 0.18f * h, 0.73f * w, bottomY - 0.21f * h, 1.30f * w, bottomY)
            lineTo(1.30f * w, bottomY + bottomWidth)
            cubicTo(0.73f * w, bottomY - 0.21f * h + bottomWidth, 0.21f * w, bottomY + 0.18f * h + bottomWidth, -0.30f * w, bottomY + 0.06f * h + bottomWidth)
            close()
        }
        drawPath(
            path = lowerAurora,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    auroraViolet.copy(alpha = bandViolet),
                    auroraBlue.copy(alpha = bandViolet * 0.36f),
                    Color.Transparent
                ),
                startY = bottomY - 0.24f * h,
                endY = bottomY + bottomWidth + 0.25f * h
            )
        )
    }
}

@Composable
fun AppWatermarkBackground(
    watermarkText: String?,
    modifier: Modifier = Modifier,
    overlayAboveContent: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val themeState = LocalThemeState.current
    val colors = MaterialTheme.colorScheme
    val isSystemDark = isSystemInDarkTheme()
    val palette = resolveBackgroundPalette(themeState.themeMode, colors, isSystemDark)

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = palette.backgroundColor)
        }
        if (!watermarkText.isNullOrBlank() && !overlayAboveContent) {
            AppStaticWatermarkLayer(
                watermarkText = watermarkText,
                watermarkColor = palette.watermarkColor,
                modifier = Modifier.fillMaxSize()
            )
        }
        content()
        if (!watermarkText.isNullOrBlank() && overlayAboveContent) {
            AppStaticWatermarkLayer(
                watermarkText = watermarkText,
                watermarkColor = palette.foregroundWatermarkColor,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun AppTechBackground(
    modifier: Modifier = Modifier,
    watermarkText: String? = null,
    isAnimated: Boolean = true
) {
    val themeState = LocalThemeState.current
    val colors = MaterialTheme.colorScheme
    val isSystemDark = isSystemInDarkTheme()
    val palette = resolveBackgroundPalette(themeState.themeMode, colors, isSystemDark)

    Box(modifier = modifier) {
        AppDynamicBlobsCanvas(
            palette = palette,
            isAnimated = isAnimated,
            modifier = Modifier.fillMaxSize()
        )
        if (!watermarkText.isNullOrBlank()) {
            AppStaticWatermarkLayer(
                watermarkText = watermarkText,
                watermarkColor = palette.watermarkColor,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun AppTechBackgroundContainer(
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isAnimated: Boolean = true,
    watermarkText: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    var isPowerSaving by remember {
        mutableStateOf(
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
            }.getOrDefault(false)
        )
    }
    var isAnimationDisabled by remember {
        mutableStateOf(
            runCatching {
                android.provider.Settings.Global.getFloat(
                    context.contentResolver,
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
                ) == 0f
            }.getOrDefault(false)
        )
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                isPowerSaving = runCatching {
                    (c?.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
                }.getOrDefault(false)
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        } catch (_: Exception) {}

        val animObserver = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                isAnimationDisabled = runCatching {
                    android.provider.Settings.Global.getFloat(
                        context.contentResolver,
                        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                        1.0f
                    ) == 0f
                }.getOrDefault(false)
            }
        }
        runCatching {
            val animUri = android.provider.Settings.Global.getUriFor(android.provider.Settings.Global.ANIMATOR_DURATION_SCALE)
            context.contentResolver.registerContentObserver(animUri, false, animObserver)
        }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { context.contentResolver.unregisterContentObserver(animObserver) }
        }
    }
    val effectiveAnimated = isAnimated && !isPowerSaving && !isAnimationDisabled
    Box(modifier = modifier) {
        if (isEnabled) {
            AppTechBackground(
                modifier = Modifier.fillMaxSize(),
                watermarkText = watermarkText,
                isAnimated = effectiveAnimated
            )
        }
        content()
    }
}