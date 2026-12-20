package com.dombagaming.grammargenius.ui.screens.words

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dombagaming.grammargenius.data.local.SampleVocabulary
import com.dombagaming.grammargenius.data.model.Difficulty
import com.dombagaming.grammargenius.data.model.Word
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WordsUiState(
    val query: String = "",
    val difficultyFilter: Difficulty? = null,
    val apiResults: List<Word> = emptyList(),
    val searching: Boolean = false,
    val error: String? = null,
    val expandedId: String? = null
) {
    val visibleWords: List<Word>
        get() {
            val combined = SampleVocabulary.sampleWords + apiResults
            val q = query.trim().lowercase()
            return combined.filter { item ->
                val matchesQuery = q.isEmpty() ||
                    item.word.lowercase().contains(q) ||
                    item.definition.lowercase().contains(q)
                val matchesDiff = difficultyFilter == null || item.difficulty == difficultyFilter
                matchesQuery && matchesDiff
            }
        }
}

class WordsViewModel(
    private val repository: GrammarRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WordsUiState())
    val uiState: StateFlow<WordsUiState> = _uiState.asStateFlow()

    private var debounceJob: Job? = null
    private var lastSearched: String = ""

    fun onQueryChanged(value: String) {
        _uiState.update { it.copy(query = value) }
        debounceJob?.cancel()
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            lastSearched = ""
            _uiState.update { it.copy(apiResults = emptyList(), error = null, searching = false) }
            return
        }

        debounceJob = viewModelScope.launch {
            delay(800)
            if (trimmed != lastSearched) {
                searchDictionary(trimmed)
            }
        }
    }

    fun refreshDictionary() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            debounceJob?.cancel()
            viewModelScope.launch { searchDictionary(trimmed) }
        }
    }

    private suspend fun searchDictionary(query: String) {
        val inSamples = SampleVocabulary.sampleWords.any { it.word.equals(query, ignoreCase = true) }
        if (inSamples) {
            _uiState.update { it.copy(apiResults = emptyList(), error = null, searching = false) }
            return
        }

        lastSearched = query
        _uiState.update { it.copy(searching = true, error = null) }
        runCatching {
            repository.searchDictionary(query)
        }.onSuccess { results ->
            _uiState.update { it.copy(searching = false, apiResults = results) }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    searching = false,
                    apiResults = emptyList(),
                    error = err.message ?: "Failed to search word"
                )
            }
        }
    }

    fun askAiDefinition() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isEmpty()) return
        debounceJob?.cancel()
        lastSearched = trimmed

        viewModelScope.launch {
            _uiState.update { it.copy(searching = true, error = null, apiResults = emptyList()) }
            runCatching {
                repository.generateWordDetails(trimmed)
            }.onSuccess { results ->
                _uiState.update { it.copy(searching = false, apiResults = results) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        searching = false,
                        error = err.message ?: "Failed to generate word details"
                    )
                }
            }
        }
    }

    fun selectDifficulty(difficulty: Difficulty?) {
        _uiState.update { it.copy(difficultyFilter = difficulty) }
    }

    fun toggleExpand(id: String) {
        _uiState.update {
            it.copy(expandedId = if (it.expandedId == id) null else id)
        }
    }
}
