package com.arvian.jelajahkota.feature.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OnboardingScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun onboardingScreen_stepsThroughNextAndShowsAuthButtonsOnlyOnFinalSlide() {
        var skipClicked = false
        var signInClicked = false
        var signUpClicked = false

        composeTestRule.setContent {
            JelajahKotaTheme {
                OnboardingScreen(
                    onSkipClick = { skipClicked = true },
                    onSignInClick = { signInClicked = true },
                    onSignUpClick = { signUpClicked = true }
                )
            }
        }

        // Slide 1: shows Lewati + Selanjutnya; Masuk & Daftar Akun are hidden until the final slide
        composeTestRule.onNodeWithText("Lewati").assertIsDisplayed()
        composeTestRule.onNodeWithText("Jelajahi Destinasi Sudut").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kotamu!").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Halaman 1 dari 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Selanjutnya").assertIsDisplayed()
        composeTestRule.onNodeWithText("Masuk").assertDoesNotExist()
        composeTestRule.onNodeWithText("Daftar Akun").assertDoesNotExist()

        // Skip action invokes onSkipClick (routes to Sign-In)
        composeTestRule.onNodeWithText("Lewati").performClick()
        assertTrue(skipClicked)

        // Step through Slide 1 -> Slide 2 -> Slide 3 via Selanjutnya
        composeTestRule.onNodeWithText("Selanjutnya").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Halaman 2 dari 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Selanjutnya").assertIsDisplayed()

        composeTestRule.onNodeWithText("Selanjutnya").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Halaman 3 dari 3").assertIsDisplayed()

        // Final slide reveals Masuk & Daftar Akun and hides Selanjutnya & Lewati
        composeTestRule.onNodeWithText("Selanjutnya").assertDoesNotExist()
        composeTestRule.onNodeWithText("Lewati").assertDoesNotExist()
        composeTestRule.onNodeWithText("Masuk").assertIsDisplayed().performClick()
        assertTrue(signInClicked)

        composeTestRule.onNodeWithText("Daftar Akun").assertIsDisplayed().performClick()
        assertTrue(signUpClicked)
    }
}
