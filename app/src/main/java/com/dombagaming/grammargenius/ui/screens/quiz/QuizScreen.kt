package com.dombagaming.grammargenius.ui.screens.quiz

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dombagaming.grammargenius.data.model.QuizDifficulty
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors
import kotlin.math.roundToInt

@Composable
fun QuizScreen(viewModel: QuizViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalGrammarColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        when (state.phase) {
            QuizPhase.SETUP -> QuizSetupView(state = state, viewModel = viewModel)
            QuizPhase.LOADING -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = colors.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Generating your quiz...", color = colors.textSecondary, fontSize = 15.sp)
                }
            }
            QuizPhase.QUIZ -> QuizActiveView(state = state, viewModel = viewModel)
            QuizPhase.RESULTS -> QuizResultsView(state = state, onPlayAgain = viewModel::resetQuiz)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizSetupView(
    state: QuizUiState,
    viewModel: QuizViewModel
) {
    val colors = LocalGrammarColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column {
            Text(
                text = "Vocabulary Quiz",
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Test your knowledge with AI-generated questions",
                fontSize = 15.sp,
                color = colors.textSecondary
            )
        }

        state.error?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.error.copy(alpha = 0.12f))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Error, contentDescription = null, tint = colors.error)
                Text(err, color = colors.error, fontSize = 13.sp)
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Number of Questions: ${state.questionCount}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceVariant)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = viewModel::decrementCount,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = Color.White)
                    }
                    Text(
                        text = "${state.questionCount}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    IconButton(
                        onClick = viewModel::incrementCount,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = Color.White)
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Difficulty",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuizDifficulty.entries.forEach { level ->
                        val active = state.difficulty == level
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (active) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant)
                                .border(
                                    width = 1.dp,
                                    color = if (active) colors.primary else Color.Transparent,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable { viewModel.selectDifficulty(level) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = level.label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) colors.primary else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = viewModel::startQuiz,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text("Start Quiz", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }
    }
}

@Composable
private fun QuizActiveView(
    state: QuizUiState,
    viewModel: QuizViewModel
) {
    val colors = LocalGrammarColors.current
    val question = state.currentQuestion ?: return
    val isCorrect = state.selectedOption == question.correctAnswer
    val progress = (state.currentIndex + 1).toFloat() / state.questions.size.coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LinearProgressIndicator(
            progress = { progress },
            color = colors.primary,
            trackColor = colors.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
        Text(
            text = "Question ${state.currentIndex + 1} of ${state.questions.size}",
            fontSize = 13.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = question.question,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 28.sp,
                color = colors.textPrimary,
                modifier = Modifier.padding(22.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            question.options.forEach { option ->
                val bgColor = when {
                    state.showFeedback && option == question.correctAnswer -> colors.success
                    state.showFeedback && option == state.selectedOption -> colors.error
                    !state.showFeedback && option == state.selectedOption -> colors.primary
                    else -> colors.card
                }
                val isFilled = bgColor != colors.card
                val contentColor = if (isFilled) Color.White else colors.textPrimary

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgColor)
                        .border(
                            width = 2.dp,
                            color = if (isFilled) bgColor else colors.border,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable(enabled = !state.showFeedback) { viewModel.selectOption(option) }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option,
                        color = contentColor,
                        fontSize = 15.sp,
                        fontWeight = if (isFilled) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.showFeedback && option == question.correctAnswer) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White)
                    } else if (state.showFeedback && option == state.selectedOption && option != question.correctAnswer) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }

        if (!state.showFeedback) {
            Button(
                onClick = viewModel::submitAnswer,
                enabled = state.selectedOption != null,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text("Check Answer", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.card,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isCorrect) colors.success else colors.error)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Text(
                            text = if (isCorrect) "Correct!" else "Incorrect",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!isCorrect) {
                            Column {
                                Text("Correct Answer:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                                Text(question.correctAnswer, fontSize = 15.sp, color = colors.textPrimary)
                            }
                        }
                        Column {
                            Text("Definition:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                            Text(question.definition, fontSize = 15.sp, color = colors.textPrimary)
                        }
                        Column {
                            Text("Example:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                            Text("\"${question.example}\"", fontSize = 15.sp, fontStyle = FontStyle.Italic, color = colors.textPrimary)
                        }

                        Button(
                            onClick = viewModel::nextQuestion,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = if (state.currentIndex < state.questions.lastIndex) "Next Question" else "See Results",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizResultsView(
    state: QuizUiState,
    onPlayAgain: () -> Unit
) {
    val colors = LocalGrammarColors.current
    val total = state.questions.size.coerceAtLeast(1)
    val percentage = (state.score.toFloat() / total) * 100f
    val message = when {
        percentage == 100f -> "Perfect! You are a master!"
        percentage >= 80f -> "Great job! Keep it up!"
        percentage >= 60f -> "Good effort! Practice makes perfect."
        else -> "Keep learning! You will get better."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(76.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Quiz Completed!",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${state.score} / $total",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.primary
                )
                Text(
                    text = "${percentage.roundToInt()}%",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = message,
                    fontSize = 15.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onPlayAgain,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Play Again", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                }
            }
        }
    }
}
