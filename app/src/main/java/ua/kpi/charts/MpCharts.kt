package ua.kpi.charts

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter

@Composable
fun MpLineChart(
    values: List<Float>,
    labels: List<String>,
    seriesName: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val gridColor = MaterialTheme.colorScheme.outlineVariant.toArgb()
    val lineColor = color.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                setNoDataText("Немає даних")
                setTouchEnabled(true)
                isDragEnabled = true
                setScaleEnabled(true)
                setPinchZoom(true)
                axisRight.isEnabled = false
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.granularity = 1f
                animateX(700)
            }
        },
        update = { chart ->
            val entries = values.mapIndexed { index, value -> Entry(index.toFloat(), value) }
            val dataSet = LineDataSet(entries, seriesName).apply {
                this.color = lineColor
                lineWidth = 2.4f
                setDrawCircles(false)
                setDrawValues(false)
                mode = LineDataSet.Mode.CUBIC_BEZIER
                setDrawFilled(true)
                fillColor = lineColor
                fillAlpha = 40
                highLightColor = lineColor
            }
            chart.data = LineData(dataSet)
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            chart.xAxis.textColor = textColor
            chart.xAxis.axisLineColor = gridColor
            chart.axisLeft.textColor = textColor
            chart.axisLeft.gridColor = gridColor
            chart.legend.textColor = textColor
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}

@Composable
fun MpPieChart(
    slices: List<PieSlice>,
    centerText: String,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val holeColor = MaterialTheme.colorScheme.surface.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context ->
            PieChart(context).apply {
                description.isEnabled = false
                setNoDataText("Немає даних")
                isDrawHoleEnabled = true
                holeRadius = 52f
                transparentCircleRadius = 57f
                setUsePercentValues(true)
                setDrawEntryLabels(false)
                animateY(800)
            }
        },
        update = { chart ->
            val visible = slices.filter { it.value > 0.0 }
            if (visible.isEmpty()) {
                chart.clear()
            } else {
                val entries = visible.map { PieEntry(it.value.toFloat(), it.label) }
                val dataSet = PieDataSet(entries, "").apply {
                    setColors(visible.map { it.color.toArgb() })
                    sliceSpace = 2f
                    valueTextSize = 12f
                    valueTextColor = android.graphics.Color.WHITE
                }
                chart.data = PieData(dataSet).apply { setValueFormatter(PercentFormatter(chart)) }
                chart.setCenterText(centerText)
                chart.setCenterTextColor(textColor)
                chart.setHoleColor(holeColor)
                chart.legend.textColor = textColor
                chart.notifyDataSetChanged()
                chart.invalidate()
            }
        }
    )
}

@Composable
fun MpBarChart(
    values: List<Float>,
    labels: List<String>,
    seriesName: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val gridColor = MaterialTheme.colorScheme.outlineVariant.toArgb()
    val barColor = color.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context ->
            BarChart(context).apply {
                description.isEnabled = false
                setNoDataText("Немає даних")
                axisRight.isEnabled = false
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.granularity = 1f
                setFitBars(true)
                animateY(700)
            }
        },
        update = { chart ->
            val entries = values.mapIndexed { index, value -> BarEntry(index.toFloat(), value) }
            val dataSet = BarDataSet(entries, seriesName).apply {
                this.color = barColor
                setDrawValues(false)
            }
            chart.data = BarData(dataSet).apply { barWidth = 0.7f }
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            chart.xAxis.textColor = textColor
            chart.xAxis.axisLineColor = gridColor
            chart.axisLeft.textColor = textColor
            chart.axisLeft.gridColor = gridColor
            chart.legend.textColor = textColor
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}
