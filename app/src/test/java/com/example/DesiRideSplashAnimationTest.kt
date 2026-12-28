package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.ui.components.DesiRideSplashAnimation
import com.example.ui.theme.DesiRideTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DesiRideSplashAnimationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `splash animation types Desiride text and completes`() {
    var finished = false
    composeTestRule.mainClock.autoAdvance = false

    composeTestRule.setContent {
      DesiRideTheme {
        DesiRideSplashAnimation(onAnimationFinished = { finished = true })
      }
    }

    composeTestRule.onNodeWithTag("desiride_splash_screen").assertIsDisplayed()

    // Advance past fade-in (220ms) and first 4 characters ("Desi")
    composeTestRule.mainClock.advanceTimeBy(720L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("splash_text_desi").assertTextEquals("Desi")

    // Advance past remaining characters ("ride") + hold + fade-out
    composeTestRule.mainClock.advanceTimeBy(2000L)
    composeTestRule.waitForIdle()

    assertTrue(finished)
  }
}
