package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityLaunchesDirectlyIntoStudio() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_api_key_bar")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("studio_script_editor")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("studio_generate_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun apiKeyQuickModalOpensFromStudioBar() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_api_key_bar")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_api_key_input")
            .assertIsDisplayed()
            .performTextInput("AIzaTestDemoKey123456")
        composeRule.onNodeWithTag("dialog_save_api_key_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
    }
}
