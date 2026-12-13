package ua.kpi.practical_example_10

import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ua.kpi.practical_example_10.network.dto.ErrorEnvelopeDto
import ua.kpi.practical_example_10.network.dto.LampDto
import ua.kpi.practical_example_10.network.dto.LampListDto
import ua.kpi.practical_example_10.network.dto.TelemetryDto
import ua.kpi.practical_example_10.network.fake.Access
import ua.kpi.practical_example_10.network.fake.AllowAllGuard
import ua.kpi.practical_example_10.network.fake.FakeJson
import ua.kpi.practical_example_10.network.fake.FakeLightingServer
import ua.kpi.practical_example_10.network.fake.FakeRequest
import ua.kpi.practical_example_10.network.fake.FakeResponse
import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_10.network.fake.RequestGuard

class FakeLightingServerTest {

    private val gson = Gson()

    private fun server(guard: RequestGuard = AllowAllGuard) =
        FakeLightingServer(guard = guard, baseLatencyMs = 0, timeoutDelayMs = 0, slowDelayMs = 40)

    private fun call(
        server: FakeLightingServer,
        method: String,
        path: String,
        body: String? = null,
        query: Map<String, String> = emptyMap()
    ) = server.handle(FakeRequest(method, "/api/v1/$path", query, emptyMap(), body))

    private val validBody =
        """{"name":"Бра","zone":"Спальня","nominal_power_w":8.0,"brightness_percent":40,"is_on":true,"hours_per_day":3.0,"motion_sensor":false,"mode":"DAY"}"""

    @Test
    fun list_returnsSeededLampsWithTotal() {
        val response = call(server(), "GET", "lamps")
        assertEquals(200, response.code)
        val dto = gson.fromJson(response.body, LampListDto::class.java)
        assertEquals(6, dto.total)
        assertEquals(6, dto.lamps!!.size)
        assertNotNull(dto.updatedAt)
    }

    @Test
    fun list_canBeFilteredByZone() {
        val response = call(server(), "GET", "lamps", query = mapOf("zone" to "Вітальня"))
        val dto = gson.fromJson(response.body, LampListDto::class.java)
        assertEquals(2, dto.total)
        assertTrue(dto.lamps!!.all { it?.zone == "Вітальня" })
    }

    @Test
    fun create_assignsNextIdAndReturns201() {
        val s = server()
        val response = call(s, "POST", "lamps", validBody)
        assertEquals(201, response.code)
        assertEquals("/api/v1/lamps/7", response.headers["Location"])
        assertEquals(7L, gson.fromJson(response.body, LampDto::class.java).id)
        assertEquals(7, s.snapshot().size)
    }

    @Test
    fun create_withInvalidData_returns422WithFieldMessages() {
        val body = """{"name":"A","zone":"Підвал","nominal_power_w":0,"brightness_percent":120}"""
        val response = call(server(), "POST", "lamps", body)
        assertEquals(422, response.code)
        val error = gson.fromJson(response.body, ErrorEnvelopeDto::class.java).error!!
        assertEquals("validation_failed", error.code)
        assertEquals(setOf("name", "zone", "nominal_power_w", "brightness_percent"), error.fields!!.keys)
    }

    @Test
    fun create_withEmptyOrBrokenBody_returns400() {
        assertEquals(400, call(server(), "POST", "lamps", null).code)
        assertEquals(400, call(server(), "POST", "lamps", "{oops").code)
    }

    @Test
    fun get_updateAndPatch_workOnExistingLamp() {
        val s = server()
        assertEquals(200, call(s, "GET", "lamps/2").code)
        assertEquals(200, call(s, "PUT", "lamps/2", validBody).code)
        assertEquals("Бра", s.snapshot().first { it.id == 2L }.name)

        val patch = call(s, "PATCH", "lamps/2/state", """{"is_on":false,"brightness_percent":10}""")
        assertEquals(200, patch.code)
        val lamp = s.snapshot().first { it.id == 2L }
        assertEquals(false, lamp.isOn)
        assertEquals(10, lamp.brightnessPercent)
        assertEquals("Бра", lamp.name)
    }

    @Test
    fun patch_withBrightnessOutOfRange_returns422() {
        assertEquals(422, call(server(), "PATCH", "lamps/1/state", """{"brightness_percent":101}""").code)
    }

    @Test
    fun missingLamp_returns404ForEveryMethod() {
        val s = server()
        assertEquals(404, call(s, "GET", "lamps/99").code)
        assertEquals(404, call(s, "PUT", "lamps/99", validBody).code)
        assertEquals(404, call(s, "DELETE", "lamps/99").code)
        assertEquals(404, call(s, "PATCH", "lamps/99/state", """{"is_on":true}""").code)
        assertEquals(404, call(s, "GET", "lamps/abc").code)
    }

    @Test
    fun delete_returns204AndRemovesLamp() {
        val s = server()
        val response = call(s, "DELETE", "lamps/1")
        assertEquals(204, response.code)
        assertEquals("", response.body)
        assertEquals(5, s.snapshot().size)
    }

    @Test
    fun unknownRouteAndMethod_areReported() {
        assertEquals(404, call(server(), "GET", "unknown").code)
        assertEquals(405, call(server(), "POST", "lamps/1").code)
    }

    @Test
    fun applyMode_updatesAllLamps_andRejectsUnknownMode() {
        val s = server()
        val ok = call(s, "POST", "modes/apply", """{"mode":"NIGHT"}""")
        assertEquals(200, ok.code)
        assertTrue(s.snapshot().all { it.brightnessPercent == 15 && it.isOn })
        assertEquals(422, call(s, "POST", "modes/apply", """{"mode":"DISCO"}""").code)
    }

    @Test
    fun telemetry_sumsCurrentPower() {
        val s = server()
        val dto = gson.fromJson(call(s, "GET", "lamps/telemetry").body, TelemetryDto::class.java)
        assertEquals(6, dto.items!!.size)
        assertEquals(s.snapshot().sumOf { it.currentPowerW }, dto.totalPowerW!!, 0.0001)
    }

    @Test
    fun offlineMode_throwsUnknownHost() {
        val s = server()
        s.setMode(NetworkMode.OFFLINE)
        assertTrue(call(s, "GET", "lamps").failure is UnknownHostException)
    }

    @Test
    fun timeoutMode_throwsSocketTimeout() {
        val s = server()
        s.setMode(NetworkMode.TIMEOUT)
        assertTrue(call(s, "GET", "lamps").failure is SocketTimeoutException)
    }

    @Test
    fun serverErrorAndUnavailableModes_returnErrorEnvelopes() {
        val s = server()
        s.setMode(NetworkMode.SERVER_ERROR)
        val failure = call(s, "GET", "lamps")
        assertEquals(500, failure.code)
        assertEquals("internal_error", gson.fromJson(failure.body, ErrorEnvelopeDto::class.java).error!!.code)

        s.setMode(NetworkMode.UNAVAILABLE)
        val unavailable = call(s, "GET", "lamps")
        assertEquals(503, unavailable.code)
        assertEquals("5", unavailable.headers["Retry-After"])
    }

    @Test
    fun flakyMode_failsTwiceThenRecovers() {
        val s = server()
        s.setMode(NetworkMode.FLAKY)
        assertEquals(2, s.flakyFailuresLeft.value)
        assertEquals(503, call(s, "GET", "lamps").code)
        assertEquals(503, call(s, "GET", "lamps").code)
        assertEquals(0, s.flakyFailuresLeft.value)
        assertEquals(200, call(s, "GET", "lamps").code)
        s.setMode(NetworkMode.FLAKY)
        assertEquals(503, call(s, "GET", "lamps").code)
    }

    @Test
    fun badJsonMode_truncatesSuccessfulBodies() {
        val s = server()
        s.setMode(NetworkMode.BAD_JSON)
        val response = call(s, "GET", "lamps")
        assertEquals(200, response.code)
        try {
            gson.fromJson(response.body, LampListDto::class.java)
            fail("truncated JSON must not parse")
        } catch (expected: JsonParseException) {
            assertTrue(response.body.isNotEmpty())
        }
    }

    @Test
    fun slowMode_addsDelay() {
        val s = server()
        s.setMode(NetworkMode.SLOW)
        assertEquals(40L, call(s, "GET", "lamps").delayMs)
        s.setMode(NetworkMode.NORMAL)
        assertEquals(0L, call(s, "GET", "lamps").delayMs)
        assertNull(call(s, "GET", "lamps").failure)
    }

    @Test
    fun guard_decidesAccessPerRoute() {
        val required = mutableListOf<Access>()
        val guard = RequestGuard { _, access ->
            required.add(access)
            FakeJson.error(401, "unauthorized", "Потрібен вхід")
        }
        val s = server(guard)
        assertEquals(401, call(s, "GET", "lamps").code)
        assertEquals(401, call(s, "DELETE", "lamps/1").code)
        assertEquals(listOf(Access.USER, Access.ADMIN), required)
        assertEquals(6, s.snapshot().size)
    }

    @Test
    fun requestCounter_countsEveryCall() {
        val s = server()
        call(s, "GET", "lamps")
        call(s, "GET", "lamps")
        assertEquals(2, s.requestCount)
    }

    @Test
    fun response_helpers_buildExpectedShapes() {
        assertEquals(FakeResponse(204), FakeJson.empty())
        assertEquals(201, FakeJson.ok(mapOf("a" to 1), code = 201).code)
    }
}
