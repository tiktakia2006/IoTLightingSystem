package ua.kpi.practical_example_11.basics

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import ua.kpi.iot_lighting_system.R

@Composable
fun ComposeBasicsScreen() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Основи Jetpack Compose", style = MaterialTheme.typography.headlineSmall)
        }
        item { TextSection() }
        item { LayoutSection() }
        item { ImageSection() }
        item { ButtonSection() }
        item { StateSection() }
        item { ReuseSection() }
    }
}

@Composable
private fun Section(title: String, description: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

@Composable
private fun TextSection() {
    Section("Text", "Composable-функція Text показує рядок і приймає стиль, колір, розмір, обмеження рядків.") {
        Text("Стиль з теми", style = MaterialTheme.typography.titleLarge)
        Text("Жирний курсив", fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        Text("Колір і розмір", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
        Text(
            text = "Дуже довгий напис, який не вміщується в один рядок і обрізається трьома крапками",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LayoutSection() {
    Section("Layout", "Column розташовує елементи по вертикалі, Row по горизонталі, Box накладає їх один на одного.") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(Color(0xFFFFB300), Color(0xFF1E88E5), Color(0xFF43A047)).forEach { color ->
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(color, RoundedCornerShape(12.dp))
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            Text("Box", color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun ImageSection() {
    Section("Image та Icon", "Image малює ресурс із папки drawable, а Icon - векторну піктограму з тонуванням.") {
        Image(
            painter = painterResource(id = R.drawable.smart_lamp),
            contentDescription = "Розумна лампа",
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Filled.Lightbulb, contentDescription = "Лампа", tint = Color(0xFFFFB300))
            Icon(Icons.Filled.Bolt, contentDescription = "Енергія", tint = MaterialTheme.colorScheme.primary)
            Icon(Icons.Filled.Info, contentDescription = "Інформація", tint = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun ButtonSection() {
    var clicks by rememberSaveable { mutableStateOf(0) }
    Section("Button", "Кнопки реагують на натискання через параметр onClick.") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { clicks++ }) { Text("Button") }
            FilledTonalButton(onClick = { clicks++ }) { Text("Tonal") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { clicks++ }) { Text("Outlined") }
            TextButton(onClick = { clicks++ }) { Text("Text") }
            IconButton(onClick = { clicks++ }) {
                Icon(Icons.Filled.Bolt, contentDescription = "Натиснути")
            }
        }
        Text("Натискань: $clicks", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StateSection() {
    var brightness by rememberSaveable { mutableStateOf(60f) }
    var enabled by rememberSaveable { mutableStateOf(true) }
    val shown = if (enabled) brightness / 100f else 0.05f

    Section("Стан", "Зміна стану перемальовує тільки ті частини екрана, які його читають.") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(Color(0xFFFFC107).copy(alpha = shown), CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(if (enabled) "Яскравість: ${brightness.roundToInt()} %" else "Лампа вимкнена")
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    valueRange = 0f..100f,
                    enabled = enabled
                )
            }
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }
    }
}

@Composable
private fun LampBadge(name: String, on: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(if (on) Color(0xFF43A047) else Color(0xFF9E9E9E), CircleShape)
        )
        Text(name)
    }
}

@Composable
private fun ReuseSection() {
    Section("Власні composable-функції", "Один раз описана функція LampBadge використовується з різними параметрами.") {
        LampBadge("Люстра", on = true)
        LampBadge("Торшер", on = false)
        LampBadge("Нічник", on = true)
    }
}
