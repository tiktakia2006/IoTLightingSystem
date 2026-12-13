package ua.kpi.practical_example_10.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_10.di.Lab10Graph
import ua.kpi.practical_example_10.viewmodel.ApiDemoViewModel
import ua.kpi.practical_example_10.viewmodel.ApiDemoViewModelFactory

@Composable
fun BasicApiScreen() {
    val viewModel: ApiDemoViewModel = viewModel(
        key = "lab10-basic",
        factory = ApiDemoViewModelFactory { Lab10Graph.apiDemoViewModel() }
    )
    val state by viewModel.raw.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Retrofit: GET /lamps", style = MaterialTheme.typography.titleLarge)
        Text(
            "Надсилаємо HTTP-запит і показуємо відповідь сервера як є, у форматі JSON.",
            style = MaterialTheme.typography.bodyMedium
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = { viewModel.loadRaw() }, enabled = !state.loading) {
                Text("Надіслати запит")
            }
            if (state.loading) CircularProgressIndicator(modifier = Modifier.size(24.dp))
        }

        state.millis?.let { Text("Час відповіді: $it мс", style = MaterialTheme.typography.bodyMedium) }
        state.error?.let { ErrorLine(it) }
        state.parseError?.let {
            Text(
                "Відповідь не є коректним JSON: $it",
                color = MaterialTheme.colorScheme.error
            )
        }
        state.json?.let {
            Text(
                text = it,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}
