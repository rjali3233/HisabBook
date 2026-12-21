package com.hisabbook.app.ui.i18n

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.hisabbook.app.domain.AppLanguage
import java.util.Locale

/**
 * Applies the chosen language to everything below it immediately (no activity restart):
 * string resources come from the chosen locale and layout direction follows the language (native RTL).
 * The wrapper stays a ContextWrapper around the Activity so Hilt/Activity lookups keep working.
 */
@Composable
fun LocalizedContent(language: AppLanguage, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val baseConfig = LocalConfiguration.current

    val config = remember(language, baseConfig) {
        Configuration(baseConfig).apply {
            val locale = Locale.forLanguageTag(language.tag)
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }
    val localizedContext = remember(base, config) {
        val localizedResources: Resources = base.createConfigurationContext(config).resources
        object : ContextWrapper(base) {
            override fun getResources(): Resources = localizedResources
        } as Context
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides config,
        LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        content()
    }
}
