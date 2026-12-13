package ua.kpi.practical_example_18.composables

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.notifications.ui.rememberNotificationPermission
import ua.kpi.practical_example_18.di.Lab18Graph
import ua.kpi.practical_example_18.viewmodel.NotificationCenterViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.ui.SectionCard

@Composable
fun BasicNotificationsScreen() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: NotificationCenterViewModel = viewModel(
        key = "lab18-basic",
        factory = ViewModelBuilderFactory { Lab18Graph.center(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permission = rememberNotificationPermission()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DeepLinkBanner() }
        item { NotificationPermissionCard(permission) }
        item {
            SectionCard(
                title = "Локальне сповіщення",
                subtitle = "Надсилається самим застосунком без сервера. Натискання відкриває цей екран."
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.sendSimple() }) { Text("Надіслати") }
                    OutlinedButton(onClick = { viewModel.cancelAll() }) { Text("Прибрати всі") }
                }
                ResultLine(state.lastResult)
            }
        }
        item { ChannelsCard() }
    }
}
