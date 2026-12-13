package ua.kpi.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.practical_example_27.composables.AdvancedPresentationApp
import ua.kpi.practical_example_27.composables.BasicBuildInfoScreen
import ua.kpi.practical_example_27.composables.MediumReleaseScreen
import ua.kpi.practical_example_27.ui.theme.Practical_Example_27Theme

@RunWith(AndroidJUnit4::class)
class ReleaseScreensUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun buildInfoShowsTheApplicationCard() {
        rule.setContent { Practical_Example_27Theme { BasicBuildInfoScreen() } }
        rule.onNodeWithText("Про застосунок").assertIsDisplayed()
        rule.onNodeWithText("Код версії").assertIsDisplayed()
    }

    @Test
    fun releaseScreenShowsReadinessAndChecks() {
        rule.setContent { Practical_Example_27Theme { MediumReleaseScreen() } }
        rule.onNodeWithTag("release_readiness").assertIsDisplayed()
        rule.onNodeWithText("Перевірки перед публікацією").assertIsDisplayed()
        rule.onNodeWithTag("release_row_build.target").assertExists()
    }

    @Test
    fun selfCheckRunsAndUpdatesTheRow() {
        rule.setContent { Practical_Example_27Theme { MediumReleaseScreen() } }
        rule.onNodeWithTag("release_run_selfcheck").assertIsEnabled().performClick()
        rule.waitUntil(timeoutMillis = 30_000) {
            rule.onAllNodesWithText("ще не запускали", substring = true).fetchSemanticsNodes().isEmpty()
        }
        rule.onAllNodesWithText("ще не запускали", substring = true).assertCountEquals(0)
    }

    @Test
    fun presentationPagesForwardAndBack() {
        rule.setContent { Practical_Example_27Theme { AdvancedPresentationApp() } }
        rule.onNodeWithText("Система освітлення з IoT").assertIsDisplayed()
        rule.onNodeWithTag("presentation_next").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Проблема та мета").assertIsDisplayed()
        rule.onNodeWithTag("presentation_prev").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Система освітлення з IoT").assertIsDisplayed()
    }
}
