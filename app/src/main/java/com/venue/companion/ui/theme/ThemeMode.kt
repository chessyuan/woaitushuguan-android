package com.venue.companion.ui.theme

enum class ThemeMode(val title: String, val description: String) {
    SYSTEM("跟随系统", "自适应设备系统深浅色切换"),
    LIGHT("浅色模式", "明亮清新，通透的 One UI 卡片体验"),
    DARK("深色模式", "沉浸护眼，低对比度暗色界面"),
    AMOLED("AMOLED 纯黑", "极致纯黑背景，更省电的视效体验")
}