package ua.kpi.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.launcher.LauncherScreen
import ua.kpi.practical_example_5.ui.theme.Practical_Example_5Theme

@RunWith(AndroidJUnit4::class)
class LauncherUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun launcherListsTheFirstAndLastPracticalWork() {
        rule.setContent { Practical_Example_5Theme { LauncherScreen() } }
        rule.onNodeWithText("ПЗ №1 - Перші екрани").assertIsDisplayed()
        rule.onNodeWithText("ПЗ №27 - Реліз і презентація").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun everyNumberedWorkAppearsExactlyOnce() {
        rule.setContent { Practical_Example_5Theme { LauncherScreen() } }
        for (number in 1..27) {
            rule.onAllNodesWithText("ПЗ №$number - ", substring = true).assertCountEquals(1)
        }
    }
}
