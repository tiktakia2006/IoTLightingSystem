package ua.kpi.resources

import ua.kpi.sensors.model.ThresholdStatus

enum class UiProfile(
    val title: String,
    val refreshMs: Long,
    val animations: Boolean,
    val chartPoints: Int,
    val description: String
) {
    FULL("Повна якість", 1_000L, true, 120, "Оновлення щосекунди, анімації, довга історія"),
    BALANCED("Збалансований", 2_000L, true, 60, "Оновлення раз на 2 секунди, коротша історія"),
    ECONOMY("Економний", 5_000L, false, 30, "Оновлення раз на 5 секунд, без анімацій")
}

object AdaptiveUiPolicy {
    fun target(snapshot: ResourceSnapshot, frames: FrameStats?): UiProfile {
        val battery = ResourceLimits.batteryStatus(snapshot.batteryPercent, snapshot.charging)
        val measuredFps = frames?.takeIf { it.frames > 0 }?.fps
        return when {
            battery == ThresholdStatus.CRITICAL ||
                snapshot.lowMemory ||
                snapshot.cpuPercent >= 90.0 ||
                (measuredFps != null && measuredFps < 20.0) -> UiProfile.ECONOMY
            battery == ThresholdStatus.WARNING ||
                snapshot.cpuPercent >= 60.0 ||
                snapshot.heapPercent >= 70.0 ||
                (measuredFps != null && measuredFps < 45.0) -> UiProfile.BALANCED
            else -> UiProfile.FULL
        }
    }
}

class AdaptiveController(
    private val downgradeAfter: Int = 2,
    private val upgradeAfter: Int = 5
) {
    var current: UiProfile = UiProfile.FULL
        private set

    private var downVotes = 0
    private var upVotes = 0

    fun update(snapshot: ResourceSnapshot, frames: FrameStats?, manual: UiProfile?): UiProfile {
        if (manual != null) {
            current = manual
            downVotes = 0
            upVotes = 0
            return current
        }
        val target = AdaptiveUiPolicy.target(snapshot, frames)
        when {
            target.ordinal > current.ordinal -> {
                upVotes = 0
                downVotes++
                if (downVotes >= downgradeAfter) {
                    current = target
                    downVotes = 0
                }
            }
            target.ordinal < current.ordinal -> {
                downVotes = 0
                upVotes++
                if (upVotes >= upgradeAfter) {
                    current = UiProfile.values()[current.ordinal - 1]
                    upVotes = 0
                }
            }
            else -> {
                downVotes = 0
                upVotes = 0
            }
        }
        return current
    }

    fun reset() {
        current = UiProfile.FULL
        downVotes = 0
        upVotes = 0
    }
}
