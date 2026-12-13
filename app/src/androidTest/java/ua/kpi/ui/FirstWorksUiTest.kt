package ua.kpi.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.practical_example_1.composables.LightingAppLevel1
import ua.kpi.practical_example_1.composables.LightingAppLevel2
import ua.kpi.practical_example_1.composables.LightingAppLevel3
import ua.kpi.practical_example_1.ui.theme.Practical_Example_1Theme
import ua.kpi.practical_example_3.composables.BasicEnergyApp
import ua.kpi.practical_example_3.ui.theme.Practical_Example_3Theme

@RunWith(AndroidJUnit4::class)
class FirstWorksUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun levelOneShowsTheGreetingAndButton() {
        rule.setContent { Practical_Example_1Theme { LightingAppLevel1() } }
        rule.onNodeWithText("Hello IoT Lighting").assertIsDisplayed()
        rule.onNodeWithText("Оновити дані").assertIsDisplayed()
    }

    @Test
    fun levelTwoKeepsWorkingAfterAClick() {
        rule.setContent { Practical_Example_1Theme { LightingAppLevel2() } }
        rule.onNodeWithText("Оновити дані").performClick()
        rule.onNodeWithText("Оновити дані").assertIsDisplayed()
    }

    @Test
    fun levelThreeShowsBrightnessAndPower() {
        rule.setContent { Practical_Example_1Theme { LightingAppLevel3() } }
        rule.onNodeWithText("Яскравість:", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Потужність:", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Оновити дані").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Яскравість:", substring = true).assertIsDisplayed()
    }

    @Test
    fun energyScreenUpdatesTheForecast() {
        rule.setContent { Practical_Example_3Theme { BasicEnergyApp() } }
        rule.onNodeWithText("Поточна потужність: 0 Вт").assertIsDisplayed()
        rule.onNodeWithText("Оновити прогноз").performClick()
        rule.onNodeWithText("Прогнозована потужність: 40 Вт").assertIsDisplayed()
    }
}
