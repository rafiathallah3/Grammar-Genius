package com.dombagaming.grammargenius.ui.screens.words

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dombagaming.grammargenius.data.model.Difficulty
import com.dombagaming.grammargenius.data.model.Word
import com.dombagaming.grammargenius.data.model.WordSource
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors
import com.dombagaming.grammargenius.util.PronunciationPlayer

@Composable
fun WordsScreen(viewModel: WordsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalGrammarColors.current
    val context = LocalContext.current

    val player = remember { PronunciationPlayer(context) }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    fun difficultyColor(difficulty: Difficulty): Color = when (difficulty) {
        Difficulty.BEGINNER -> colors.success
        Difficulty.INTERMEDIATE -> colors.warning
        Difficulty.ADVANCED -> colors.error
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column {
                    Text(
                        text = "Vocabulary",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Expand your word power",
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }

        // Search bar
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChanged,
                placeholder = { Text("Search words...", color = colors.textSecondary) },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary)
                },
                trailingIcon = {
                    when {
                        state.searching -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary
                        )
                        state.query.isNotBlank() -> IconButton(onClick = viewModel::refreshDictionary) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.border,
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Ask AI to define button
        if (state.query.isNotBlank() && !state.searching) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.primary.copy(alpha = 0.12f))
                            .clickable { viewModel.askAiDefinition() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Ask AI to define \"${state.query.trim()}\"",
                            color = colors.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Difficulty Filter
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.difficultyFilter == null,
                        onClick = { viewModel.selectDifficulty(null) },
                        label = { Text("All") }
                    )
                }
                items(Difficulty.entries) { diff ->
                    FilterChip(
                        selected = state.difficultyFilter == diff,
                        onClick = { viewModel.selectDifficulty(diff) },
                        label = { Text(diff.label.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        // Error card
        state.error?.let { err ->
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.error.copy(alpha = 0.12f))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(err, color = colors.error, fontSize = 13.sp)
                }
            }
        }

        // Word items
        val words = state.visibleWords
        if (words.isEmpty() && !state.searching) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (state.query.isNotBlank()) "No definitions found." else "No words to show.",
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            items(words, key = { it.id }) { word ->
                val diffColor = difficultyColor(word.difficulty)
                if (word.source == WordSource.AI) {
                    AiWordCard(
                        word = word,
                        diffColor = diffColor,
                        onSpeak = { player.speak(word.word, word.audioUrl) }
                    )
                } else {
                    StandardWordCard(
                        word = word,
                        diffColor = diffColor,
                        isExpanded = state.expandedId == word.id,
                        onToggle = { viewModel.toggleExpand(word.id) },
                        onSpeak = { player.speak(word.word, word.audioUrl) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AiWordCard(
    word: Word,
    diffColor: Color,
    onSpeak: () -> Unit
) {
    val colors = LocalGrammarColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.primary.copy(alpha = 0.12f))
            .border(1.dp, colors.primary.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "AI GENERATED DEFINITION",
                color = colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.card,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = word.word,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        IconButton(onClick = onSpeak, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Pronounce ${word.word}",
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(diffColor.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = word.difficulty.label.uppercase(),
                                color = diffColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = word.partOfSpeech,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            color = colors.textSecondary
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = colors.border.copy(alpha = 0.5f)
                )
                Text(
                    text = word.definition,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.textPrimary
                )
                if (word.example.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "EXAMPLE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "\"${word.example}\"",
                            fontSize = 14.sp,
                            fontStyle = FontStyle.Italic,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandardWordCard(
    word: Word,
    diffColor: Color,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onSpeak: () -> Unit
) {
    val colors = LocalGrammarColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.card,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isExpanded) 2.dp else 1.dp,
                color = if (isExpanded) colors.primary else colors.border.copy(alpha = 0.4f),
                shape = RoundedCornerShape(20.dp)
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable { onToggle() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = word.word,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        if (word.source == WordSource.DICTIONARY) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = "Dictionary",
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onSpeak, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Pronounce ${word.word}",
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (!word.phonetic.isNullOrBlank()) {
                        Text(
                            text = word.phonetic,
                            fontSize = 13.sp,
                            fontStyle = FontStyle.Italic,
                            color = colors.textSecondary
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(diffColor.copy(alpha = 0.15f))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = word.difficulty.label.uppercase(),
                            color = diffColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = word.partOfSpeech,
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        color = colors.textSecondary
                    )
                }
            }

            if (isExpanded) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colors.border.copy(alpha = 0.5f)
                )
                Text(
                    text = word.definition,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.textPrimary
                )
                if (word.example.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "EXAMPLE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "\"${word.example}\"",
                            fontSize = 14.sp,
                            fontStyle = FontStyle.Italic,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}
