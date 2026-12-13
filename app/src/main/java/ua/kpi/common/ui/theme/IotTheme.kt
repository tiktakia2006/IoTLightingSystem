package ua.kpi.common.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object IotPalette {
    val amberDark = Color(0xFFFFD180)
    val amberGreyDark = Color(0xFFE6D5B8)
    val blueDark = Color(0xFF90CAF9)

    val amberLight = Color(0xFFB26A00)
    val amberGreyLight = Color(0xFF6D5F4B)
    val blueLight = Color(0xFF1565C0)
}

private val IotTypography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)

private val DarkColors = darkColorScheme(
    primary = IotPalette.amberDark,
    secondary = IotPalette.amberGreyDark,
    tertiary = IotPalette.blueDark
)

private val LightColors = lightColorScheme(
    primary = IotPalette.amberLight,
    secondary = IotPalette.amberGreyLight,
    tertiary = IotPalette.blueLight
)

@Composable
fun IotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = IotTypography,
        content = content
    )
}
