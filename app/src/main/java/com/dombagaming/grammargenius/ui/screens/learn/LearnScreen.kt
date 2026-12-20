package com.dombagaming.grammargenius.ui.screens.learn

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dombagaming.grammargenius.ui.screens.quiz.QuizScreen
import com.dombagaming.grammargenius.ui.screens.quiz.QuizViewModel
import com.dombagaming.grammargenius.ui.screens.words.WordsScreen
import com.dombagaming.grammargenius.ui.screens.words.WordsViewModel
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors

enum class LearnTab(val label: String, val icon: ImageVector) {
    WORDS("Words", Icons.AutoMirrored.Rounded.MenuBook),
    QUIZ("Quiz", Icons.Rounded.School)
}

@Composable
fun LearnScreen(
    selectedTab: LearnTab,
    onSelectTab: (LearnTab) -> Unit,
    wordsViewModel: WordsViewModel,
    quizViewModel: QuizViewModel
) {
    val colors = LocalGrammarColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Top segmented pill toggle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LearnTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val activeAccent = if (tab == LearnTab.WORDS) colors.primary else colors.quizAccent
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) activeAccent.copy(alpha = 0.16f) else Color.Transparent
                            )
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) activeAccent.copy(alpha = 0.35f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(tab) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (isSelected) activeAccent else colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tab.label,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) activeAccent else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val spec = tween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = 180,
                    easing = FastOutSlowInEasing
                )
                if (forward) {
                    slideInHorizontally(spec) { it } togetherWith slideOutHorizontally(spec) { -it / 3 }
                } else {
                    slideInHorizontally(spec) { -it } togetherWith slideOutHorizontally(spec) { it / 3 }
                }
            },
            modifier = Modifier.weight(1f),
            label = "LearnTabTransition"
        ) { tab ->
            when (tab) {
                LearnTab.WORDS -> WordsScreen(viewModel = wordsViewModel)
                LearnTab.QUIZ -> QuizScreen(viewModel = quizViewModel)
            }
        }
    }
}
