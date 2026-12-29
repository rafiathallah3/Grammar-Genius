package com.dombagaming.grammargenius.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dombagaming.grammargenius.data.model.AiAccessMode
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.CreditBalance
import com.dombagaming.grammargenius.data.model.ThemeMode
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: GrammarRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val creditBalance: StateFlow<CreditBalance?> = repository.creditBalanceFlow

    fun selectAiAccessMode(mode: AiAccessMode) {
        viewModelScope.launch {
            repository.saveAiAccessMode(mode)
        }
    }

    fun refreshCredits() {
        viewModelScope.launch {
            runCatching { repository.refreshCredits() }
        }
    }

    fun saveProxyBaseUrlOverride(url: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveProxyBaseUrlOverride(url)
            runCatching { repository.refreshCredits() }
            onComplete()
        }
    }

    fun saveApiKey(key: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveApiKey(key)
            onComplete()
        }
    }

    fun deleteApiKey(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteApiKey()
            onComplete()
        }
    }

    fun selectTranslationLanguage(language: String) {
        viewModelScope.launch {
            repository.saveTranslationLanguage(language)
        }
    }

    fun selectGeminiModel(model: String) {
        viewModelScope.launch {
            repository.saveGeminiModel(model)
        }
    }

    fun selectThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.saveThemeMode(mode)
        }
    }
}
