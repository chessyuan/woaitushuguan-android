package com.venue.companion.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Spacing and Layout Tokens for One UI 7/8
 */
object AppSpacing {
    val None: Dp = 0.dp
    val Tiny: Dp = 4.dp
    val Small: Dp = 8.dp
    val Medium: Dp = 12.dp
    val Card: Dp = 16.dp
    val ScreenHorizontal: Dp = 20.dp
    val Group: Dp = 24.dp
    val Large: Dp = 32.dp
    val MinTouchTarget: Dp = 48.dp
    val CardCorner: Dp = 22.dp
    val PrimaryButtonHeight: Dp = 58.dp
    val PrimaryButtonCorner: Dp = 15.dp
}

/**
 * Adaptive Window Size Helper for Tablet & Foldables
 */
object WindowAdaptive {
    const val EXPANDED_WIDTH_DP = 840
    const val MEDIUM_WIDTH_DP = 600

    @Composable
    fun isExpanded(): Boolean {
        val config = LocalConfiguration.current
        return config.screenWidthDp >= EXPANDED_WIDTH_DP
    }

    @Composable
    fun isMediumOrExpanded(): Boolean {
        val config = LocalConfiguration.current
        return config.screenWidthDp >= MEDIUM_WIDTH_DP
    }
}