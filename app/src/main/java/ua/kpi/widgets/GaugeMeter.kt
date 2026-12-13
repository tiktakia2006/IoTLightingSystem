@file:OptIn(ExperimentalTextApi::class)

package ua.kpi.widgets

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import ua.kpi.charts.ChartMath
import ua.kpi.sensors.model.ThresholdStatus

private val UK: Locale = Locale.forLanguageTag("uk-UA")

@Composable
fun GaugeMeter(
    value: Double?,
    min: Double,
    max: Double,
    title: String,
    unit: String,
    modifier: Modifier = Modifier,
    decimals: Int = 1,
    zones: List<GaugeZone> = listOf(GaugeZone(min, max, ThresholdStatus.NORMAL)),
    status: ThresholdStatus = ThresholdStatus.NORMAL
) {
    val textMeasurer = rememberTextMeasurer()
    val track = MaterialTheme.colorScheme.surfaceVariant
    val needleColor = MaterialTheme.colorScheme.onSurface
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val target = if (value == null) 0f else ChartMath.fraction(value, min, max).toFloat()
    val fraction by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "gauge-needle"
    )
    val text = if (value == null) "-" else String.format(UK, "%.${decimals}f", value)
    val description = if (value == null) "$title: немає даних" else "$title: $text $unit, ${status.title}"
    val scale = ChartMath.niceScale(min, max, 6)

    Column(
        modifier = modifier.semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.1f), contentAlignment = Alignment.BottomCenter) {
            Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1.1f)) {
                val stroke = 14.dp.toPx()
                val diameter = minOf(size.width, size.height) - stroke - 8.dp.toPx()
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = diameter / 2f

                drawArc(track, START_ANGLE, SWEEP_ANGLE, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                for (zone in zones) {
                    val from = ChartMath.fraction(zone.from, min, max).toFloat()
                    val to = ChartMath.fraction(zone.to, min, max).toFloat()
                    if (to - from <= 0f) continue
                    drawArc(
                        color = StatusColors.of(zone.status).copy(alpha = 0.9f),
                        startAngle = START_ANGLE + from * SWEEP_ANGLE,
                        sweepAngle = (to - from) * SWEEP_ANGLE,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(stroke)
                    )
                }

                val labelStyle = TextStyle(fontSize = 9.sp, color = tickColor)
                for (tick in scale.ticks) {
                    if (tick < min || tick > max) continue
                    val angle = Math.toRadians((START_ANGLE + ChartMath.fraction(tick, min, max).toFloat() * SWEEP_ANGLE).toDouble())
                    val outer = radius - stroke / 2f - 3.dp.toPx()
                    val inner = outer - 7.dp.toPx()
                    drawLine(
                        tickColor,
                        Offset(center.x + cos(angle).toFloat() * outer, center.y + sin(angle).toFloat() * outer),
                        Offset(center.x + cos(angle).toFloat() * inner, center.y + sin(angle).toFloat() * inner),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    val layout = textMeasurer.measure(String.format(UK, "%.${if (scale.step < 1.0) 1 else 0}f", tick), labelStyle)
                    val labelRadius = inner - 9.dp.toPx()
                    drawText(
                        layout,
                        topLeft = Offset(
                            center.x + cos(angle).toFloat() * labelRadius - layout.size.width / 2f,
                            center.y + sin(angle).toFloat() * labelRadius - layout.size.height / 2f
                        )
                    )
                }

                val needleAngle = Math.toRadians((START_ANGLE + fraction * SWEEP_ANGLE).toDouble())
                val needleLength = radius - stroke - 14.dp.toPx()
                drawLine(
                    needleColor,
                    center,
                    Offset(center.x + cos(needleAngle).toFloat() * needleLength, center.y + sin(needleAngle).toFloat() * needleLength),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(needleColor, 6.dp.toPx(), center)
                drawCircle(track, 2.5.dp.toPx(), center)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = "$text $unit",
                    style = MaterialTheme.typography.titleLarge,
                    color = StatusColors.of(status)
                )
            }
        }
        Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

private const val START_ANGLE = 150f
private const val SWEEP_ANGLE = 240f
