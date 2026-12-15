package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.ui.components.PronunciationFeedbackCard
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.PronunciationResult
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun pronunciation_feedback_card_renders() {
    composeTestRule.setContent {
      MyApplicationTheme {
        PronunciationFeedbackCard(
          result = PronunciationResult(
            targetText = "Buongiorno",
            spokenText = "Buongiorno",
            similarityPercent = 100,
            isPassed = true,
            feedback = "Pronúncia excelente!"
          ),
          onRetry = {},
          onRegisterSrs = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("pronunciation_feedback_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pronunciation_save_srs_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pronunciation_feedback_card")
      .captureRoboImage(filePath = "src/test/screenshots/pronunciation_feedback.png")
  }
}
