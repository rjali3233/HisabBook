package com.hisabbook.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.hisabbook.app.domain.AppLanguage

enum class ThemeMode { LIGHT, DARK, SYSTEM }

val LocalHisabColors = staticCompositionLocalOf { DarkHisabColors }
val LocalHisabSpacing = staticCompositionLocalOf { HisabSpacing() }

object HisabTheme {
    val colors: HisabColors
        @Composable @ReadOnlyComposable get() = LocalHisabColors.current
    val spacing: HisabSpacing
        @Composable @ReadOnlyComposable get() = LocalHisabSpacing.current
}

@Composable
fun HisabBookTheme(
    themeMode: ThemeMode,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val c = if (dark) DarkHisabColors else LightHisabColors

    val context = LocalContext.current
    val fonts = remember(context) { loadHisabFonts(context.assets) }
    val typeScale = remember(fonts, language) {
        if (language == AppLanguage.URDU) HisabTypeScale.urdu(fonts) else HisabTypeScale.latin(fonts)
    }
    val typography = remember(typeScale) { typeScale.materialTypography() }

    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.accent,
        onPrimary = c.onAccent,
        secondary = c.success,
        onSecondary = c.onAccent,
        tertiary = c.highlight,
        error = c.danger,
        background = c.background,
        onBackground = c.textPrimary,
        surface = c.surface,
        onSurface = c.textPrimary,
        surfaceVariant = c.elevated,
        onSurfaceVariant = c.textSecondary,
        outline = c.border,
        outlineVariant = c.border
    )
    val shapes = Shapes(
        small = RoundedCornerShape(HisabRadius.input),
        medium = RoundedCornerShape(HisabRadius.card),
        large = RoundedCornerShape(HisabRadius.balanceCard),
        extraLarge = RoundedCornerShape(HisabRadius.bottomSheetTop)
    )

    CompositionLocalProvider(
        LocalHisabColors provides c,
        LocalHisabSpacing provides HisabSpacing(),
        LocalHisabTypeScale provides typeScale
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
    }
}
