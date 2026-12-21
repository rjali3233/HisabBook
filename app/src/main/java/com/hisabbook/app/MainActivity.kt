package com.hisabbook.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.ui.i18n.LocalizedContent
import com.hisabbook.app.ui.navigation.HisabBookRoot
import com.hisabbook.app.ui.onboarding.OnboardingScreen
import com.hisabbook.app.ui.theme.HisabBookTheme
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val language by viewModel.language.collectAsStateWithLifecycle()
            val appState by viewModel.appState.collectAsStateWithLifecycle()

            // The system bars follow the IN-APP theme (not only the phone's), so status-bar icons stay readable
            // when the owner picks Light on a dark phone or the other way round.
            val systemDark = isSystemInDarkTheme()
            val dark = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> systemDark
            }
            DisposableEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            HisabBookTheme(themeMode = themeMode, language = language) {
                LocalizedContent(language = language) {
                    when (appState) {
                        AppState.Loading ->
                            Box(Modifier.fillMaxSize().background(HisabTheme.colors.background))
                        AppState.NeedsOnboarding -> OnboardingScreen()
                        is AppState.Ready -> HisabBookRoot()
                    }
                }
            }
        }
    }
}
