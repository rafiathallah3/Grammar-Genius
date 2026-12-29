package com.dombagaming.grammargenius.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dombagaming.grammargenius.BuildConfig
import com.dombagaming.grammargenius.data.model.AiAccessMode
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.ThemeMode
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    isPrivacyOptionsRequired: Boolean = false,
    onOpenAdPrivacyOptions: () -> Unit = {},
    onOpenCreditsSheet: () -> Unit = {},
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val creditBalance by viewModel.creditBalance.collectAsStateWithLifecycle()
    val colors = LocalGrammarColors.current
    val context = LocalContext.current

    var apiKeyInput by remember { mutableStateOf("") }
    var proxyUrlInput by remember { mutableStateOf("") }
    var isMasked by remember { mutableStateOf(true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(settings.apiKey) {
        if (apiKeyInput.isEmpty() && settings.apiKey.isNotEmpty()) {
            apiKeyInput = settings.apiKey
        }
    }

    LaunchedEffect(settings.proxyBaseUrlOverride) {
        if (proxyUrlInput.isEmpty() && settings.proxyBaseUrlOverride.isNotEmpty()) {
            proxyUrlInput = settings.proxyBaseUrlOverride
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete API Key") },
            text = { Text("Are you sure you want to delete the stored Gemini API key?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteApiKey {
                            apiKeyInput = ""
                            Toast.makeText(context, "API key deleted", Toast.LENGTH_SHORT).show()
                        }
                        showDeleteConfirm = false
                    }
                ) {
                    Text("Delete", color = colors.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header with Back button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.card)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary
                )
            }
            Column {
                Text(
                    text = "Settings",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary
                )
                Text(
                    text = "Manage your preferences",
                    fontSize = 14.sp,
                    color = colors.textSecondary
                )
            }
        }

        // AI Provider Mode Card (Hybrid: Ad-Supported Cloud Proxy default + optional BYOK)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            "AI Provider Mode",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Text(
                            "Use free ad-supported credits or your own Gemini key",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiAccessMode.entries.forEach { mode ->
                        SelectablePill(
                            label = mode.label,
                            selected = settings.aiAccessMode == mode,
                            onClick = { viewModel.selectAiAccessMode(mode) }
                        )
                    }
                }

                if (settings.aiAccessMode == AiAccessMode.CLOUD_PROXY) {
                    val total = creditBalance?.totalCredits
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.background)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (total != null) "$total credits available" else "Free Cloud Ready (5 daily credits)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            }
                            Text(
                                text = "Refresh",
                                color = colors.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { viewModel.refreshCredits() }
                            )
                        }
                        Text(
                            text = "No API key needed. Get 5 free daily credits, and watch a short ad anytime for +10 bonus credits.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = colors.textSecondary
                        )
                        Button(
                            onClick = onOpenCreditsSheet,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Manage Credits & Watch Ad", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }

                    if (BuildConfig.DEBUG) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.background)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Debug Proxy URL Override",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                            OutlinedTextField(
                                value = proxyUrlInput,
                                onValueChange = { proxyUrlInput = it },
                                placeholder = {
                                    Text(BuildConfig.CLOUD_PROXY_BASE_URL, color = colors.textSecondary, fontSize = 12.sp)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    viewModel.saveProxyBaseUrlOverride(proxyUrlInput) {
                                        Toast.makeText(context, "Proxy URL updated", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Debug Proxy URL", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // BYOK API Key & Model Cards (shown when Own Gemini API Key mode is selected)
        if (settings.aiAccessMode == AiAccessMode.BYOK) {
        // API Key Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                    Text("Gemini API Key", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }

                Text(
                    text = "Required for AI features. Stored privately on your device.",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    placeholder = { Text("Enter API Key...", color = colors.textSecondary) },
                    singleLine = true,
                    visualTransformation = if (isMasked) PasswordVisualTransformation() else VisualTransformation.None,
                    trailingIcon = {
                        IconButton(onClick = { isMasked = !isMasked }) {
                            Icon(
                                imageVector = if (isMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (isMasked) "Show key" else "Hide key"
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.background,
                        unfocusedContainerColor = colors.background,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (apiKeyInput.isNotBlank()) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.error.copy(alpha = 0.12f))
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete key", tint = colors.error)
                        }
                    }
                    Button(
                        onClick = {
                            if (apiKeyInput.isBlank()) {
                                Toast.makeText(context, "Please enter a valid API key", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.saveApiKey(apiKeyInput) {
                                    Toast.makeText(context, "API key saved!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text("Save Key", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.background)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Need a key?", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.textPrimary)
                    Text("Get your free API key from Google AI Studio.", fontSize = 12.sp, color = colors.textSecondary)
                    Text(
                        text = "Get API Key ->",
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                                )
                            }
                        }
                    )
                }
            }
        }

        // Gemini Model Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.grammarPurple.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.grammarPurple, modifier = Modifier.size(20.dp))
                    }
                    Text("Gemini Model", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppSettings.AVAILABLE_MODELS.forEach { model ->
                        val selected = settings.geminiModel == model
                        SelectablePill(
                            label = model,
                            selected = selected,
                            onClick = { viewModel.selectGeminiModel(model) }
                        )
                    }
                }
            }
        }
        }

        // Translation Language Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.textSecondary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                    }
                    Text("Translation Language", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }

                Text(
                    text = "Used for sentence analysis and image translations.",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppSettings.SUPPORTED_LANGUAGES.forEach { lang ->
                        SelectablePill(
                            label = lang,
                            selected = settings.translationLanguage == lang,
                            onClick = { viewModel.selectTranslationLanguage(lang) }
                        )
                    }
                }
            }
        }

        // Appearance / Theme Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                    Text("Appearance", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        SelectablePill(
                            label = mode.label,
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.selectThemeMode(mode) }
                        )
                    }
                }
            }
        }

        // About Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.textSecondary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                    }
                    Text("About", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Version", color = colors.textSecondary, fontSize = 14.sp)
                    Text(BuildConfig.VERSION_NAME, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                HorizontalDivider(color = colors.border.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Platform", color = colors.textSecondary, fontSize = 14.sp)
                    Text("Native Kotlin / Compose", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                HorizontalDivider(color = colors.border.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL))
                                )
                            }
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Privacy Policy", color = colors.textSecondary, fontSize = 14.sp)
                    Text("View ->", color = colors.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                if (isPrivacyOptionsRequired) {
                    HorizontalDivider(color = colors.border.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAdPrivacyOptions)
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ad Privacy Settings", color = colors.textSecondary, fontSize = 14.sp)
                        Text("Manage ->", color = colors.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
                HorizontalDivider(color = colors.border.copy(alpha = 0.4f))
                Text(
                    text = "AI-generated corrections, translations, and explanations may occasionally contain mistakes. Always review important writing.",
                    color = colors.textSecondary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        Text(
            text = "Made with love by Rafi",
            color = colors.textSecondary.copy(alpha = 0.6f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        )
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalGrammarColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.primary else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) colors.primary else colors.border,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
