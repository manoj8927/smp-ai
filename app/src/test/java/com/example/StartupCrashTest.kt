package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression test for the splash-screen crash: the app is built without
 * google-services.json, so no FirebaseApp is initialized in Robolectric
 * either — exactly the production condition. Composing SmpAiStudioRoot()
 * used to throw IllegalStateException ("Default FirebaseApp is not
 * initialized in this process") from Firebase.auth during first
 * composition. It must instead show the Auth Gate so the user can
 * continue as a guest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartupCrashTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `root composes auth gate in guest mode without firebase configured`() {
        composeTestRule.setContent {
            SmpAiStudioRoot()
        }
        composeTestRule.waitUntil(timeoutMillis = 15_000L) {
            composeTestRule.onAllNodesWithTag("guest_mode_button")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("SMP AI Studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("guest_mode_button").assertIsDisplayed()
    }
}
