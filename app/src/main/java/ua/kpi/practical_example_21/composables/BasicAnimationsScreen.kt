package ua.kpi.practical_example_21.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.random.Random
import ua.kpi.animation.AnimationSettings
import ua.kpi.animation.formatKpi
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.LabeledSwitch
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.stations.ui.SectionCard

private const val LAMP_POWER_W = 24.0

private fun modeColor(mode: LightingMode): Color = when (mode) {
    LightingMode.DAY -> Color(0xFFFFF3C4)
    LightingMode.EVENING -> Color(0xFFFFD9A8)
    LightingMode.NIGHT -> Color(0xFFC5D0E6)
}

@Composable
fun BasicAnimationsScreen() {
    var on by rememberSaveable { mutableStateOf(true) }
    var brightness by rememberSaveable { mutableIntStateOf(70) }
    var details by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(LightingMode.EVENING) }
    var power by rememberSaveable { mutableIntStateOf(1240) }
    val settings = remember { AnimationSettings() }
    val background by animateColorAsState(
        targetValue = modeColor(mode),
        animationSpec = settings.spec<Color>(),
        label = "modeBackground"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = "Лампа",
                subtitle = "Яскравість і колір змінюються плавно: animateFloatAsState та animateColorAsState"
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AnimatedLamp(brightnessPercent = brightness, on = on, settings = settings)
                }
                LabeledSwitch(
                    label = "Увімкнено",
                    checked = on,
                    onCheckedChange = { on = it },
                    tag = "anim_switch"
                )
                Text("Яскравість: $brightness%", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = brightness.toFloat(),
                    onValueChange = { brightness = it.roundToInt() },
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("anim_slider")
                )
                TextButton(
                    onClick = { details = !details },
                    modifier = Modifier.testTag("anim_details_button")
                ) {
                    Text(if (details) "Сховати параметри" else "Показати параметри")
                }
                AnimatedVisibility(
                    visible = details,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatRow("Номінальна потужність", "${formatKpi(LAMP_POWER_W, 0)} Вт")
                        StatRow(
                            "Поточна потужність",
                            "${formatKpi(if (on) LAMP_POWER_W * brightness / 100.0 else 0.0)} Вт"
                        )
                        StatRow("Стан", if (on) "Світить" else "Вимкнена")
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Режим освітлення",
                subtitle = "Crossfade змінює вміст, а фон перетікає між кольорами режимів"
            ) {
                ChoiceChips(
                    options = LightingMode.values().toList(),
                    selected = mode,
                    label = { it.title },
                    onSelect = { mode = it },
                    tagPrefix = "anim_mode_"
                )
                Crossfade(targetState = mode, label = "modeFade") { current ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(background, RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFF1B1B1B)
                            )
                            Text(
                                text = "Яскравість ${current.brightness}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1B1B1B)
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Лічильник споживання",
                subtitle = "AnimatedContent прокручує число вгору або вниз залежно від напрямку зміни"
            ) {
                AnimatedContent(
                    targetState = power,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInVertically { height -> height } + fadeIn()) togetherWith
                                (slideOutVertically { height -> -height } + fadeOut())
                        } else {
                            (slideInVertically { height -> -height } + fadeIn()) togetherWith
                                (slideOutVertically { height -> height } + fadeOut())
                        }
                    },
                    label = "powerCounter"
                ) { shown ->
                    Text(
                        text = "$shown Вт",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.testTag("anim_counter")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { power = (power - 100).coerceAtLeast(0) }) { Text("-100 Вт") }
                    OutlinedButton(
                        onClick = { power += 100 },
                        modifier = Modifier.testTag("anim_plus")
                    ) { Text("+100 Вт") }
                    OutlinedButton(onClick = { power = Random.nextInt(200, 3000) }) { Text("Випадково") }
                }
            }
        }
    }
}
