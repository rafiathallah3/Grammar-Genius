package com.dombagaming.grammargenius.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dombagaming.grammargenius.BuildConfig
import com.dombagaming.grammargenius.data.model.AiAccessMode
import com.dombagaming.grammargenius.data.model.CreditBalance
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors

@Composable
fun CreditBadgePill(
    aiAccessMode: AiAccessMode,
    balance: CreditBalance?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalGrammarColors.current
    val isByok = aiAccessMode == AiAccessMode.BYOK
    val accent = when {
        isByok -> colors.grammarPurple
        (balance?.totalCredits ?: 5) <= 1 -> colors.error
        else -> colors.primary
    }
    val label = when {
        isByok -> "Own Key"
        balance != null -> "${balance.totalCredits} cr"
        else -> "Free AI"
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (isByok) Icons.Rounded.Key else Icons.Rounded.Bolt,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditsAndRewardsSheet(
    balance: CreditBalance?,
    isOutOfCreditsPrompt: Boolean,
    requiredCredits: Int?,
    loadingAd: Boolean,
    statusMessage: String?,
    onWatchAd: () -> Unit,
    onSimulateDebugReward: (() -> Unit)? = null,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalGrammarColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveBalance = balance ?: CreditBalance()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                            .clip(RoundedCornerShape(13.dp))
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isOutOfCreditsPrompt) "Out of AI Credits" else "Free AI Credits",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isOutOfCreditsPrompt && requiredCredits != null) {
                                "This action needs $requiredCredits credit${if (requiredCredits > 1) "s" else ""}"
                            } else {
                                "Ad-supported cloud AI — no API key needed"
                            },
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                    }
                }
                TextButton(onClick = onRefresh, enabled = !loadingAd) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh balance",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Balance Breakdown Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.background)
                    .border(1.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CreditStatColumn(
                    label = "Total",
                    value = "${effectiveBalance.totalCredits}",
                    accent = colors.primary
                )
                CreditStatColumn(
                    label = "Daily Free",
                    value = "${effectiveBalance.dailyCredits}/${effectiveBalance.dailyLimit}",
                    accent = colors.success
                )
                CreditStatColumn(
                    label = "Ad Bonus",
                    value = "${effectiveBalance.bonusCredits}",
                    accent = colors.grammarPurple
                )
                CreditStatColumn(
                    label = "Ads Today",
                    value = "${effectiveBalance.adsWatchedToday}/${effectiveBalance.maxAdsPerDay}",
                    accent = colors.textPrimary
                )
            }

            Text(
                text = "Costs: 1 credit for Grammar, Sentence, Word, or Quiz • 2 credits for Photo Scan. Daily free credits reset at UTC midnight.",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.textSecondary
            )

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
            }

            // Primary CTA: Watch Rewarded Ad
            Button(
                onClick = onWatchAd,
                enabled = !loadingAd && effectiveBalance.canWatchMoreAdsToday,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (loadingAd) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Loading Rewarded Ad...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (effectiveBalance.canWatchMoreAdsToday) {
                            "Watch Short Ad (+${effectiveBalance.rewardPerAd} Credits)"
                        } else {
                            "Daily Ad Limit Reached"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Secondary CTA: Switch to BYOK
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Or Use Your Own Gemini API Key (Unlimited)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (BuildConfig.DEBUG) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Debug build: using Google official test rewarded ads & local dev proxy bypass.",
                        fontSize = 11.sp,
                        color = colors.textSecondary.copy(alpha = 0.75f)
                    )
                    if (onSimulateDebugReward != null && effectiveBalance.canWatchMoreAdsToday) {
                        TextButton(
                            onClick = onSimulateDebugReward,
                            enabled = !loadingAd
                        ) {
                            Text(
                                text = "Debug: Simulate Ad Reward (+${effectiveBalance.rewardPerAd} cr)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditStatColumn(
    label: String,
    value: String,
    accent: Color
) {
    val colors = LocalGrammarColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = colors.textSecondary
        )
    }
}
