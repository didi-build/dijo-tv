package app.dijo.tv.feature.home.lofi

import app.dijo.tv.core.model.WeatherCodes
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LofiManifestTest {
    private val manifest = LofiTestData.manifest

    @Test
    fun `every layer's image is in the assets and sits on the canvas`() {
        assertEquals(91, manifest.layers.size) // 31 for the room, 60 for the swaying pieces (Dec 11)
        assertTrue(File(LofiTestData.assets, manifest.cloudSprite.file).isFile, "missing cloud sprite")
        for ((name, layer) in manifest.layers) {
            assertTrue(File(LofiTestData.assets, layer.file).isFile, "missing image for $name")
            assertTrue(layer.x >= 0 && layer.y >= 0 && layer.x + layer.w <= 1280.5f && layer.y + layer.h <= 720.5f, "$name is off the canvas")
        }
        assertEquals(LofiManifest.Blend.OVERLAY, manifest.layers.getValue("lamplit_night").blend)
        assertEquals(LofiManifest.Blend.SCREEN, manifest.layers.getValue("sunlight_day").blend)
    }

    @Test
    fun `keyframes are typed as opacity, the sun's path and colour filters`() {
        assertEquals(Keyframe.Opacity(listOf(0f, 0f, 0f, 1f)), manifest.keyframes["tod-moon"])
        assertEquals(Point(1000f, 60f), (manifest.keyframes.getValue("tod-sun") as Keyframe.Offset).values[1])
        val room = (manifest.keyframes.getValue("tod-room") as Keyframe.Filter).values
        assertEquals(CssFilter(brightness = 0.8f, sepia = 0.28f, saturate = 1.15f, hueRotate = -12f), room[0])
        val roofs = (manifest.keyframes.getValue("tod-roofs") as Keyframe.Filter).values
        assertEquals(0f, roofs[0].hueRotate, "no hue-rotate means none")
    }

    @Test
    fun `there are settings for each of the 12 looks`() {
        assertEquals(LofiWeather.entries.map { it.key }.toSet(), manifest.weathers.keys)
        val storm = manifest.weather(LofiWeather.THUNDERSTORM)
        assertTrue(storm.bolt)
        assertEquals(3, storm.rain.size)
        assertEquals(manifest.tones.keys, manifest.weathers.values.map { it.tone }.toSet() + manifest.tones.keys)
    }

    @Test
    fun `each weather code reaches the look whose board lists it`() {
        // The boards name their codes ("codes 61, 63, 80, 81", "codes 95–99"); the header's mapping must agree.
        fun listed(codes: String): Set<Int> = Regex("""(\d+)(?:–(\d+))?""").findAll(codes).flatMap { m ->
            val from = m.groupValues[1].toInt()
            val to = m.groupValues[2].ifEmpty { m.groupValues[1] }.toInt()
            (from..to).asSequence()
        }.toSet()
        for (code in 0..99) {
            for (isDay in listOf(true, false)) {
                val condition = WeatherCodes.lookOf(code, isDay)?.condition ?: continue
                val look = LofiWeather.of(condition)
                assertTrue(code in listed(manifest.weather(look).codes), "code $code → $look, whose board does not list it")
            }
        }
    }

    @Test
    fun `no weather draws the room clear`() {
        assertEquals(LofiWeather.CLEAR, LofiWeather.of(null))
    }

    @Test
    fun `a manifest from a newer export is refused rather than misread`() {
        assertFailsWith<IllegalArgumentException> { LofiManifest.parse("""{"version": 2}""") }
    }

    @Test
    fun `each look carries its own shapes from the design`() {
        val heavyRain = manifest.weather(LofiWeather.HEAVY_RAIN).layout
        assertEquals(listOf(50, 56, 30), heavyRain.rain.map { it.points.size }, "streaks per sheet, as the look's settings say")
        assertEquals(80, heavyRain.drops.size)
        assertEquals(8, heavyRain.trickles.size)
        assertEquals(7, heavyRain.masses.size)
        val snow = manifest.weather(LofiWeather.SNOW).layout
        assertEquals(3, snow.mound.size, "snow on the sill under each pane column")
        assertEquals(listOf(40, 30, 14), snow.snow.map { it.points.size })
        assertEquals(1, manifest.weather(LofiWeather.SLEET).layout.pellets.size)
        assertEquals(4, manifest.weather(LofiWeather.PARTLY_CLOUDY).layout.clouds.size, "partly cloudy adds four clouds")
        assertEquals(WeatherLayout(), manifest.weather(LofiWeather.CLEAR).layout, "a clear sky adds nothing")
        for (look in LofiWeather.entries) {
            val wx = manifest.weather(look)
            assertEquals(wx.rain.size, wx.layout.rain.size, "$look rain sheets")
            assertEquals(wx.snow.size, wx.layout.snow.size, "$look snow sheets")
            assertEquals(wx.drops, wx.layout.drops.size, "$look drops")
        }
    }

    @Test
    fun `the swaying pieces turn about their own origins, at the design's speeds`() {
        val sway = LofiTestData.manifest.sway
        val periods = sway.pieces.associate { it.name to it.period }
        assertEquals(mapOf("curtain_left" to 9f, "pothos" to 5f, "bird" to 8f, "fiddle" to 10f, "curtain_right" to 10f, "monstera" to 11f, "corner" to 6f), periods)
        assertEquals(listOf(610f, 0f), sway.pieces.first { it.name == "pothos" }.origin)
        assertTrue(sway.pieces.all { it.degrees == 1.5f })
        assertEquals(sway.pieces.map { it.name }.toSet(), sway.clusters.flatMap { it.pieces }.toSet(), "every piece is in one cluster")
    }
}
