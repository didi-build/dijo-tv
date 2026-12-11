package app.dijo.tv.feature.home.lofi

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * The room's small live movements (`tod.py`): the dog breathing, the steam rising from the mug, and the
 * curtains and plants swaying.
 * Only the sums; drawing is in [LofiView]. Canvas px and seconds.
 */
object RoomMotion {
    /** A 2D affine transform: x' = a·x + c·y + e, y' = b·x + d·y + f. */
    data class Affine(val a: Float, val b: Float, val c: Float, val d: Float, val e: Float, val f: Float) {
        operator fun times(o: Affine) = Affine(
            a * o.a + c * o.b, b * o.a + d * o.b,
            a * o.c + c * o.d, b * o.c + d * o.d,
            a * o.e + c * o.f + e, b * o.e + d * o.f + f,
        )

        fun apply(x: Float, y: Float) = Point(a * x + c * y + e, b * x + d * y + f)

        companion object {
            val IDENTITY = Affine(1f, 0f, 0f, 1f, 0f, 0f)
            fun translate(x: Float, y: Float) = Affine(1f, 0f, 0f, 1f, x, y)
            fun scale(sx: Float, sy: Float) = Affine(sx, 0f, 0f, sy, 0f, 0f)
            fun rotate(degrees: Float): Affine {
                val r = Math.toRadians(degrees.toDouble())
                return Affine(cos(r).toFloat(), sin(r).toFloat(), -sin(r).toFloat(), cos(r).toFloat(), 0f, 0f)
            }
            fun skewX(degrees: Float) = Affine(1f, 0f, tan(Math.toRadians(degrees.toDouble())).toFloat(), 1f, 0f, 0f)

            /** [t] applied about ([ox], [oy]), as CSS transform-origin does. */
            fun about(ox: Float, oy: Float, t: Affine) = translate(ox, oy) * t * translate(-ox, -oy)
        }
    }

    const val BREATH_SECONDS = 4.6f

    /**
     * A swaying piece's turn in degrees at [seconds] (`lf-sway`): from -[degrees] to +[degrees] and back,
     * easing in and out, [period] seconds each way. Seconds since midnight, so it carries on where it was.
     */
    fun sway(seconds: Double, period: Float, degrees: Float): Float {
        val cycles = seconds / period
        val n = floor(cycles)
        val eased = DayCycle.easeInOut(cycles - n)
        val there = if (n.mod(2.0) == 0.0) eased else 1 - eased
        return (-degrees + 2 * degrees * there).toFloat()
    }

    /** Where the dog's body grows from as he breathes in: the middle of his belly on the cushion. */
    val BODY_ORIGIN = Point(1114f, 545f)

    /** How far through a breath he is: 0 resting, 1 fully in (`lf-breathe`: in by 38%, hold to 50%, out by 100%). */
    fun breath(seconds: Double): Float {
        val p = (seconds / BREATH_SECONDS).mod(1.0)
        return when {
            p < 0.38 -> DayCycle.easeInOut(p / 0.38)
            p < 0.5 -> 1.0
            else -> 1 - DayCycle.easeInOut((p - 0.5) / 0.5)
        }.toFloat()
    }

    /** The body's transform: a little wider and noticeably taller on the in-breath. */
    fun body(seconds: Double): Affine {
        val b = breath(seconds)
        return Affine.about(BODY_ORIGIN.x, BODY_ORIGIN.y, Affine.scale(1 + 0.015f * b, 1 + 0.075f * b))
    }

    /** The head, tilted -10° about (1082, 528), lifts 2 px and nods -1° about a point 14 px below that, in its tilted frame. */
    fun head(seconds: Double): Affine {
        val b = breath(seconds)
        val tilt = Affine.about(HEAD_X, HEAD_Y, Affine.rotate(HEAD_TILT))
        val nod = Affine.about(HEAD_X, HEAD_Y + 14f, Affine.translate(0f, -2f * b) * Affine.rotate(-1f * b))
        // The head was drawn as tilt · nod · shape; the exported image already holds tilt · shape,
        // so the movement on screen is tilt · nod · tilt⁻¹.
        return tilt * nod * Affine.about(HEAD_X, HEAD_Y, Affine.rotate(-HEAD_TILT))
    }

    private const val HEAD_X = 1082f
    private const val HEAD_Y = 528f
    private const val HEAD_TILT = -10f

    /** One wisp of steam over the mug. */
    data class Wisp(val x: Float, val seconds: Float, val delay: Float, val swaySeconds: Float, val swayDelay: Float)

    val WISPS = listOf(
        Wisp(895f, 3.4f, 0f, 1.5f, 0f),
        Wisp(902f, 3.9f, 0.95f, 1.7f, 0.4f),
        Wisp(908f, 3.6f, 1.9f, 1.9f, 0.8f),
        Wisp(899f, 4.2f, 2.85f, 2.1f, 1.2f),
    )

    /** The wisp's path, before moving: an S-curve rising 36 px from the coffee. */
    fun wispPath(w: Wisp) = "M${w.x} 398 c-5 -6 5 -12 0 -18 c-5 -6 5 -12 0 -18"

    /** Where a wisp is and how visible: it rises 36 px, widens and fades (`lf-steam-rise`, ease-out), swaying as it goes. */
    fun wisp(w: Wisp, seconds: Double): Pair<Affine, Float> {
        if (seconds < w.delay) return Affine.IDENTITY to 0f
        val p = ((seconds - w.delay) / w.seconds).mod(1.0)
        val e = easeOut(p).toFloat()
        val rise = Affine.translate(0f, 6f + (-30f - 6f) * e) * Affine.scale(0.6f + 0.7f * e, 0.6f + 0.55f * e)
        val alpha = when {
            p < 0.22 -> 0.75 * easeOut(p / 0.22)
            p < 0.65 -> 0.75 + (0.4 - 0.75) * easeOut((p - 0.22) / 0.43)
            else -> 0.4 * (1 - easeOut((p - 0.65) / 0.35))
        }.toFloat()
        val s = if (seconds < w.swayDelay) 0f else {
            val cycles = (seconds - w.swayDelay) / w.swaySeconds
            val f = DayCycle.easeInOut(cycles.mod(1.0)).toFloat()
            if (cycles.mod(2.0) < 1.0) f else 1 - f
        }
        val sway = Affine.translate(-3f + 6f * s, 0f) * Affine.skewX(8f - 16f * s)
        val origin = Point(w.x, 398f)
        return (Affine.about(origin.x, origin.y, rise) * Affine.about(origin.x, origin.y, sway)) to alpha
    }

    /** CSS `ease-out`, cubic-bezier(0, 0, .58, 1). */
    private fun easeOut(x: Double) = SkyMath.cubicBezier(0.0, 0.0, 0.58, 1.0, x)
}
