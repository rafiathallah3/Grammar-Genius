package com.dombagaming.grammargenius.ui.navigation

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dombagaming.grammargenius.IncomingAction
import com.dombagaming.grammargenius.ads.AdConsentManager
import com.dombagaming.grammargenius.ads.RewardedAdManager
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import com.dombagaming.grammargenius.ui.components.CreditsAndRewardsSheet
import kotlinx.coroutines.launch
import com.dombagaming.grammargenius.ui.screens.grammar.GrammarScreen
import com.dombagaming.grammargenius.ui.screens.grammar.GrammarViewModel
import com.dombagaming.grammargenius.ui.screens.home.HomeScreen
import com.dombagaming.grammargenius.ui.screens.image.ImageScreen
import com.dombagaming.grammargenius.ui.screens.image.ImageViewModel
import com.dombagaming.grammargenius.ui.screens.learn.LearnScreen
import com.dombagaming.grammargenius.ui.screens.learn.LearnTab
import com.dombagaming.grammargenius.ui.screens.quiz.QuizViewModel
import com.dombagaming.grammargenius.ui.screens.sentences.SentencesScreen
import com.dombagaming.grammargenius.ui.screens.sentences.SentencesViewModel
import com.dombagaming.grammargenius.ui.screens.settings.SettingsScreen
import com.dombagaming.grammargenius.ui.screens.settings.SettingsViewModel
import com.dombagaming.grammargenius.ui.screens.words.WordsViewModel
import com.dombagaming.grammargenius.ui.theme.LocalGrammarColors

object Routes {
    const val HOME = "home"
    const val GRAMMAR = "grammar"
    const val SENTENCES = "sentences"
    const val IMAGE = "image"
    const val LEARN = "learn"
    const val SETTINGS = "settings"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Rounded.Home),
    BottomTab(Routes.GRAMMAR, "Grammar", Icons.Rounded.AutoFixHigh),
    BottomTab(Routes.SENTENCES, "Sentences", Icons.AutoMirrored.Rounded.Article),
    BottomTab(Routes.IMAGE, "Image", Icons.Rounded.Image),
    BottomTab(Routes.LEARN, "Learn", Icons.Rounded.School)
)

private val tabIndexByRoute = bottomTabs.mapIndexed { idx, tab -> tab.route to idx }.toMap()

private const val SLIDE_DURATION_MS = 180

@Composable
fun GrammarGeniusNavHost(
    repository: GrammarRepository,
    adConsentManager: AdConsentManager,
    rewardedAdManager: RewardedAdManager,
    activity: Activity,
    incomingAction: IncomingAction?,
    onConsumeIncomingAction: (Long) -> Unit,
    onReplaceProcessText: (String) -> Unit
) {
    val navController = rememberNavController()
    val colors = LocalGrammarColors.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    var selectedLearnTab by rememberSaveable { mutableStateOf(LearnTab.WORDS) }
    val scope = rememberCoroutineScope()

    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val creditBalance by repository.creditBalanceFlow.collectAsStateWithLifecycle()
    val isPrivacyOptionsRequired by adConsentManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()

    var showCreditsSheet by remember { mutableStateOf(false) }
    var isOutOfCreditsPrompt by remember { mutableStateOf(false) }
    var requiredCreditsForPrompt by remember { mutableStateOf<Int?>(null) }
    var loadingRewardedAd by remember { mutableStateOf(false) }
    var rewardStatusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repository) {
        repository.outOfCreditsEvents.collect { event ->
            isOutOfCreditsPrompt = true
            requiredCreditsForPrompt = event.requiredCredits
            rewardStatusMessage = null
            showCreditsSheet = true
        }
    }

    fun openCreditsSheet() {
        isOutOfCreditsPrompt = false
        requiredCreditsForPrompt = null
        rewardStatusMessage = null
        showCreditsSheet = true
        scope.launch {
            runCatching { repository.refreshCredits() }
        }
    }

    fun handleWatchRewardedAd() {
        if (loadingRewardedAd) return
        loadingRewardedAd = true
        rewardStatusMessage = null
        scope.launch {
            val deviceId = repository.getOrCreateDeviceId()
            rewardedAdManager.showRewardedAd(
                activity = activity,
                deviceId = deviceId,
                onRewardEarned = {
                    scope.launch {
                        rewardStatusMessage = "Verifying ad reward..."
                        runCatching { repository.syncCreditsAfterRewardedAd() }
                            .onSuccess { updated ->
                                loadingRewardedAd = false
                                isOutOfCreditsPrompt = false
                                rewardStatusMessage = "Credits updated! Balance: ${updated.totalCredits} credits."
                            }
                            .onFailure { err ->
                                loadingRewardedAd = false
                                rewardStatusMessage = err.message ?: "Reward completed; tap refresh in a moment."
                            }
                    }
                },
                onError = { message ->
                    loadingRewardedAd = false
                    rewardStatusMessage = message
                }
            )
        }
    }

    val factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
            GrammarViewModel::class.java -> GrammarViewModel(repository) as T
            SentencesViewModel::class.java -> SentencesViewModel(repository) as T
            WordsViewModel::class.java -> WordsViewModel(repository) as T
            QuizViewModel::class.java -> QuizViewModel(repository) as T
            ImageViewModel::class.java -> ImageViewModel(repository) as T
            SettingsViewModel::class.java -> SettingsViewModel(repository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }

    val grammarViewModel: GrammarViewModel = viewModel(factory = factory)
    val sentencesViewModel: SentencesViewModel = viewModel(factory = factory)
    val wordsViewModel: WordsViewModel = viewModel(factory = factory)
    val quizViewModel: QuizViewModel = viewModel(factory = factory)
    val imageViewModel: ImageViewModel = viewModel(factory = factory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

    fun navigateToTab(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(incomingAction?.requestId) {
        val action = incomingAction ?: return@LaunchedEffect
        when (action) {
            is IncomingAction.FixGrammar -> {
                grammarViewModel.onProcessTextReceived(action.text, action.canReplace)
                navigateToTab(Routes.GRAMMAR)
            }
            is IncomingAction.AnalyzeSentence -> {
                sentencesViewModel.onProcessTextReceived(action.text)
                navigateToTab(Routes.SENTENCES)
            }
            is IncomingAction.AnalyzeImage -> {
                imageViewModel.onSharedImageReceived(action.imageUri)
                navigateToTab(Routes.IMAGE)
            }
        }
        onConsumeIncomingAction(action.requestId)
    }

    val showBottomBar = currentRoute != Routes.SETTINGS
    val slideSpec = tween<IntOffset>(durationMillis = SLIDE_DURATION_MS, easing = FastOutSlowInEasing)

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            if (showBottomBar) {
                FloatingStudioNavBar(
                    currentRoute = currentRoute,
                    onSelectTab = { navigateToTab(it) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Directional 180ms slide transitions based on tab index, plus push/pop for Settings 20/12/2026 13:30
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                enterTransition = {
                    val fromIdx = tabIndexByRoute[initialState.destination.route]
                    val toIdx = tabIndexByRoute[targetState.destination.route]
                    when {
                        targetState.destination.route == Routes.SETTINGS ->
                            slideInHorizontally(slideSpec) { it }
                        initialState.destination.route == Routes.SETTINGS ->
                            slideInHorizontally(slideSpec) { -it / 3 }
                        fromIdx != null && toIdx != null && toIdx < fromIdx ->
                            slideInHorizontally(slideSpec) { -it }
                        else ->
                            slideInHorizontally(slideSpec) { it }
                    }
                },
                exitTransition = {
                    val fromIdx = tabIndexByRoute[initialState.destination.route]
                    val toIdx = tabIndexByRoute[targetState.destination.route]
                    when {
                        targetState.destination.route == Routes.SETTINGS ->
                            slideOutHorizontally(slideSpec) { -it / 3 }
                        initialState.destination.route == Routes.SETTINGS ->
                            slideOutHorizontally(slideSpec) { it }
                        fromIdx != null && toIdx != null && toIdx < fromIdx ->
                            slideOutHorizontally(slideSpec) { it / 3 }
                        else ->
                            slideOutHorizontally(slideSpec) { -it / 3 }
                    }
                },
                popEnterTransition = {
                    slideInHorizontally(slideSpec) { -it / 3 }
                },
                popExitTransition = {
                    slideOutHorizontally(slideSpec) { it }
                }
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        aiAccessMode = settings.aiAccessMode,
                        creditBalance = creditBalance,
                        onOpenCredits = {
                            if (settings.aiAccessMode == com.dombagaming.grammargenius.data.model.AiAccessMode.BYOK) {
                                navController.navigate(Routes.SETTINGS)
                            } else {
                                openCreditsSheet()
                            }
                        },
                        onNavigate = { route ->
                            if (route == Routes.SETTINGS) {
                                navController.navigate(Routes.SETTINGS)
                            } else {
                                navigateToTab(route)
                            }
                        },
                        onNavigateLearn = { tab ->
                            selectedLearnTab = tab
                            navigateToTab(Routes.LEARN)
                        }
                    )
                }
                composable(Routes.GRAMMAR) {
                    GrammarScreen(
                        viewModel = grammarViewModel,
                        onReplaceText = onReplaceProcessText
                    )
                }
                composable(Routes.SENTENCES) {
                    SentencesScreen(viewModel = sentencesViewModel)
                }
                composable(Routes.IMAGE) {
                    ImageScreen(viewModel = imageViewModel)
                }
                composable(Routes.LEARN) {
                    LearnScreen(
                        selectedTab = selectedLearnTab,
                        onSelectTab = { selectedLearnTab = it },
                        wordsViewModel = wordsViewModel,
                        quizViewModel = quizViewModel
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                        onOpenAdPrivacyOptions = {
                            adConsentManager.showPrivacyOptionsForm(activity)
                        },
                        onOpenCreditsSheet = { openCreditsSheet() },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            if (showCreditsSheet) {
                CreditsAndRewardsSheet(
                    balance = creditBalance,
                    isOutOfCreditsPrompt = isOutOfCreditsPrompt,
                    requiredCredits = requiredCreditsForPrompt,
                    loadingAd = loadingRewardedAd,
                    statusMessage = rewardStatusMessage,
                    onWatchAd = { handleWatchRewardedAd() },
                    onSimulateDebugReward = if (com.dombagaming.grammargenius.BuildConfig.DEBUG) {
                        {
                            if (!loadingRewardedAd) {
                                loadingRewardedAd = true
                                rewardStatusMessage = "Claiming debug ad reward..."
                                scope.launch {
                                    runCatching { repository.syncCreditsAfterRewardedAd() }
                                        .onSuccess { updated ->
                                            loadingRewardedAd = false
                                            isOutOfCreditsPrompt = false
                                            rewardStatusMessage = "Credits updated! Balance: ${updated.totalCredits} credits."
                                        }
                                        .onFailure { err ->
                                            loadingRewardedAd = false
                                            rewardStatusMessage = err.message ?: "Failed to claim debug reward."
                                        }
                                }
                            }
                        }
                    } else null,
                    onRefresh = {
                        scope.launch {
                            rewardStatusMessage = "Refreshing balance..."
                            runCatching { repository.refreshCredits() }
                                .onSuccess { updated ->
                                    rewardStatusMessage = updated?.let { "Balance: ${it.totalCredits} credits." }
                                }
                                .onFailure { err ->
                                    rewardStatusMessage = err.message ?: "Unable to refresh balance."
                                }
                        }
                    },
                    onOpenSettings = {
                        showCreditsSheet = false
                        if (currentRoute != Routes.SETTINGS) {
                            navController.navigate(Routes.SETTINGS)
                        }
                    },
                    onDismiss = { showCreditsSheet = false }
                )
            }
        }
    }
}

@Composable
private fun FloatingStudioNavBar(
    currentRoute: String?,
    onSelectTab: (String) -> Unit
) {
    val colors = LocalGrammarColors.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = colors.cardElevated,
            shadowElevation = if (colors.isDark) 10.dp else 8.dp,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = colors.border.copy(alpha = if (colors.isDark) 0.85f else 0.9f),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) colors.primary.copy(alpha = 0.16f) else Color.Transparent,
                        animationSpec = tween(150),
                        label = "NavPillColor"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) colors.primary else colors.textSecondary,
                        animationSpec = tween(150),
                        label = "NavContentColor"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(pillColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(tab.route) }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
