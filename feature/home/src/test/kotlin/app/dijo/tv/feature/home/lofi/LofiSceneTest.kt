package app.dijo.tv.feature.home.lofi

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.math.abs

class LofiSceneTest {
    private val manifest = LofiTestData.manifest
    private val moon = MoonPhase(0.5)
    private val phases = listOf(PhaseMix.DAWN, PhaseMix.DAY, PhaseMix.DUSK, PhaseMix.NIGHT)

    /**
     * Written by `design/lofi/export/parity.sh`: each look's keyframes after the design's own weather
     * adjustments. Every value the scene gives must match, for all 12 looks and all four phases.
     */
    @Test
    fun `every look matches the design at every time of day`() {
        val text = javaClass.classLoader!!.getResource("lofi/keyframes-by-weather.json")!!.readText()
        val byWeather = Json.parseToJsonElement(text).jsonObject
        var checked = 0
        for (look in LofiWeather.entries) {
            val keyframes = byWeather.getValue(look.key).jsonObject
            for ((name, k) in keyframes) {
                val prop = k.jsonObject.getValue("prop").jsonPrimitive.content
                val values = k.jsonObject.getValue("values").jsonArray.map { it.jsonPrimitive.content }
                phases.forEachIndexed { i, mix ->
                    val scene = LofiScene(manifest, mix, look, moon)
                    val where = "${look.key} $name phase $i"
                    when (prop) {
                        "opacity" -> assertEquals(values[i].toFloat(), scene.opacity(name), 1e-3f, where)
                        "transform" -> assertEquals(Point.parseTranslate(values[i]), scene.offset(name), where)
                        "filter" -> {
                            val want = CssFilter.parse(values[i])
                            val got = scene.filter(name)
                            assertEquals(want.brightness, got.brightness, 1e-3f, where)
                            assertEquals(want.sepia, got.sepia, 1e-3f, where)
                            assertEquals(want.saturate, got.saturate, 1e-3f, where)
                            assertEquals(want.hueRotate, got.hueRotate, 1e-3f, where)
                        }
                        "fill" -> {
                            val got = if (name == "wx-fogtone") scene.fogColor() else scene.sheetColor()
                            assertEquals(values[i].removePrefix("#").toInt(16), got, where)
                        }
                        else -> error("$where: unexpected property $prop")
                    }
                    checked++
                }
            }
        }
        assertEquals(true, checked > 12 * 34 * 4, "checked $checked values")
    }

    @Test
    fun `between two phases values blend by the mix`() {
        val halfway = PhaseMix(0f, 0.5f, 0.5f, 0f)
        val scene = LofiScene(manifest, halfway, LofiWeather.CLEAR, moon)
        assertEquals((1f + 0.15f) / 2, scene.opacity("tod-wash"), 1e-4f)
        assertEquals(Point((1000f + 975f) / 2, (60f + 322f) / 2), scene.offset("tod-sun"))
    }

    @Test
    fun `the sun can be placed at the live mix, between frames`() {
        val frame = LofiScene(manifest, PhaseMix.DAY, LofiWeather.CLEAR, moon)
        assertEquals(Point(1000f, 60f), frame.offset("tod-sun"))
        assertEquals(Point(975f, 322f), frame.offset("tod-sun", PhaseMix.DUSK))
    }

    @Test
    fun `followed second by second, the sun glides rather than jumps`() {
        val noon = Instant.parse("2026-12-10T12:00:00Z")
        val sun = SunTimes.RiseAndSet(noon.minusSeconds(5 * 3600), noon.plusSeconds(5 * 3600))
        val scene = LofiScene(manifest, PhaseMix.DAY, LofiWeather.CLEAR, moon)
        // across the whole slide from day into dusk, before sunset
        var at = scene.offset("tod-sun", DayCycle.mix(noon, sun))
        for (s in 1..5 * 3600L) {
            val next = scene.offset("tod-sun", DayCycle.mix(noon.plusSeconds(s), sun))
            assertTrue(abs(next.x - at.x) < 0.2f && abs(next.y - at.y) < 0.2f, "moved from $at to $next at +$s s")
            at = next
        }
        assertEquals(975f, at.x, 0.01f)
        assertEquals(322f, at.y, 0.01f)
    }

    @Test
    fun `at puts the clock, the sun and the moon together`() {
        val noon = Instant.parse("2026-12-09T17:00:00Z")
        val sun = SunTimes.RiseAndSet(Instant.parse("2026-12-09T12:45:00Z"), Instant.parse("2026-12-09T21:42:00Z"))
        val scene = LofiScene.at(manifest, noon, sun, LofiWeather.SNOW)
        assertEquals(PhaseMix.DAY, scene.mix)
        assertEquals(MoonPhase.at(noon), scene.moon)
        assertEquals("Snow", scene.weather.name)
    }
}
