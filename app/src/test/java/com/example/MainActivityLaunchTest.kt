package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.remote.AuthManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityLaunchesAndDisplaysUsernameLogin() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_username_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("auth_password_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("auth_submit_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun switchingToCreateAccountShowsConfirmPasswordAndValidatesMismatch() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_mode_create_tab")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_confirm_password_input")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("auth_username_input").performTextInput("rahim_studio")
        composeRule.onNodeWithTag("auth_password_input").performTextInput("secret123")
        composeRule.onNodeWithTag("auth_confirm_password_input").performTextInput("different123")
        composeRule.onNodeWithTag("auth_submit_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_error_banner")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun authManagerNormalizesUsernamesAndEmails() {
        val manager = AuthManager(RuntimeEnvironment.getApplication())
        assertEquals("srgamer96@users.vocalis.app", manager.resolveAuthEmail("  SRGamer96  "))
        assertEquals("user@example.com", manager.resolveAuthEmail("User@Example.com"))
        assertNull(manager.resolveAuthEmail("ab"))
        assertNull(manager.resolveAuthEmail("bad user name"))
    }
}
