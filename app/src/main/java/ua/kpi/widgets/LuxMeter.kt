@file:OptIn(ExperimentalTextApi::class)

package ua.kpi.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.practical_example_7.model.LightingMode

@Composable
fun LuxMeter(lux: Double?, advisedMode: LightingMode?, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val tick = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val target = if (lux == null) 0f else LuxScale.fraction(lux).toFloat()
    val fraction by animateFloatAsState(target, tween(500), label = "lux")
    val text = if (lux == null) "-" else "${lux.toInt()} лк · ${LuxScale.describe(lux)}"
    val advice = advisedMode?.let { "Рекомендований режим освітлення: «${it.title}»" }

    Column(
        modifier = modifier.semantics { contentDescription = "Освітленість: $text" },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
        Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
            val barTop = 14.dp.toPx()
            val barHeight = 16.dp.toPx()
            val left = 6.dp.toPx()
            val width = size.width - left * 2
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF0D1B4C), Color(0xFF3F51B5), Color(0xFF90CAF9), Color(0xFFFFF59D), Color(0xFFFFB300)),
                    startX = left,
                    endX = left + width
                ),
                topLeft = Offset(left, barTop),
                size = Size(width, barHeight),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            val labelStyle = TextStyle(fontSize = 10.sp, color = tick)
            for (decade in LuxScale.decades) {
                val x = left + width * LuxScale.fraction(decade).toFloat()
                drawLine(tick, Offset(x, barTop + barHeight), Offset(x, barTop + barHeight + 5.dp.toPx()), strokeWidth = 1.dp.toPx())
                val layout = textMeasurer.measure(LuxScale.label(decade), labelStyle)
                drawText(layout, topLeft = Offset((x - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width), barTop + barHeight + 6.dp.toPx()))
            }
            val markerX = left + width * fraction
            val marker = Path().apply {
                moveTo(markerX, barTop + barHeight + 1.dp.toPx())
                lineTo(markerX - 6.dp.toPx(), barTop - 6.dp.toPx())
                lineTo(markerX + 6.dp.toPx(), barTop - 6.dp.toPx())
                close()
            }
            drawPath(marker, ink)
        }
        if (advice != null) Text(advice, style = MaterialTheme.typography.bodyMedium)
    }
}
