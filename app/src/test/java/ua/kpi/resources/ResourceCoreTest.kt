package ua.kpi.resources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.sensors.model.ThresholdStatus

class ResourceCoreTest {

    private fun snapshot(
        cpu: Double = 20.0,
        heapUsed: Double = 100.0,
        battery: Int? = 80,
        charging: Boolean = false,
        lowMemory: Boolean = false,
        system: Double = 50.0
    ) = ResourceSnapshot(
        timestampMs = 1_000L,
        cpuPercent = cpu,
        heapUsedMb = heapUsed,
        heapMaxMb = 256.0,
        systemMemoryPercent = system,
        lowMemory = lowMemory,
        batteryPercent = battery,
        charging = charging,
        network = NetworkKind.WIFI,
        rxKbps = 10.0,
        txKbps = 2.0
    )

    @Test
    fun cpuLoadIsNormalisedByCoresAndClamped() {
        assertEquals(12.5, ResourceMath.cpuPercent(500, 1000, 4), 1e-9)
        assertEquals(100.0, ResourceMath.cpuPercent(10_000, 1000, 2), 1e-9)
        assertEquals(0.0, ResourceMath.cpuPercent(500, 0, 4), 1e-9)
        assertEquals(0.0, ResourceMath.cpuPercent(500, 1000, 0), 1e-9)
    }

    @Test
    fun networkSpeedIsInKilobitsPerSecond() {
        assertEquals(1000.0, ResourceMath.kbps(125_000, 1000), 1e-9)
        assertEquals(500.0, ResourceMath.kbps(125_000, 2000), 1e-9)
        assertEquals(0.0, ResourceMath.kbps(-5, 1000), 1e-9)
        assertEquals(0.0, ResourceMath.kbps(100, 0), 1e-9)
        assertEquals(1.0, ResourceMath.megabytes(1_048_576), 1e-9)
    }

    @Test
    fun frameStatsGiveFpsAndJank() {
        val smooth = FrameMath.stats(List(60) { FrameMath.REFRESH_NANOS })
        assertEquals(60.0, smooth.fps, 0.01)
        assertEquals(0.0, smooth.jankPercent, 1e-9)
        assertEquals(60, smooth.frames)

        val slow = FrameMath.stats(List(20) { 33_333_333L })
        assertEquals(30.0, slow.fps, 0.01)
        assertEquals(100.0, slow.jankPercent, 1e-9)

        val mixed = FrameMath.stats(List(9) { FrameMath.REFRESH_NANOS } + listOf(100_000_000L))
        assertEquals(10.0, mixed.jankPercent, 1e-9)
    }

    @Test
    fun emptyOrInvalidFramesGiveZeroStats() {
        assertEquals(FrameStats(0.0, 0.0, 0), FrameMath.stats(emptyList()))
        assertEquals(FrameStats(0.0, 0.0, 0), FrameMath.stats(listOf(0L, -5L)))
    }

    @Test
    fun limitsClassifyCpuHeapAndBattery() {
        assertEquals(ThresholdStatus.NORMAL, ResourceLimits.cpu.evaluate(60.0))
        assertEquals(ThresholdStatus.WARNING, ResourceLimits.cpu.evaluate(61.0))
        assertEquals(ThresholdStatus.CRITICAL, ResourceLimits.cpu.evaluate(86.0))
        assertEquals(ThresholdStatus.NORMAL, ResourceLimits.batteryStatus(31, false))
        assertEquals(ThresholdStatus.WARNING, ResourceLimits.batteryStatus(30, false))
        assertEquals(ThresholdStatus.CRITICAL, ResourceLimits.batteryStatus(15, false))
        assertEquals(ThresholdStatus.NORMAL, ResourceLimits.batteryStatus(5, true))
        assertEquals(ThresholdStatus.NORMAL, ResourceLimits.batteryStatus(null, false))
    }

    @Test
    fun worstStatusIsTheMostSevereOne() {
        assertEquals(ThresholdStatus.NORMAL, ResourceLimits.worst(snapshot()))
        assertEquals(ThresholdStatus.WARNING, ResourceLimits.worst(snapshot(cpu = 70.0)))
        assertEquals(ThresholdStatus.CRITICAL, ResourceLimits.worst(snapshot(cpu = 70.0, battery = 10)))
        assertEquals(ThresholdStatus.CRITICAL, ResourceLimits.worst(snapshot(heapUsed = 230.0)))
    }

    @Test
    fun exportHasOneRowPerSnapshot() {
        val table = ResourceExport.toTable(listOf(snapshot(), snapshot(battery = null)))
        assertEquals(ResourceExport.HEADER, table.header)
        assertEquals(2, table.rows.size)
        assertEquals(listOf("1000", "20.00", "100.00", "39.06", "50.00", "80", "WIFI", "10.00", "2.00"), table.rows[0])
        assertEquals("", table.rows[1][5])
    }

    @Test
    fun theSimulationIsDeterministic() {
        val first = SimulatedResourceSource(seed = 5L)
        val second = SimulatedResourceSource(seed = 5L)
        repeat(30) {
            assertEquals(first.sample(it.toLong()), second.sample(it.toLong()))
        }
    }

    @Test
    fun scenariosProduceTheirCharacteristicLoad() {
        val normal = SimulatedResourceSource(LoadScenario.NORMAL)
        repeat(100) {
            val value = normal.sample(0)
            assertTrue(value.cpuPercent < 60.0 && value.cpuPercent >= 0.0)
            assertEquals(78, value.batteryPercent)
            assertTrue(!value.lowMemory)
        }
        val heavy = SimulatedResourceSource(LoadScenario.HIGH_LOAD)
        repeat(100) {
            val value = heavy.sample(0)
            assertTrue(value.cpuPercent >= 84.0)
            assertTrue(value.heapPercent >= 80.0)
            assertTrue(value.lowMemory)
        }
        val low = SimulatedResourceSource(LoadScenario.LOW_BATTERY)
        repeat(300) {
            val level = low.sample(0).batteryPercent!!
            assertTrue(level in 3..12)
        }
    }

    @Test
    fun theTargetProfileFollowsBatteryLoadAndFrames() {
        assertEquals(UiProfile.FULL, AdaptiveUiPolicy.target(snapshot(), null))
        assertEquals(UiProfile.BALANCED, AdaptiveUiPolicy.target(snapshot(battery = 25), null))
        assertEquals(UiProfile.ECONOMY, AdaptiveUiPolicy.target(snapshot(battery = 10), null))
        assertEquals(UiProfile.FULL, AdaptiveUiPolicy.target(snapshot(battery = 10, charging = true), null))
        assertEquals(UiProfile.ECONOMY, AdaptiveUiPolicy.target(snapshot(lowMemory = true), null))
        assertEquals(UiProfile.BALANCED, AdaptiveUiPolicy.target(snapshot(cpu = 70.0), null))
        assertEquals(UiProfile.ECONOMY, AdaptiveUiPolicy.target(snapshot(cpu = 95.0), null))
        assertEquals(UiProfile.BALANCED, AdaptiveUiPolicy.target(snapshot(), FrameStats(40.0, 5.0, 30)))
        assertEquals(UiProfile.ECONOMY, AdaptiveUiPolicy.target(snapshot(), FrameStats(15.0, 50.0, 30)))
        assertEquals(UiProfile.FULL, AdaptiveUiPolicy.target(snapshot(), FrameStats(0.0, 0.0, 0)))
    }

    @Test
    fun theControllerDowngradesQuicklyAndUpgradesSlowly() {
        val controller = AdaptiveController(downgradeAfter = 2, upgradeAfter = 5)
        val bad = snapshot(battery = 10)
        val good = snapshot()
        assertEquals(UiProfile.FULL, controller.update(bad, null, null))
        assertEquals(UiProfile.ECONOMY, controller.update(bad, null, null))

        repeat(4) { assertEquals(UiProfile.ECONOMY, controller.update(good, null, null)) }
        assertEquals(UiProfile.BALANCED, controller.update(good, null, null))
        repeat(4) { assertEquals(UiProfile.BALANCED, controller.update(good, null, null)) }
        assertEquals(UiProfile.FULL, controller.update(good, null, null))
    }

    @Test
    fun anInterruptedStreakDoesNotSwitchTheProfile() {
        val controller = AdaptiveController(downgradeAfter = 2, upgradeAfter = 5)
        val bad = snapshot(battery = 10)
        val good = snapshot()
        controller.update(bad, null, null)
        controller.update(good, null, null)
        assertEquals(UiProfile.FULL, controller.update(bad, null, null))
    }

    @Test
    fun aManualProfileWinsAndResets() {
        val controller = AdaptiveController()
        assertEquals(UiProfile.ECONOMY, controller.update(snapshot(), null, UiProfile.ECONOMY))
        assertEquals(UiProfile.ECONOMY, controller.current)
        controller.reset()
        assertEquals(UiProfile.FULL, controller.current)
    }

    @Test
    fun profilesBecomeCheaperStepByStep() {
        val all = UiProfile.values().toList()
        assertTrue(all.zipWithNext().all { (a, b) -> a.refreshMs < b.refreshMs && a.chartPoints > b.chartPoints })
        assertTrue(UiProfile.FULL.animations && UiProfile.BALANCED.animations && !UiProfile.ECONOMY.animations)
    }
}
