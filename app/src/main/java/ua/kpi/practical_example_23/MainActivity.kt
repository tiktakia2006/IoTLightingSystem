package ua.kpi.practical_example_23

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
import ua.kpi.practical_example_23.composables.AdvancedDocumentsApp
import ua.kpi.practical_example_23.composables.BasicPhotoScreen
import ua.kpi.practical_example_23.composables.DisplayModeSelector
import ua.kpi.practical_example_23.composables.MediumGalleryScreen
import ua.kpi.practical_example_23.ui.theme.Practical_Example_23Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            Practical_Example_23Theme {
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
                            DisplayFor.BASIC_LEVEL -> BasicPhotoScreen()
                            DisplayFor.MIDDLE_LEVEL -> MediumGalleryScreen()
                            DisplayFor.ADVANCED_LEVEL -> AdvancedDocumentsApp()
                        }
                    }
                }
            }
        }
    }
}
