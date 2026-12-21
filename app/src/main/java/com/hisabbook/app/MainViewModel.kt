package com.hisabbook.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.ShopEntity
import com.hisabbook.app.data.prefs.SettingsRepository
import com.hisabbook.app.domain.AppLanguage
import com.hisabbook.app.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface AppState {
    data object Loading : AppState
    data object NeedsOnboarding : AppState
    data class Ready(val shop: ShopEntity) : AppState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    settings: SettingsRepository,
    shopDao: ShopDao
) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val language: StateFlow<AppLanguage> = settings.language
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ENGLISH)

    /** Onboarding is "done" exactly when a shop row exists, so it can never be half-finished. */
    val appState: StateFlow<AppState> = shopDao.observeShop()
        .map { shop -> if (shop == null) AppState.NeedsOnboarding else AppState.Ready(shop) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppState.Loading)
}
