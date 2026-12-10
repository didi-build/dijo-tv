package app.dijo.tv.feature.home.lofi

import app.dijo.tv.core.model.WeatherCondition
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/** Where the TV is, for today's sunrise and sunset. Never leaves the TV. */
data class LatLon(val latitude: Double, val longitude: Double)

/**
 * What the room shows at one moment: the time-of-day mix, the moon and the weather's look, rounded
 * so that a new [LofiFrame] is drawn only when the picture would visibly change (about every minute
 * while the light changes, rarely otherwise).
 */
data class LofiMoment(val mix: PhaseMix, val moon: MoonPhase, val look: LofiWeather) {
    fun scene(manifest: LofiManifest) = LofiScene(manifest, mix, look, moon)

    companion object {
        /** 1/200 of a change in the light is too small to see; at the slowest fade that is under a minute. */
        private const val STEPS = 200.0

        /**
         * [now] in the TV's time zone, at [place] (null: sunrise 7:00 and sunset 19:00, so the room still
         * follows a day), in the weather [condition] (null: clear).
         */
        fun at(now: ZonedDateTime, place: LatLon?, condition: WeatherCondition?): LofiMoment {
            val sun = sunTimes(now, place)
            val instant = now.toInstant()
            return LofiMoment(DayCycle.mix(instant, sun).rounded(), MoonPhase(round(MoonPhase.at(instant).phase)), LofiWeather.of(condition))
        }

        /** Today's sunrise and sunset at [place] (null: 7:00 and 19:00 in [now]'s time zone). */
        fun sunTimes(now: ZonedDateTime, place: LatLon?): SunTimes = if (place != null) {
            SunTimes.of(now.toLocalDate(), place.latitude, place.longitude)
        } else {
            SunTimes.RiseAndSet(at(now, SUNRISE), at(now, SUNSET))
        }

        private fun at(now: ZonedDateTime, time: LocalTime): Instant = now.toLocalDate().atTime(time).atZone(now.zone).toInstant()

        private fun round(x: Double) = (x * STEPS).roundToInt() / STEPS

        /** Each share rounded, then the largest adjusted so they still add up to 1. */
        private fun PhaseMix.rounded(): PhaseMix {
            val r = listOf(dawn, day, dusk, night).map { round(it.toDouble()).toFloat() }.toMutableList()
            val largest = r.indices.maxBy { r[it] }
            r[largest] = 1f - (r.sum() - r[largest])
            return PhaseMix(r[0], r[1], r[2], r[3])
        }

        private val SUNRISE = LocalTime.of(7, 0)
        private val SUNSET = LocalTime.of(19, 0)

    }
}
