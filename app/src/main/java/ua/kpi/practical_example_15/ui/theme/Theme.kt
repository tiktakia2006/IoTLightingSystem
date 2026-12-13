package ua.kpi.practical_example_15.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import ua.kpi.common.ui.theme.IotTheme

@Composable
fun Practical_Example_15Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    IotTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}
