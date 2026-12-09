package app.dijo.tv.feature.home.lofi

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Today's sunrise and sunset, worked out on the TV from the date and the weather location, so the room
 * follows the real sky even offline. NOAA's solar equations; good to about a minute at Toronto's latitude.
 */
sealed interface SunTimes {
    data class RiseAndSet(val sunrise: Instant, val sunset: Instant) : SunTimes

    /** Midnight sun: the sun never sets today. */
    data object AlwaysUp : SunTimes

    /** Polar night: the sun never rises today. */
    data object AlwaysDown : SunTimes

    companion object {
        /** [date] is the local calendar day; [longitude] is east-positive. */
        fun of(date: LocalDate, latitude: Double, longitude: Double): SunTimes {
            // Julian centuries since J2000, taken at the location's solar noon.
            val julianDay = date.toEpochDay() + EPOCH_JULIAN_DAY + 0.5 - longitude / 360.0
            val t = (julianDay - J2000) / 36525.0

            val meanLong = Math.toRadians((280.46646 + t * (36000.76983 + t * 0.0003032)).mod(360.0))
            val meanAnomaly = Math.toRadians(357.52911 + t * (35999.05029 - 0.0001537 * t))
            val eccentricity = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
            val center = sin(meanAnomaly) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
                sin(2 * meanAnomaly) * (0.019993 - 0.000101 * t) +
                sin(3 * meanAnomaly) * 0.000289
            val omega = Math.toRadians(125.04 - 1934.136 * t)
            val apparentLong = Math.toRadians(Math.toDegrees(meanLong) + center - 0.00569 - 0.00478 * sin(omega))
            val obliquity = Math.toRadians(
                23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0 +
                    0.00256 * cos(omega),
            )
            val declination = asin(sin(obliquity) * sin(apparentLong))

            val y = tan(obliquity / 2).let { it * it }
            val equationOfTime = 4 * Math.toDegrees(
                y * sin(2 * meanLong) - 2 * eccentricity * sin(meanAnomaly) +
                    4 * eccentricity * y * sin(meanAnomaly) * cos(2 * meanLong) -
                    0.5 * y * y * sin(4 * meanLong) - 1.25 * eccentricity * eccentricity * sin(2 * meanAnomaly),
            )

            val lat = Math.toRadians(latitude)
            // The sun's centre 0.833° below the horizon: refraction plus the disc's radius.
            val cosHourAngle = cos(Math.toRadians(90.833)) / (cos(lat) * cos(declination)) - tan(lat) * tan(declination)
            if (cosHourAngle > 1) return AlwaysDown
            if (cosHourAngle < -1) return AlwaysUp
            val halfDayMinutes = 4 * Math.toDegrees(acos(cosHourAngle))

            val noonUtcMinutes = 720 - 4 * longitude - equationOfTime
            val midnightUtc = date.atStartOfDay().toInstant(ZoneOffset.UTC)
            fun at(minutes: Double) = midnightUtc.plusMillis((minutes * 60_000).toLong())
            return RiseAndSet(at(noonUtcMinutes - halfDayMinutes), at(noonUtcMinutes + halfDayMinutes))
        }

        private const val EPOCH_JULIAN_DAY = 2440587.5
        private const val J2000 = 2451545.0
    }
}
