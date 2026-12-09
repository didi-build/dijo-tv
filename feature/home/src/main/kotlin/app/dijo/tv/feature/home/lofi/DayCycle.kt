package app.dijo.tv.feature.home.lofi

import java.time.Duration
import java.time.Instant

/**
 * How much of each time of day is showing. At most two neighbours are non-zero (night and dawn,
 * dawn and day, …) and they add up to 1, as in the design's loop.
 */
data class PhaseMix(val dawn: Float, val day: Float, val dusk: Float, val night: Float) {
    /** Blends one value per phase, in the design's order: dawn, day, dusk, night. */
    fun blend(values: List<Float>): Float = dawn * values[0] + day * values[1] + dusk * values[2] + night * values[3]

    companion object {
        val DAWN = PhaseMix(1f, 0f, 0f, 0f)
        val DAY = PhaseMix(0f, 1f, 0f, 0f)
        val DUSK = PhaseMix(0f, 0f, 1f, 0f)
        val NIGHT = PhaseMix(0f, 0f, 0f, 1f)
    }
}

/**
 * The real-time version of the design's 24 s loop. Dawn is fullest at sunrise and dusk at sunset;
 * day and night hold in between. The changes ease in and out, like the design's keyframes.
 *
 *     night ──60 min──▶ dawn (sunrise) ─15─ ──75 min──▶ day … day ──75 min──▶ dusk (sunset) ─15─ ──60 min──▶ night
 *
 * On a very short day the dawn→day and day→dusk changes are squeezed so they meet at solar noon.
 */
object DayCycle {
    val NIGHT_TO_DAWN: Duration = Duration.ofMinutes(60)
    val DAWN_HOLD: Duration = Duration.ofMinutes(15)
    val DAWN_TO_DAY: Duration = Duration.ofMinutes(75)
    val DAY_TO_DUSK: Duration = Duration.ofMinutes(75)
    val DUSK_HOLD: Duration = Duration.ofMinutes(15)
    val DUSK_TO_NIGHT: Duration = Duration.ofMinutes(60)

    fun mix(now: Instant, sun: SunTimes): PhaseMix = when (sun) {
        SunTimes.AlwaysUp -> PhaseMix.DAY
        SunTimes.AlwaysDown -> PhaseMix.NIGHT
        is SunTimes.RiseAndSet -> mix(now, sun.sunrise, sun.sunset)
    }

    private fun mix(now: Instant, sunrise: Instant, sunset: Instant): PhaseMix {
        val noon = sunrise.plus(Duration.between(sunrise, sunset).dividedBy(2))
        val dayFrom = sunrise.plus(DAWN_HOLD)
        val dayAt = minOf(dayFrom.plus(DAWN_TO_DAY), noon)
        val duskTo = sunset
        val duskFrom = maxOf(sunset.minus(DAY_TO_DUSK), noon)
        val nightFrom = sunset.plus(DUSK_HOLD)
        return when {
            now < sunrise.minus(NIGHT_TO_DAWN) -> PhaseMix.NIGHT
            now < sunrise -> between(now, sunrise.minus(NIGHT_TO_DAWN), sunrise).let { PhaseMix(it, 0f, 0f, 1 - it) }
            now < dayFrom -> PhaseMix.DAWN
            now < dayAt -> between(now, minOf(dayFrom, dayAt), dayAt).let { PhaseMix(1 - it, it, 0f, 0f) }
            now < duskFrom -> PhaseMix.DAY
            now < duskTo -> between(now, duskFrom, duskTo).let { PhaseMix(0f, 1 - it, it, 0f) }
            now < nightFrom -> PhaseMix.DUSK
            now < nightFrom.plus(DUSK_TO_NIGHT) ->
                between(now, nightFrom, nightFrom.plus(DUSK_TO_NIGHT)).let { PhaseMix(0f, 0f, 1 - it, it) }
            else -> PhaseMix.NIGHT
        }
    }

    /** 0 at [from], 1 at [to], eased in and out. */
    private fun between(now: Instant, from: Instant, to: Instant): Float {
        val span = Duration.between(from, to).toMillis()
        if (span <= 0) return 1f
        val x = (Duration.between(from, now).toMillis().toDouble() / span).coerceIn(0.0, 1.0)
        return easeInOut(x).toFloat()
    }

    /** CSS `ease-in-out`, cubic-bezier(.42, 0, .58, 1): the curve the design's keyframes use. */
    internal fun easeInOut(x: Double): Double {
        // Solve bx(s) = x for s by bisection (bx is monotonic), then return by(s).
        fun bezier(s: Double, p1: Double, p2: Double) = 3 * (1 - s) * (1 - s) * s * p1 + 3 * (1 - s) * s * s * p2 + s * s * s
        var lo = 0.0
        var hi = 1.0
        repeat(40) {
            val mid = (lo + hi) / 2
            if (bezier(mid, 0.42, 0.58) < x) lo = mid else hi = mid
        }
        return bezier((lo + hi) / 2, 0.0, 1.0)
    }
}
