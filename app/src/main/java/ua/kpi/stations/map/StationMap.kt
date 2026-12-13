@file:OptIn(ExperimentalTextApi::class)

package ua.kpi.stations.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import kotlin.math.roundToInt
import ua.kpi.stations.geo.GeoMath
import ua.kpi.stations.geo.formatScale
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.ui.statusColor

data class UserMarker(val point: GeoPoint, val accuracyM: Float? = null)

data class RadiusOverlay(val center: GeoPoint, val meters: Double)

private class MapColors(
    val background: Color,
    val tileBorder: Color,
    val label: Color,
    val labelBackground: Color,
    val accent: Color,
    val user: Color
)

@Composable
fun StationMap(
    stations: List<LightingStation>,
    state: MapState,
    modifier: Modifier = Modifier,
    selectedId: Long? = null,
    user: UserMarker? = null,
    radius: RadiusOverlay? = null,
    showTiles: Boolean = true,
    onStationClick: (Long) -> Unit = {},
    onMapClick: ((GeoPoint) -> Unit)? = null
) {
    val density = LocalDensity.current
    val tileSizePx = WebMercator.TILE_SIZE_DP * density.density
    SideEffect { state.tileSizePx = tileSizePx }

    val loader = rememberTileLoader()
    val textMeasurer = rememberTextMeasurer()
    val markers = remember(stations) { stations.map { MapMarker(it.id, it.location) } }
    val currentOnStationClick by rememberUpdatedState(onStationClick)
    val currentOnMapClick by rememberUpdatedState(onMapClick)
    val hitRadiusPx = with(density) { 28.dp.toPx() }.toDouble()
    val scheme = MaterialTheme.colorScheme
    val colors = MapColors(
        background = scheme.surfaceVariant,
        tileBorder = scheme.outlineVariant,
        label = scheme.onSurface,
        labelBackground = scheme.surface,
        accent = scheme.primary,
        user = Color(0xFF1E88E5)
    )
    val description = "Карта станцій освітлення, станцій на карті: ${stations.size}"

    Canvas(
        modifier = modifier
            .clipToBounds()
            .semantics { contentDescription = description }
            .onSizeChanged { state.onSizeChanged(it) }
            .pointerInput(markers) {
                detectTapGestures { offset ->
                    val viewport = state.viewport()
                    val x = offset.x.toDouble()
                    val y = offset.y.toDouble()
                    val hit = viewport.hitTest(markers, x, y, hitRadiusPx)
                    if (hit != null) {
                        currentOnStationClick(hit)
                    } else {
                        currentOnMapClick?.invoke(viewport.toGeo(x, y))
                    }
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    state.onGesture(centroid, pan, zoom)
                }
            }
    ) {
        val viewport = MapViewport(state.camera, size.width.toDouble(), size.height.toDouble(), tileSizePx)
        drawRect(colors.background)
        drawTiles(viewport, loader, showTiles, colors)
        radius?.let { drawRadius(viewport, it, colors) }
        user?.let { drawUser(viewport, it, colors) }
        drawStations(viewport, stations, selectedId, textMeasurer, colors)
        drawScale(viewport, textMeasurer, colors)
        drawNotes(textMeasurer, showTiles, loader.failedRecently, colors)
    }
}

private fun DrawScope.drawTiles(
    viewport: MapViewport,
    loader: TileLoader,
    showTiles: Boolean,
    colors: MapColors
) {
    @Suppress("UNUSED_VARIABLE")
    val revision = loader.revision
    for (tile in viewport.visibleTiles()) {
        val left = tile.left.toFloat()
        val top = tile.top.toFloat()
        val side = tile.size.toFloat()
        val image = if (showTiles) loader.get(tile.key) else null
        if (image != null) {
            val dstSide = side.roundToInt() + 1
            drawImage(
                image = image,
                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                dstSize = IntSize(dstSide, dstSide)
            )
        } else {
            drawRect(
                color = colors.tileBorder,
                topLeft = Offset(left, top),
                size = Size(side, side),
                style = Stroke(width = 1f)
            )
        }
    }
}

private fun DrawScope.drawRadius(viewport: MapViewport, overlay: RadiusOverlay, colors: MapColors) {
    val center = viewport.toScreen(overlay.center)
    val metersPerPixel = GeoMath.metersPerPixel(overlay.center.latitude, viewport.camera.zoom, viewport.tileSizePx)
    val radiusPx = (overlay.meters / metersPerPixel).toFloat()
    val offset = Offset(center.x.toFloat(), center.y.toFloat())
    drawCircle(color = colors.accent.copy(alpha = 0.08f), radius = radiusPx, center = offset)
    drawCircle(
        color = colors.accent.copy(alpha = 0.7f),
        radius = radiusPx,
        center = offset,
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawUser(viewport: MapViewport, user: UserMarker, colors: MapColors) {
    val screen = viewport.toScreen(user.point)
    val center = Offset(screen.x.toFloat(), screen.y.toFloat())
    val accuracy = user.accuracyM
    if (accuracy != null && accuracy > 0f) {
        val metersPerPixel = GeoMath.metersPerPixel(user.point.latitude, viewport.camera.zoom, viewport.tileSizePx)
        val radiusPx = (accuracy / metersPerPixel).toFloat()
        drawCircle(color = colors.user.copy(alpha = 0.15f), radius = radiusPx, center = center)
        drawCircle(
            color = colors.user.copy(alpha = 0.4f),
            radius = radiusPx,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
    }
    drawCircle(color = Color.White, radius = 9.dp.toPx(), center = center)
    drawCircle(color = colors.user, radius = 6.5.dp.toPx(), center = center)
}

private fun DrawScope.drawStations(
    viewport: MapViewport,
    stations: List<LightingStation>,
    selectedId: Long?,
    textMeasurer: TextMeasurer,
    colors: MapColors
) {
    val margin = 24.dp.toPx().toDouble()
    val compact = viewport.camera.zoom < 11.0
    val baseRadius = if (compact) 5.dp.toPx() else 8.dp.toPx()
    var selected: LightingStation? = null
    for (station in stations) {
        if (station.id == selectedId) {
            selected = station
            continue
        }
        if (!viewport.isVisible(station.location, margin)) continue
        val screen = viewport.toScreen(station.location)
        drawMarker(Offset(screen.x.toFloat(), screen.y.toFloat()), statusColor(station.status), baseRadius, false)
    }
    selected?.let { station ->
        val screen = viewport.toScreen(station.location)
        val center = Offset(screen.x.toFloat(), screen.y.toFloat())
        drawMarker(center, statusColor(station.status), baseRadius * 1.5f, true)
        drawLabel(center, baseRadius * 1.5f, "${station.code} · ${station.name}", textMeasurer, colors)
    }
}

private fun DrawScope.drawMarker(center: Offset, color: Color, radius: Float, selected: Boolean) {
    drawCircle(color = Color.Black.copy(alpha = 0.25f), radius = radius + 1.5.dp.toPx(), center = center + Offset(0f, 2.dp.toPx()))
    drawCircle(color = Color.White, radius = radius + 2.dp.toPx(), center = center)
    drawCircle(color = color, radius = radius, center = center)
    if (selected) {
        drawCircle(color = color, radius = radius + 7.dp.toPx(), center = center, style = Stroke(width = 3.dp.toPx()))
    }
}

private fun DrawScope.drawLabel(
    anchor: Offset,
    markerRadius: Float,
    text: String,
    textMeasurer: TextMeasurer,
    colors: MapColors
) {
    val layout = textMeasurer.measure(text = text, style = TextStyle(fontSize = 12.sp, color = colors.label))
    val padding = 6.dp.toPx()
    val width = layout.size.width + padding * 2
    val height = layout.size.height + padding * 2
    val left = (anchor.x - width / 2f).coerceIn(4.dp.toPx(), (size.width - width - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
    val top = (anchor.y - markerRadius - 12.dp.toPx() - height).coerceAtLeast(4.dp.toPx())
    drawRoundRect(
        color = colors.labelBackground.copy(alpha = 0.94f),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(8.dp.toPx())
    )
    drawText(layout, topLeft = Offset(left + padding, top + padding))
}

private fun DrawScope.drawScale(viewport: MapViewport, textMeasurer: TextMeasurer, colors: MapColors) {
    val metersPerPixel = viewport.metersPerPixel()
    if (metersPerPixel <= 0.0) return
    val maxWidthPx = 110.dp.toPx()
    val meters = GeoMath.roundScaleMeters(maxWidthPx * metersPerPixel)
    val widthPx = (meters / metersPerPixel).toFloat()
    val layout = textMeasurer.measure(text = formatScale(meters), style = TextStyle(fontSize = 11.sp, color = colors.label))
    val margin = 12.dp.toPx()
    val padding = 6.dp.toPx()
    val boxWidth = maxOf(widthPx, layout.size.width.toFloat()) + padding * 2
    val boxHeight = layout.size.height + 10.dp.toPx() + padding * 2
    val left = margin
    val top = size.height - margin - boxHeight
    drawRoundRect(
        color = colors.labelBackground.copy(alpha = 0.85f),
        topLeft = Offset(left, top),
        size = Size(boxWidth, boxHeight),
        cornerRadius = CornerRadius(6.dp.toPx())
    )
    drawText(layout, topLeft = Offset(left + padding, top + padding))
    val lineY = top + boxHeight - padding
    val startX = left + padding
    val stroke = 2.dp.toPx()
    drawLine(colors.label, Offset(startX, lineY), Offset(startX + widthPx, lineY), strokeWidth = stroke)
    drawLine(colors.label, Offset(startX, lineY - 5.dp.toPx()), Offset(startX, lineY), strokeWidth = stroke)
    drawLine(colors.label, Offset(startX + widthPx, lineY - 5.dp.toPx()), Offset(startX + widthPx, lineY), strokeWidth = stroke)
}

private fun DrawScope.drawNotes(
    textMeasurer: TextMeasurer,
    showTiles: Boolean,
    tilesFailed: Boolean,
    colors: MapColors
) {
    val padding = 4.dp.toPx()
    val margin = 8.dp.toPx()
    if (showTiles) {
        val layout = textMeasurer.measure(text = "© OpenStreetMap contributors", style = TextStyle(fontSize = 10.sp, color = colors.label))
        val left = size.width - layout.size.width - padding * 2 - margin
        val top = size.height - layout.size.height - padding * 2 - margin
        drawRoundRect(
            color = colors.labelBackground.copy(alpha = 0.8f),
            topLeft = Offset(left, top),
            size = Size(layout.size.width + padding * 2, layout.size.height + padding * 2),
            cornerRadius = CornerRadius(4.dp.toPx())
        )
        drawText(layout, topLeft = Offset(left + padding, top + padding))
    }
    val note = when {
        !showTiles -> "Схематична карта"
        tilesFailed -> "Плитки карти недоступні, показано схему"
        else -> null
    }
    if (note != null) {
        val layout = textMeasurer.measure(text = note, style = TextStyle(fontSize = 11.sp, color = colors.label))
        drawRoundRect(
            color = colors.labelBackground.copy(alpha = 0.85f),
            topLeft = Offset(margin, margin),
            size = Size(layout.size.width + padding * 3, layout.size.height + padding * 2),
            cornerRadius = CornerRadius(6.dp.toPx())
        )
        drawText(layout, topLeft = Offset(margin + padding * 1.5f, margin + padding))
    }
}
