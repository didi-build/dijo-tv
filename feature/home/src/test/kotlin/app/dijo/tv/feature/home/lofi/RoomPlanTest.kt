package app.dijo.tv.feature.home.lofi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoomPlanTest {
    private val manifest = LofiTestData.manifest
    private val fullMoon = MoonPhase(0.5)

    private fun plan(mix: PhaseMix, look: LofiWeather = LofiWeather.CLEAR, moon: MoonPhase = fullMoon) =
        RoomPlan.of(LofiScene(manifest, mix, look, moon), manifest)

    private fun RoomPlan.alphaOf(layer: String): Float? =
        (back.flatMap { it.layers } + front.flatMap { it.layers } + body + lamplit + light).firstOrNull { it.layer == layer }?.alpha

    @Test
    fun `a clear day is put together like the export's own check`() {
        val p = plan(PhaseMix.DAY)
        assertEquals(listOf(RoomPlan.PhaseGroup(1f, listOf(
            RoomPlan.LayerDraw("back_day", 1f), RoomPlan.LayerDraw("potshade_day", 1f), RoomPlan.LayerDraw("sunshade_day", 1f),
        ))), p.back)
        assertEquals(listOf(RoomPlan.LayerDraw("body_day", 1f)), p.body)
        assertEquals(listOf("front_day", "tint_day"), p.front.single().layers.map { it.layer })
        assertEquals(emptyList(), p.lamplit, "no lamp light by day")
        assertEquals(listOf(RoomPlan.LayerDraw("sunlight_day", 1f), RoomPlan.LayerDraw("wash", 1f)), p.light, "lamps are off by day")
        assertEquals(RoomPlan.Grade(1f, 1f), p.grade)
    }

    @Test
    fun `only images the export made are drawn`() {
        for (mix in listOf(PhaseMix.DAWN, PhaseMix.DAY, PhaseMix.DUSK, PhaseMix.NIGHT, PhaseMix(0f, 0f, 0.4f, 0.6f))) {
            for (look in LofiWeather.entries) {
                val p = plan(mix, look)
                val all = p.back.flatMap { it.layers } + p.front.flatMap { it.layers } + p.body + p.lamplit + p.light
                all.forEach { assertTrue(it.layer in manifest.layers, "${it.layer} at $mix in $look") }
            }
        }
    }

    @Test
    fun `heavy rain weakens window light and pot shadows, but contact shadows keep 35 percent`() {
        val p = plan(PhaseMix.DAY, LofiWeather.HEAVY_RAIN)
        assertEquals(0.14f, p.alphaOf("potshade_day")!!, 1e-4f)
        assertEquals(0.35f, p.alphaOf("sunshade_day")!!, 1e-4f)
        assertEquals(0.14f, p.alphaOf("tint_day")!!, 1e-4f)
        assertEquals(0.14f, p.alphaOf("sunlight_day")!!, 1e-4f)
        assertEquals(0.45f, p.alphaOf("wash")!!, 1e-4f)
        assertEquals(0.55f, p.alphaOf("lamps")!!, 1e-4f, "lamps come on in the gloom")
        assertTrue(p.grade.brightness < 1f && p.grade.saturation < 1f)
    }

    @Test
    fun `moonlight on the floor follows the moon and the clouds`() {
        val full = plan(PhaseMix.NIGHT, moon = MoonPhase(0.5)).alphaOf("sunlight_night")!!
        val crescent = plan(PhaseMix.NIGHT, moon = MoonPhase(0.1)).alphaOf("sunlight_night")!!
        val cloudy = plan(PhaseMix.NIGHT, LofiWeather.CLOUDY, MoonPhase(0.5)).alphaOf("sunlight_night")!!
        assertEquals(0.30f, full, 1e-4f)
        assertTrue(crescent < full)
        assertEquals(0.30f * 0.3f, cloudy, 1e-4f)
    }

    @Test
    fun `between two phases the earlier is drawn fully and the later fades in over it`() {
        val p = plan(PhaseMix(0f, 0f, 0.25f, 0.75f))
        assertEquals(listOf(1f, 0.75f), p.back.map { it.alpha })
        assertEquals(listOf("back_dusk", "back_night"), p.back.map { it.layers.first().layer })
        assertEquals(listOf(RoomPlan.LayerDraw("body_dusk", 1f), RoomPlan.LayerDraw("body_night", 0.75f)), p.body)
        assertEquals(listOf(RoomPlan.LayerDraw("lamplit_dusk", 0.25f), RoomPlan.LayerDraw("lamplit_night", 0.75f)), p.lamplit)
    }

    @Test
    fun `night into dawn wraps round the cycle`() {
        val p = plan(PhaseMix(0.4f, 0f, 0f, 0.6f))
        assertEquals(listOf("back_night", "back_dawn"), p.back.map { it.layers.first().layer })
        assertEquals(listOf(1f, 0.4f), p.back.map { it.alpha })
    }
}
