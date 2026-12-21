package com.hisabbook.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Warm Obsidian Luxury palette. Burnt orange ([accent]) is the one interactive colour, [highlight] is the lighter
 * orange used for key figures, [success] only marks positive states.
 *
 * The dark values are the approved ones. The light values were derived from them (same hues, checked for
 * WCAG AA text contrast) because no light palette was supplied.
 */
@Immutable
data class HisabColors(
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val highlight: Color,
    /** Text/icon colour on top of [accent]. */
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val isDark: Boolean
)

val DarkHisabColors = HisabColors(
    background = Color(0xFF090909),
    surface = Color(0xFF19110E),
    elevated = Color(0xFF302018),
    border = Color(0xFF3A2A21),
    textPrimary = Color(0xFFF5EEE8),
    textSecondary = Color(0xFFB7AAA0),
    accent = Color(0xFFF07832),
    highlight = Color(0xFFFF9B50),
    onAccent = Color(0xFF1A0E06),
    success = Color(0xFF58A77C),
    warning = Color(0xFFE5B65C),
    danger = Color(0xFFD75C56),
    isDark = true
)

val LightHisabColors = HisabColors(
    background = Color(0xFFFBF6F1),
    surface = Color(0xFFFFFFFF),
    elevated = Color(0xFFF6EBE2),
    border = Color(0xFFEADFD5),
    textPrimary = Color(0xFF2A1D16),
    textSecondary = Color(0xFF76675C),
    accent = Color(0xFFC4501A),
    highlight = Color(0xFFB8590F),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF2F7F58),
    warning = Color(0xFF9A6212),
    danger = Color(0xFFC0392F),
    isDark = false
)
