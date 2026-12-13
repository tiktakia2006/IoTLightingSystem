package ua.kpi.practical_example_16

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_16.composables.AdvancedLocationApp
import ua.kpi.practical_example_16.composables.BasicGpsScreen
import ua.kpi.practical_example_16.composables.DisplayModeSelector
import ua.kpi.practical_example_16.composables.MediumMapScreen
import ua.kpi.practical_example_16.ui.theme.Practical_Example_16Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            Practical_Example_16Theme {
                var displayFor by rememberSaveable {
                    mutableStateOf(DisplayFor.BASIC_LEVEL)
                }

                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.safeDrawingPadding()) {
                        DisplayModeSelector(
                            selected = displayFor,
                            onSelectedChange = { displayFor = it }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        when (displayFor) {
                            DisplayFor.BASIC_LEVEL -> BasicGpsScreen()
                            DisplayFor.MIDDLE_LEVEL -> MediumMapScreen()
                            DisplayFor.ADVANCED_LEVEL -> AdvancedLocationApp()
                        }
                    }
                }
            }
        }
    }
}
