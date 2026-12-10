package app.dijo.tv.feature.home.lofi

import java.time.Instant

/**
 * Everything that decides how the Lo-fi room looks at one moment: the time-of-day mix, the weather
 * look and the moon. Values come from the manifest's keyframes, adjusted by the weather the way
 * the design does it (`wx_vals` in `design/lofi/wx_block.py`), then blended by [mix].
 */
class LofiScene(
    private val manifest: LofiManifest,
    val mix: PhaseMix,
    val look: LofiWeather,
    val moon: MoonPhase,
) {
    val weather: WeatherSettings = manifest.weather(look)

    /** A keyframe's opacity now: the room's from the manifest, the weather layers' from [WEATHER_OPACITY]. */
    fun opacity(name: String): Float {
        val values = (manifest.keyframes[name] as? Keyframe.Opacity)?.values?.let { adjustOpacity(name, it) }
            ?: if (name == "wx-moonthru") listOf(0f, 0f, 0f, weather.thru) else WEATHER_OPACITY[name]
            ?: error("no opacity keyframe $name")
        return mix.blend(values)
    }

    /** A keyframe's position now (the sun's path), or at another [at] mix, such as the live one between frames. */
    fun offset(name: String, at: PhaseMix = mix): Point {
        val k = manifest.keyframes[name] as? Keyframe.Offset ?: error("no position keyframe $name")
        return Point(at.blend(k.values.map { it.x }), at.blend(k.values.map { it.y }))
    }

    /** A keyframe's colour filter now (room, clouds, roofs). */
    fun filter(name: String): CssFilter {
        val v = (manifest.keyframes[name] as? Keyframe.Filter)?.values?.let { adjustFilter(name, it) }
            ?: WEATHER_FILTER[name] ?: error("no filter keyframe $name")
        return CssFilter(
            brightness = mix.blend(v.map { it.brightness }),
            sepia = mix.blend(v.map { it.sepia }),
            saturate = mix.blend(v.map { it.saturate }),
            hueRotate = mix.blend(v.map { it.hueRotate }),
        )
    }

    /** Overcast sheet colour now, as 0xRRGGBB. */
    fun sheetColor(): Int = blendColor(manifest.tones[weather.tone] ?: error("no tone ${weather.tone}"))

    /** Fog band colour now, as 0xRRGGBB. */
    fun fogColor(): Int = blendColor(FOG_TONE)

    private fun blendColor(hex: List<String>): Int {
        val rgb = hex.map { it.removePrefix("#").toInt(16) }
        fun channel(shift: Int) = Math.round(mix.blend(rgb.map { ((it shr shift) and 0xFF).toFloat() })).coerceIn(0, 255)
        return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private fun adjustOpacity(name: String, v: List<Float>): List<Float> {
        val d = weather.direct
        val lamps = weather.lamps
        return when (name) {
            in DIRECT_LIGHT -> v.map { it * d }
            in CONTACT_SHADOWS -> v.map { it * maxOf(d, 0.35f) } // a soft contact shadow stays under grey skies
            in SKY_LIGHTS -> v.map { it * weather.sunvis }
            "tod-wash" -> v.map { it * weather.wash }
            "tod-lamps" -> lamps
            "tod-hi-lamp" -> listOf(v[0], maxOf(v[1], lamps[1] * 0.5f), v[2], v[3])
            "tod-shade-lamp" -> listOf(v[0], maxOf(v[1], lamps[1] * 0.35f), v[2], v[3])
            "tod-citylights" -> if (weather.fog) v.map { it * 0.45f } else v
            else -> v
        }
    }

    private fun adjustFilter(name: String, v: List<CssFilter>): List<CssFilter> {
        val g = weather.gloom
        return when (name) {
            "tod-room" -> {
                // Day darkens most, night least: night is already dark.
                val bf = listOf(1 - 0.15f * g, 1 - 0.24f * g, 1 - 0.15f * g, 1 - 0.06f * g)
                v.mapIndexed { i, f -> f.copy(brightness = f.brightness * bf[i], saturate = f.saturate * (1 - 0.3f * g)) }
            }
            "tod-clouds" -> v.map { it.copy(brightness = it.brightness * (1 - 0.3f * g), saturate = it.saturate * (1 - 0.7f * g)) }
            "tod-roofs" -> v.map { it.copy(brightness = it.brightness * (1 - 0.3f * g), saturate = it.saturate * (1 - 0.8f * g)) }
            else -> v
        }
    }

    companion object {
        private val DIRECT_LIGHT = setOf(
            "tod-patch-dawn", "tod-patch-day", "tod-patch-dusk",
            "tod-pots-dawn", "tod-pots-day", "tod-pots-dusk",
            "tod-shade-dawn", "tod-hi-win",
        )
        private val CONTACT_SHADOWS = setOf("tod-bshadow-dawn", "tod-bshadow-day", "tod-dshadow-dawn", "tod-dshadow-day")
        private val SKY_LIGHTS = setOf("tod-patch-night", "tod-stars", "tod-moon")

        /**
         * The weather layers' keyframes (`design/lofi/wx_block.py`). They are the same for every look,
         * so the manifest (exported for clear skies) does not carry them; LofiSceneTest checks them
         * against the design for all 12 looks. `wx-moonthru` follows the look's [WeatherSettings.thru].
         */
        private val WEATHER_OPACITY = mapOf(
            "wx-masses" to listOf(1f, 1f, 1f, 0.45f), // cloud masses fade at night
            "wx-rainvis" to listOf(0.85f, 1f, 0.85f, 0.6f),
            "wx-dropvis" to listOf(0.85f, 1f, 0.85f, 0.55f),
            "wx-snowvis" to listOf(0.9f, 1f, 0.9f, 0.6f),
            "wx-thru-warm" to listOf(0.6f, 0f, 0.7f, 0f), // warm part of the sun's glow through cloud
        )
        private val WEATHER_FILTER = mapOf(
            "wx-mound" to listOf(0.85f, 1f, 0.78f, 0.4f).map { CssFilter(brightness = it) },
        )
        private val FOG_TONE = listOf("#BDB2BA", "#D6DBE2", "#B6A6AB", "#2E354C")

        /** The scene for [now] at a place, with the weather code's look (or clear without one). */
        fun at(manifest: LofiManifest, now: Instant, sun: SunTimes, look: LofiWeather): LofiScene =
            LofiScene(manifest, DayCycle.mix(now, sun), look, MoonPhase.at(now))
    }
}
