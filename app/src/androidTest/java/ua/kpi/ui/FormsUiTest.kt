package ua.kpi.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.practical_example_4.composables.BasicLoginScreen
import ua.kpi.practical_example_4.ui.theme.Practical_Example_4Theme
import ua.kpi.practical_example_6.composables.BasicFormScreen
import ua.kpi.practical_example_6.ui.theme.Practical_Example_6Theme

@RunWith(AndroidJUnit4::class)
class FormsUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun loginRequiresBothFields() {
        rule.setContent { Practical_Example_4Theme { BasicLoginScreen() } }
        rule.onNodeWithText("Увійти").performClick()
        rule.onNodeWithText("Заповніть усі поля").assertIsDisplayed()
    }

    @Test
    fun loginAcceptsFilledFields() {
        rule.setContent { Practical_Example_4Theme { BasicLoginScreen() } }
        rule.onNodeWithText("Логін").performTextInput("operator")
        rule.onNodeWithText("Пароль").performTextInput("secret1")
        rule.onNodeWithText("Увійти").performClick()
        rule.onNodeWithText("Дані входу введено коректно").assertIsDisplayed()
    }

    @Test
    fun lampFormRejectsEmptyInputAndAcceptsValidInput() {
        rule.setContent { Practical_Example_6Theme { BasicFormScreen() } }
        rule.onNodeWithText("Додати").performClick()
        rule.onNodeWithText("Заповніть усі поля").assertIsDisplayed()

        rule.onNodeWithText("Назва світильника").performTextInput("Вхід")
        rule.onNodeWithText("Потужність, Вт").performTextInput("40")
        rule.onNodeWithText("Додати").performClick()
        rule.onNodeWithText("Світильник «Вхід» додано").assertIsDisplayed()
    }
}
