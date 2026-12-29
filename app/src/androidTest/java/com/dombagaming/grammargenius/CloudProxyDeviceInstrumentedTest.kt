package com.dombagaming.grammargenius

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end on-device UI instrumented test running against the live local Cloudflare Worker proxy
 * (tunneled over USB via `adb reverse tcp:8787 tcp:8787`).
 */
@RunWith(AndroidJUnit4::class)
class CloudProxyDeviceInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun endToEndCloudProxyGrammarAndSettingsFlow() {
        // 1. Wait for Home screen & live credit pill ("5 cr") to load from the Cloud Proxy
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule
                .onAllNodesWithText("cr", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // Open the Credits & Rewards bottom sheet from the Home credit pill
        composeRule.onNode(hasText("cr", substring = true)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Free AI Credits", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Watch Short Ad", substring = true).assertIsDisplayed()

        // Navigate directly from sheet to Settings via BYOK button
        composeRule.onNodeWithText("Or Use Your Own Gemini API Key", substring = true).performClick()

        // 2. Verify Settings Hybrid AI Provider Mode card
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("AI Provider Mode")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Free Cloud (Ad-Supported)").assertIsDisplayed()
        composeRule.onNodeWithText("Own Gemini API Key").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Gemini API Key")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        // Switch back to Free Cloud (Ad-Supported) and return to Home
        composeRule.onNodeWithText("Free Cloud (Ad-Supported)").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        // 3. Grammar correction via Cloud Proxy (5 -> 4 credits)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Fix Grammar Now")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Fix Grammar Now").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Grammar Corrector")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("She don't goes to school yesterday")
        composeRule.onNodeWithText("Fix Grammar").performClick()

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule
                .onAllNodesWithText("She didn't go to school yesterday.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("She didn't go to school yesterday.").assertIsDisplayed()
        composeRule.onNodeWithText("Changes Made (1)").performScrollTo().assertIsDisplayed()

        // 4. Sentence analysis via Cloud Proxy (4 -> 3 credits)
        composeRule.onNodeWithText("Sentences").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Type a sentence to analyze...", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("Had I known earlier, I would have stayed.")
        composeRule.onNodeWithContentDescription("Analyze").performClick()

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule
                .onAllNodesWithText("Sentence Structure", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Sentence Structure", substring = true).assertIsDisplayed()

        // 5. Quiz generation via Cloud Proxy (3 -> 2 credits)
        composeRule.onNodeWithText("Learn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Quiz")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Quiz").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Start Quiz")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Start Quiz").performClick()

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule
                .onAllNodesWithText("Check Answer")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Check Answer").assertIsDisplayed()

        // 6. Verify Home pill now reflects decremented credits ("2 cr"), then drain to 0 and verify 402 sheet
        composeRule.onNodeWithText("Home").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("2 cr")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("2 cr").assertIsDisplayed()

        // Spend final 2 credits on Grammar, then trigger HTTP 402 Out of Credits sheet
        composeRule.onNodeWithText("Fix Grammar Now").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Fix Grammar")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        // Call 1 (2 -> 1)
        composeRule.onNodeWithText("Fix Grammar").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule
                .onAllNodesWithText("She didn't go to school yesterday.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        // Call 2 (1 -> 0)
        composeRule.onNodeWithText("Fix Grammar").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule
                .onAllNodesWithText("She didn't go to school yesterday.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        // Call 3 (0 credits -> HTTP 402 -> Out of AI Credits bottom sheet pops up!)
        composeRule.onNodeWithText("Fix Grammar").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule
                .onAllNodesWithText("Out of AI Credits")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Out of AI Credits").assertIsDisplayed()
        composeRule.onNodeWithText("Watch Short Ad (+10 Credits)").assertIsDisplayed()

        // 7. Claim simulated debug ad reward (+10 credits) right from the 402 recovery sheet
        composeRule.onNodeWithText("Debug: Simulate Ad Reward (+10 cr)").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule
                .onAllNodesWithText("Balance: 10 credits.", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Balance: 10 credits.", substring = true).assertIsDisplayed()
    }
}
