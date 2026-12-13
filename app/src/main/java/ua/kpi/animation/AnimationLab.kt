package ua.kpi.animation

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import java.util.Locale
import kotlin.math.roundToInt
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.stations.model.LightingStation

enum class AnimationKind(val title: String) {
    LINEAR("Лінійна"),
    EASE_IN_OUT("Плавна"),
    EASE_IN("Розгін"),
    EASE_OUT("Гальмування"),
    SPRING_SOFT("М'яка пружина"),
    SPRING_BOUNCY("Пружина з відскоком"),
    SNAP("Миттєва");

    val isSpring: Boolean
        get() = this == SPRING_SOFT || this == SPRING_BOUNCY

    val easing: Easing?
        get() = when (this) {
            LINEAR -> LinearEasing
            EASE_IN_OUT -> FastOutSlowInEasing
            EASE_IN -> FastOutLinearInEasing
            EASE_OUT -> LinearOutSlowInEasing
            else -> null
        }
}

data class AnimationSettings(
    val kind: AnimationKind = AnimationKind.EASE_IN_OUT,
    val durationMs: Int = DEFAULT_DURATION_MS,
    val speed: Float = 1f,
    val enabled: Boolean = true
) {
    val effectiveDurationMs: Int
        get() = (durationMs / speed.coerceIn(MIN_SPEED, MAX_SPEED)).roundToInt().coerceAtLeast(1)

    fun <T> spec(): AnimationSpec<T> {
        if (!enabled || kind == AnimationKind.SNAP) return snap<T>()
        return when (kind) {
            AnimationKind.SPRING_SOFT -> spring<T>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow
            )
            AnimationKind.SPRING_BOUNCY -> spring<T>(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
            else -> tween<T>(
                durationMillis = effectiveDurationMs,
                easing = kind.easing ?: LinearEasing
            )
        }
    }

    companion object {
        const val DEFAULT_DURATION_MS = 600
        const val MIN_SPEED = 0.25f
        const val MAX_SPEED = 4f
    }
}

object EasingCurve {
    fun curve(easing: Easing, steps: Int): List<Pair<Float, Float>> {
        require(steps >= 1) { "Потрібен хоча б один крок" }
        return (0..steps).map { index ->
            val t = index / steps.toFloat()
            t to easing.transform(t)
        }
    }
}

data class RaceItem(val id: Long, val label: String, val value: Double)

data class RaceRow(val item: RaceItem, val rank: Int, val fraction: Float)

object BarRace {
    fun rank(items: List<RaceItem>, limit: Int = items.size): List<RaceRow> {
        val sorted = items
            .sortedWith(compareByDescending<RaceItem> { it.value }.thenBy { it.id })
            .take(limit)
        val top = sorted.firstOrNull()?.value ?: 0.0
        return sorted.mapIndexed { index, item ->
            val fraction = if (top <= 0.0) 0f else (item.value / top).toFloat().coerceIn(0f, 1f)
            RaceRow(item = item, rank = index, fraction = fraction)
        }
    }
}

object LoadBands {
    const val WARNING_FROM = 61
    const val CRITICAL_FROM = 86

    fun status(loadPercent: Int): ThresholdStatus = when {
        loadPercent >= CRITICAL_FROM -> ThresholdStatus.CRITICAL
        loadPercent >= WARNING_FROM -> ThresholdStatus.WARNING
        else -> ThresholdStatus.NORMAL
    }
}

enum class ListSort(val title: String) {
    LOAD("За навантаженням"),
    NAME("За назвою"),
    POWER("За потужністю")
}

fun sortStations(stations: List<LightingStation>, sort: ListSort): List<LightingStation> = when (sort) {
    ListSort.LOAD -> stations.sortedWith(compareByDescending<LightingStation> { it.loadPercent }.thenBy { it.id })
    ListSort.NAME -> stations.sortedWith(compareBy<LightingStation> { it.name.lowercase() }.thenBy { it.id })
    ListSort.POWER -> stations.sortedWith(compareByDescending<LightingStation> { it.ratedPowerKw }.thenBy { it.id })
}

fun formatKpi(value: Double, decimals: Int = 1): String =
    String.format(Locale.forLanguageTag("uk-UA"), "%.${decimals}f", value)
