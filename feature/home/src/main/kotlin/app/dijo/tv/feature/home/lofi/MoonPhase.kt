package app.dijo.tv.feature.home.lofi

import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos

/**
 * The moon's phase, as the design's `moonShape` works it out: [phase] is 0 at new moon and 0.5 at full.
 * Mean synodic month from a known new moon, so it can be up to about half a day off; fine for a picture.
 */
data class MoonPhase(val phase: Double) {
    /** How much of the disc is lit, 0 to 1. */
    val lit: Double get() = (1 - cos(2 * PI * phase)) / 2

    /** Growing towards full: lit on the right (northern hemisphere). */
    val waxing: Boolean get() = phase < 0.5

    /** Opacity of the soft halo around the moon. */
    val glow: Float get() = (0.06 + 0.3 * lit).toFloat()

    /** Opacity of the moonlight patch on the floor. */
    val floorLight: Float get() = (0.05 + 0.25 * lit).toFloat()

    companion object {
        private const val SYNODIC_DAYS = 29.530588853
        private val REFERENCE_NEW_MOON: Instant = Instant.parse("2000-01-06T18:14:00Z")

        fun at(now: Instant): MoonPhase {
            val days = (now.toEpochMilli() - REFERENCE_NEW_MOON.toEpochMilli()) / 86_400_000.0
            return MoonPhase((days / SYNODIC_DAYS).mod(1.0))
        }
    }
}
