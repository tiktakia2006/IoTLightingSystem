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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BatteryView(percent: Int?, charging: Boolean, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val outline = MaterialTheme.colorScheme.onSurface
    val track = MaterialTheme.colorScheme.surfaceVariant
    val level = (percent ?: 0).coerceIn(0, 100)
    val fraction by animateFloatAsState(level / 100f, tween(600), label = "battery")
    val color = StatusColors.of(BatteryLevels.status(level))
    val text = if (percent == null) "Немає даних" else "$percent%" + if (charging) ", заряджається" else ""

    Column(
        modifier = modifier.semantics { contentDescription = "Акумулятор: $text" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.width(150.dp).height(68.dp)) {
            val nub = 8.dp.toPx()
            val bodyWidth = size.width - nub
            val stroke = 3.dp.toPx()
            drawRoundRect(track, Offset(0f, 0f), Size(bodyWidth, size.height), CornerRadius(10.dp.toPx()))
            drawRoundRect(outline, Offset(0f, 0f), Size(bodyWidth, size.height), CornerRadius(10.dp.toPx()), style = Stroke(stroke))
            drawRoundRect(outline, Offset(bodyWidth + 1.dp.toPx(), size.height * 0.3f), Size(nub - 1.dp.toPx(), size.height * 0.4f), CornerRadius(3.dp.toPx()))
            val pad = stroke + 3.dp.toPx()
            val innerWidth = (bodyWidth - pad * 2) * fraction
            if (innerWidth > 0f) {
                drawRoundRect(color, Offset(pad, pad), Size(innerWidth, size.height - pad * 2), CornerRadius(6.dp.toPx()))
            }
            val label = textMeasurer.measure(if (percent == null) "-" else "$percent%", TextStyle(fontSize = 20.sp, color = outline))
            drawText(label, topLeft = Offset((bodyWidth - label.size.width) / 2f, (size.height - label.size.height) / 2f))
            if (charging) {
                val cx = bodyWidth - 20.dp.toPx()
                val cy = size.height / 2f
                val bolt = Path().apply {
                    moveTo(cx + 3.dp.toPx(), cy - 13.dp.toPx())
                    lineTo(cx - 6.dp.toPx(), cy + 2.dp.toPx())
                    lineTo(cx, cy + 2.dp.toPx())
                    lineTo(cx - 3.dp.toPx(), cy + 13.dp.toPx())
                    lineTo(cx + 6.dp.toPx(), cy - 2.dp.toPx())
                    lineTo(cx, cy - 2.dp.toPx())
                    close()
                }
                drawPath(bolt, outline)
            }
        }
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}
