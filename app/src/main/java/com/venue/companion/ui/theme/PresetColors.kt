package com.venue.companion.ui.theme

import androidx.compose.ui.graphics.Color

data class PresetColor(
    val name: String,
    val hex: String,
    val color: Color
)

const val DEFAULT_SEED_COLOR_HEX = "#2189FF"

val PRESET_COLORS = listOf(
    PresetColor("One UI 蓝", "#2189FF", Color(0xFF2189FF)),
    PresetColor("翡翠绿", "#28A879", Color(0xFF28A879)),
    PresetColor("薰衣草紫", "#8570E8", Color(0xFF8570E8)),
    PresetColor("珊瑚粉", "#EC789A", Color(0xFFEC789A)),
    PresetColor("琥珀橙", "#E8A13B", Color(0xFFE8A13B)),
    PresetColor("青绿色", "#16A6B6", Color(0xFF16A6B6)),
    PresetColor("石墨灰", "#687684", Color(0xFF687684)),
    PresetColor("绯红色", "#DA626B", Color(0xFFDA626B))
)