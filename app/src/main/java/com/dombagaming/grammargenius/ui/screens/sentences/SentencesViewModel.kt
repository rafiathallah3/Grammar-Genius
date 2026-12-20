package com.dombagaming.grammargenius.ui.screens.sentences

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dombagaming.grammargenius.data.model.Difficulty
import com.dombagaming.grammargenius.data.model.Sentence
import com.dombagaming.grammargenius.data.model.SentenceAnalysis
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingSentenceAnalysis(
    val sentence: String,
    val analysis: SentenceAnalysis
)

data class SentencesUiState(
    val input: String = "",
    val analyzing: Boolean = false,
    val pendingAnalysis: PendingSentenceAnalysis? = null,
    val error: String? = null,
    val difficultyFilter: Difficulty? = null, // null = All
    val categoryFilter: String? = null, // null = All
    val expandedId: String? = null,
    val allSentences: List<Sentence> = emptyList(),
    val filteredSentences: List<Sentence> = emptyList(),
    val categories: List<String> = emptyList()
)

class SentencesViewModel(
    private val repository: GrammarRepository
) : ViewModel() {

    private val localState = MutableStateFlow(SentencesUiState())

    val uiState: StateFlow<SentencesUiState> = combine(
        localState,
        repository.savedSentencesFlow
    ) { state, saved ->
        val categories = saved.map { it.category }.distinct().sorted()
        val effectiveCategory = state.categoryFilter?.takeIf { it in categories }
        val filtered = saved.filter { item ->
            val matchDifficulty = state.difficultyFilter == null || item.difficulty == state.difficultyFilter
            val matchCategory = effectiveCategory == null || item.category == effectiveCategory
            matchDifficulty && matchCategory
        }
        state.copy(
            allSentences = saved,
            filteredSentences = filtered,
            categories = categories,
            categoryFilter = effectiveCategory
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SentencesUiState()
    )

    fun onInputChanged(value: String) {
        localState.update { it.copy(input = value) }
    }

    fun onProcessTextReceived(text: String) {
        localState.update {
            it.copy(
                input = text,
                pendingAnalysis = null,
                error = null
            )
        }
        analyzeInput()
    }

    fun analyzeInput() {
        val text = localState.value.input.trim()
        if (text.isEmpty()) {
            localState.update { it.copy(error = "Please enter a sentence to analyze.") }
            return
        }

        viewModelScope.launch {
            localState.update { it.copy(analyzing = true, error = null, pendingAnalysis = null) }
            runCatching {
                repository.analyzeSentence(text)
            }.onSuccess { analysis ->
                localState.update {
                    it.copy(
                        analyzing = false,
                        pendingAnalysis = PendingSentenceAnalysis(text, analysis)
                    )
                }
            }.onFailure { err ->
                localState.update {
                    it.copy(
                        analyzing = false,
                        error = err.message ?: "Failed to analyze sentence."
                    )
                }
            }
        }
    }

    fun savePendingAnalysis(onSaved: () -> Unit = {}) {
        val pending = localState.value.pendingAnalysis ?: return
        viewModelScope.launch {
            val newSentence = Sentence(
                id = "user_${System.currentTimeMillis()}",
                sentence = pending.sentence,
                translation = pending.analysis.translation,
                difficulty = pending.analysis.parsedDifficulty,
                category = pending.analysis.category.ifBlank { "General" },
                explanation = pending.analysis.meaning,
                isUserSaved = true
            )
            repository.saveSentence(newSentence)
            localState.update {
                it.copy(
                    input = "",
                    pendingAnalysis = null,
                    error = null
                )
            }
            onSaved()
        }
    }

    fun dismissPendingAnalysis() {
        localState.update { it.copy(pendingAnalysis = null, error = null) }
    }

    fun deleteSentence(id: String) {
        viewModelScope.launch {
            repository.deleteSentence(id)
            localState.update {
                if (it.expandedId == id) it.copy(expandedId = null) else it
            }
        }
    }

    fun selectDifficulty(difficulty: Difficulty?) {
        localState.update { it.copy(difficultyFilter = difficulty) }
    }

    fun selectCategory(category: String?) {
        localState.update { it.copy(categoryFilter = category) }
    }

    fun toggleExpand(id: String) {
        localState.update {
            it.copy(expandedId = if (it.expandedId == id) null else id)
        }
    }
}
