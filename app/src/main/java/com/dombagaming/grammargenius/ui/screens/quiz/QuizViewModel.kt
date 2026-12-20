package com.dombagaming.grammargenius.ui.screens.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dombagaming.grammargenius.data.model.QuizDifficulty
import com.dombagaming.grammargenius.data.model.QuizQuestion
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class QuizPhase {
    SETUP,
    LOADING,
    QUIZ,
    RESULTS
}

data class QuizUiState(
    val phase: QuizPhase = QuizPhase.SETUP,
    val questionCount: Int = 5,
    val difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val score: Int = 0,
    val selectedOption: String? = null,
    val showFeedback: Boolean = false,
    val error: String? = null
) {
    val currentQuestion: QuizQuestion?
        get() = questions.getOrNull(currentIndex)
}

class QuizViewModel(
    private val repository: GrammarRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    fun incrementCount() {
        _uiState.update { it.copy(questionCount = (it.questionCount + 1).coerceAtMost(15)) }
    }

    fun decrementCount() {
        _uiState.update { it.copy(questionCount = (it.questionCount - 1).coerceAtLeast(3)) }
    }

    fun selectDifficulty(difficulty: QuizDifficulty) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun startQuiz() {
        val snapshot = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(phase = QuizPhase.LOADING, error = null) }
            runCatching {
                repository.generateQuiz(snapshot.questionCount, snapshot.difficulty.label)
            }.onSuccess { questions ->
                _uiState.update {
                    it.copy(
                        phase = QuizPhase.QUIZ,
                        questions = questions,
                        currentIndex = 0,
                        score = 0,
                        selectedOption = null,
                        showFeedback = false,
                        error = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        phase = QuizPhase.SETUP,
                        error = err.message ?: "Failed to generate quiz. Check your internet and API key."
                    )
                }
            }
        }
    }

    fun selectOption(option: String) {
        if (_uiState.value.showFeedback) return
        _uiState.update { it.copy(selectedOption = option) }
    }

    fun submitAnswer() {
        val state = _uiState.value
        val selected = state.selectedOption ?: return
        val current = state.currentQuestion ?: return
        val earned = if (selected == current.correctAnswer) 1 else 0
        _uiState.update {
            it.copy(
                showFeedback = true,
                score = it.score + earned
            )
        }
    }

    fun nextQuestion() {
        val state = _uiState.value
        if (state.currentIndex < state.questions.lastIndex) {
            _uiState.update {
                it.copy(
                    currentIndex = it.currentIndex + 1,
                    selectedOption = null,
                    showFeedback = false
                )
            }
        } else {
            _uiState.update { it.copy(phase = QuizPhase.RESULTS) }
        }
    }

    fun resetQuiz() {
        _uiState.update {
            QuizUiState(
                questionCount = it.questionCount,
                difficulty = it.difficulty
            )
        }
    }
}
