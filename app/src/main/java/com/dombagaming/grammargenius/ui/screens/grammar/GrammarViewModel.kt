package com.dombagaming.grammargenius.ui.screens.grammar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dombagaming.grammargenius.data.model.GrammarCorrection
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GrammarUiState(
    val sentence: String = "",
    val loading: Boolean = false,
    val correction: GrammarCorrection? = null,
    val error: String? = null,
    val canReplaceText: Boolean = false
)

class GrammarViewModel(
    private val repository: GrammarRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(GrammarUiState())
    val uiState: StateFlow<GrammarUiState> = _uiState.asStateFlow()

    fun onSentenceChanged(value: String) {
        _uiState.update { it.copy(sentence = value) }
    }

    fun onProcessTextReceived(text: String, canReplace: Boolean) {
        _uiState.update {
            it.copy(
                sentence = text,
                canReplaceText = canReplace,
                correction = null,
                error = null
            )
        }
        fixGrammar()
    }

    fun fixGrammar() {
        val current = _uiState.value.sentence.trim()
        if (current.isEmpty()) {
            _uiState.update { it.copy(error = "Please enter a sentence to correct.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, correction = null) }
            runCatching {
                repository.correctGrammar(current)
            }.onSuccess { result ->
                _uiState.update { it.copy(loading = false, correction = result) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = err.message ?: "Failed to correct grammar"
                    )
                }
            }
        }
    }

    fun clearAll() {
        _uiState.update {
            GrammarUiState()
        }
    }
}
