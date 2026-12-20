package com.dombagaming.grammargenius.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dombagaming.grammargenius.data.model.AppSettings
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
