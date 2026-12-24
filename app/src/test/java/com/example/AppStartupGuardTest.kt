package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AppLanguage
import com.example.data.remote.FirestoreProvider
import com.example.ui.auth.FirebaseConfigMissingScreen
import com.example.ui.theme.DesiRideTheme
import com.example.util.AppCheckInitializer
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppStartupGuardTest {

  @get:Rule val composeTestRule = createComposeRule()

  @After
  fun tearDown() {
    FirestoreProvider.overrideFirebaseInitializedForTest = null
  }

  @Test
  fun `FirebaseConfigMissingScreen renders bilingual guidance and toggles Hindi and English`() {
    var language by mutableStateOf(AppLanguage.HINDI)

    composeTestRule.setContent {
      DesiRideTheme {
        FirebaseConfigMissingScreen(
          language = language,
          onToggleLanguage = {
            language =
              if (language == AppLanguage.HINDI) AppLanguage.ENGLISH else AppLanguage.HINDI
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("firebase_config_missing_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Firebase कॉन्फ़िगरेशन अधूरा है").assertIsDisplayed()
    composeTestRule.onNodeWithText("पैकेज ID: ${BuildConfig.APPLICATION_ID}").assertIsDisplayed()

    composeTestRule.onNodeWithTag("language_toggle_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Firebase configuration missing").assertIsDisplayed()
    composeTestRule.onNodeWithText("Package ID: ${BuildConfig.APPLICATION_ID}").assertIsDisplayed()
  }

  @Test
  fun `MainActivity launches cleanly into FirebaseConfigMissingScreen when Firebase is uninitialized`() {
    val context = RuntimeEnvironment.getApplication()
    FirestoreProvider.overrideFirebaseInitializedForTest = false

    assertFalse(FirestoreProvider.isFirebaseInitialized(context))
    AppCheckInitializer.initializeSafely(context)

    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertFalse(activity.isFinishing)
    controller.pause().stop().destroy()
  }
}
