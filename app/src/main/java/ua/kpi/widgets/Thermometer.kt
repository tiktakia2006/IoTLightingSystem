@file:OptIn(ExperimentalTextApi::class)

package ua.kpi.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import ua.kpi.charts.ChartMath
import ua.kpi.sensors.model.ThresholdStatus

private val UK: Locale = Locale.forLanguageTag("uk-UA")

@Composable
fun Thermometer(
    value: Double?,
    min: Double,
    max: Double,
    title: String,
    modifier: Modifier = Modifier,
    status: ThresholdStatus = ThresholdStatus.NORMAL
) {
    val textMeasurer = rememberTextMeasurer()
    val track = MaterialTheme.colorScheme.surfaceVariant
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val target = if (value == null) 0f else ChartMath.fraction(value, min, max).toFloat()
    val fraction by animateFloatAsState(target, tween(600), label = "thermometer")
    val fill = StatusColors.of(status)
    val text = if (value == null) "-" else String.format(UK, "%.1f °C", value)
    val scale = ChartMath.niceScale(min, max, 5)

    Column(
        modifier = modifier.semantics { contentDescription = "$title: $text" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.width(96.dp).height(190.dp)) {
            val tubeWidth = 18.dp.toPx()
            val bulb = 17.dp.toPx()
            val tubeLeft = 20.dp.toPx()
            val top = 8.dp.toPx()
            val bottom = size.height - bulb * 2f - 4.dp.toPx()
            val tubeHeight = bottom - top
            drawRoundRect(track, Offset(tubeLeft, top), Size(tubeWidth, tubeHeight + bulb), CornerRadius(tubeWidth / 2f))
            drawCircle(track, bulb, Offset(tubeLeft + tubeWidth / 2f, bottom + bulb))
            val fillHeight = tubeHeight * fraction
            val inner = tubeWidth - 8.dp.toPx()
            drawRoundRect(
                fill,
                Offset(tubeLeft + 4.dp.toPx(), bottom - fillHeight),
                Size(inner, fillHeight + bulb),
                CornerRadius(inner / 2f)
            )
            drawCircle(fill, bulb - 3.dp.toPx(), Offset(tubeLeft + tubeWidth / 2f, bottom + bulb))
            val labelStyle = TextStyle(fontSize = 10.sp, color = tickColor)
            for (tick in scale.ticks) {
                if (tick < min || tick > max) continue
                val y = bottom - tubeHeight * ChartMath.fraction(tick, min, max).toFloat()
                drawLine(tickColor, Offset(tubeLeft + tubeWidth + 4.dp.toPx(), y), Offset(tubeLeft + tubeWidth + 12.dp.toPx(), y), strokeWidth = 1.5.dp.toPx())
                val layout = textMeasurer.measure(String.format(UK, "%.0f", tick), labelStyle)
                drawText(layout, topLeft = Offset(tubeLeft + tubeWidth + 16.dp.toPx(), y - layout.size.height / 2f))
            }
        }
        Text(text, style = MaterialTheme.typography.titleMedium, color = fill)
        Text(title, style = MaterialTheme.typography.labelMedium)
    }
}
