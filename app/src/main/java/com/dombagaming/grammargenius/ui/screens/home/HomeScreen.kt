package com.dombagaming.grammargenius.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dombagaming.grammargenius.R
import com.dombagaming.grammargenius.data.model.AiAccessMode
import com.dombagaming.grammargenius.data.model.CreditBalance
import com.dombagaming.grammargenius.ui.components.CreditBadgePill
import com.dombagaming.grammargenius.ui.components.StudioBadge
import com.dombagaming.grammargenius.ui.navigation.Routes
import com.dombagaming.grammargenius.ui.screens.learn.LearnTab
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors

@Composable
fun HomeScreen(
    aiAccessMode: AiAccessMode = AiAccessMode.CLOUD_PROXY,
    creditBalance: CreditBalance? = null,
    onOpenCredits: () -> Unit = {},
    onNavigate: (String) -> Unit,
    onNavigateLearn: (LearnTab) -> Unit
) {
    val colors = LocalGrammarColors.current

    val heroGradient = if (colors.isDark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF1D2B53),
                Color(0xFF311E5E),
                Color(0xFF151C30)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0xFF2563EB),
                Color(0xFF4F46E5),
                Color(0xFF7C3AED)
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top bar with brand & Settings action
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.card)
                            .border(1.dp, colors.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.splash_logo),
                            contentDescription = "Grammar Genius",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Grammar Genius",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "AI Writing & Study Studio",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CreditBadgePill(
                        aiAccessMode = aiAccessMode,
                        balance = creditBalance,
                        onClick = onOpenCredits
                    )
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .clickable { onNavigate(Routes.SETTINGS) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Gradient Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(heroGradient)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.25f),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .clickable { onNavigate(Routes.GRAMMAR) }
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "AI GRAMMAR ENGINE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Text(
                        text = "Write sharper English in seconds.",
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = Color.White
                    )

                    Text(
                        text = "Fix grammar, analyze tricky sentences, scan text from photos, and build your vocabulary.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color.White.copy(alpha = 0.82f)
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Fix Grammar Now",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1B4B)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color(0xFF1E1B4B),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Section Label
        item {
            Text(
                text = "Workspace",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Bento Grid Row 1: Grammar + Sentences
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoFeatureCard(
                    title = "Grammar",
                    subtitle = "Instant AI corrections & explanations",
                    badge = "AI FIX",
                    icon = Icons.Rounded.AutoFixHigh,
                    accentColor = colors.grammarPurple,
                    onClick = { onNavigate(Routes.GRAMMAR) },
                    modifier = Modifier.weight(1f)
                )
                BentoFeatureCard(
                    title = "Sentences",
                    subtitle = "Break down patterns & save notes",
                    badge = "STUDY",
                    icon = Icons.AutoMirrored.Rounded.Article,
                    accentColor = colors.success,
                    onClick = { onNavigate(Routes.SENTENCES) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Bento Grid Row 2: Image Scan + Learn Words
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoFeatureCard(
                    title = "Image Scan",
                    subtitle = "Translate & explain text in photos",
                    badge = "VISION",
                    icon = Icons.Rounded.Image,
                    accentColor = colors.primary,
                    onClick = { onNavigate(Routes.IMAGE) },
                    modifier = Modifier.weight(1f)
                )
                BentoFeatureCard(
                    title = "Vocabulary",
                    subtitle = "Definitions, audio & examples",
                    badge = "WORDS",
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    accentColor = colors.accentIndigo,
                    onClick = { onNavigateLearn(LearnTab.WORDS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Wide Bento Card: AI Quiz
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onNavigateLearn(LearnTab.QUIZ) },
                shape = RoundedCornerShape(22.dp),
                color = colors.card,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(colors.quizAccent.copy(alpha = 0.16f))
                            .border(1.dp, colors.quizAccent.copy(alpha = 0.3f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = "Quiz",
                            tint = colors.quizAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Vocabulary Quiz",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StudioBadge(text = "INTERACTIVE", accentColor = colors.quizAccent)
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Challenge yourself with AI-generated questions",
                            fontSize = 13.sp,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Pro Tip Banner
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.primary.copy(alpha = 0.08f))
                    .border(1.dp, colors.primary.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Quick Tip",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                    Text(
                        text = "Highlight text in any app and tap \"Fix Grammar\" to correct and replace it directly.",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoFeatureCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalGrammarColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.card,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                StudioBadge(text = badge, accentColor = accentColor)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
