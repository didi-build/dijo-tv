package app.dijo.tv.feature.home.lofi

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** The sums behind the live sky, kept apart from drawing so they can be tested. */
object SkyMath {
    /** The window's glass, where the sky shows (canvas px). */
    const val GLASS_LEFT = 516f
    const val GLASS_TOP = 34f
    const val GLASS_RIGHT = 1044f
    const val GLASS_BOTTOM = 414f

    /**
     * How far a cloud has drifted right of where the layout drew it, after [seconds]. It enters and
     * leaves fully outside the glass, so the loop never pops (`drift` in `wx_block.py`).
     */
    fun cloudOffset(cloud: LofiManifest.Cloud, wind: Float, seconds: Double): Float {
        val half = 150f * cloud.scale
        val from = GLASS_LEFT - half - cloud.cx
        val to = GLASS_RIGHT + half - cloud.cx
        val travelled = (-from + cloud.speed * wind * seconds).mod((to - from).toDouble())
        return (from + travelled).toFloat()
    }

    /** A star's twinkle: 0.75 to 1 and back over its period, eased (`lf-glow`). */
    fun starAlpha(star: LofiManifest.Star, seconds: Double): Float {
        val t = ((seconds - star.delay) / star.period).mod(1.0)
        val half = if (t < 0.5) t * 2 else (1 - t) * 2
        return (0.75 + 0.25 * DayCycle.easeInOut(half)).toFloat()
    }

    /**
     * A disc of radius [r] softened by a Gaussian blur of [sigma], as radial gradient stops: pairs of
     * (distance from centre / ([r] + 3·[sigma]), strength 0..1). Stands in for the design's
     * `feGaussianBlur` glows, which would be too slow to draw live.
     */
    fun softDisc(r: Float, sigma: Float, stops: Int = 16): List<Pair<Float, Float>> = synchronized(discs) {
        discs.getOrPut(Triple(r, sigma, stops)) {
            val outer = r + 3 * sigma
            (0 until stops).map { i ->
                val f = i / (stops - 1f)
                f to blurredDisc(f * outer, r, sigma).toFloat()
            }
        }
    }

    private val discs = HashMap<Triple<Float, Float, Int>, List<Pair<Float, Float>>>()

    /** Strength of a blurred disc at distance [rho] from its centre: the disc convolved with a 2D Gaussian. */
    internal fun blurredDisc(rho: Float, r: Float, sigma: Float): Double {
        if (sigma <= 0f) return if (rho <= r) 1.0 else 0.0
        val s2 = 2.0 * sigma * sigma
        val radial = 64
        val angular = 64
        var sum = 0.0
        for (i in 0 until radial) {
            val t = (i + 0.5) * r / radial
            var ring = 0.0
            for (j in 0 until angular) {
                val phi = (j + 0.5) * PI / angular // symmetric: half the circle, doubled
                val d2 = rho * rho + t * t - 2 * rho * t * cos(phi)
                ring += exp(-d2 / s2)
            }
            sum += ring * (PI / angular) * 2 * t * (r.toDouble() / radial)
        }
        return (sum / (PI * s2)).coerceIn(0.0, 1.0)
    }

    /**
     * The lit part of the moon as an SVG path, as the design's `moonShape` draws it: centre ([cx], [cy]),
     * radius [r], lit on the right while waxing.
     */
    fun moonPath(phase: Double, cx: Float = 790f, cy: Float = 88f, r: Float = 22f): String {
        val c = cos(2 * PI * phase)
        val rx = abs(c) * r
        val waxing = phase < 0.5
        val outer = if (waxing) 1 else 0
        val terminator = if (waxing) (if (phase < 0.25) 0 else 1) else (if (phase < 0.75) 0 else 1)
        fun n(v: Number) = String.format(Locale.ROOT, "%.2f", v.toDouble())
        return "M ${n(cx)} ${n(cy - r)} A ${n(r)} ${n(r)} 0 0 $outer ${n(cx)} ${n(cy + r)} " +
            "A ${n(rx)} ${n(r)} 0 0 $terminator ${n(cx)} ${n(cy - r)} Z"
    }
}

/**
 * The filter as a 4 × 5 colour matrix (row-major, offsets in 0..255 units, as Android expects),
 * using the CSS Filter Effects formulas, applied in the design's order.
 */
fun CssFilter.colorMatrix(): FloatArray {
    val b = brightness
    val brightnessM = floatArrayOf(b, 0f, 0f, 0f, b, 0f, 0f, 0f, b)
    val a = 1 - sepia
    val sepiaM = floatArrayOf(
        0.393f + 0.607f * a, 0.769f - 0.769f * a, 0.189f - 0.189f * a,
        0.349f - 0.349f * a, 0.686f + 0.314f * a, 0.168f - 0.168f * a,
        0.272f - 0.272f * a, 0.534f - 0.534f * a, 0.131f + 0.869f * a,
    )
    val s = saturate
    val saturateM = floatArrayOf(
        0.213f + 0.787f * s, 0.715f - 0.715f * s, 0.072f - 0.072f * s,
        0.213f - 0.213f * s, 0.715f + 0.285f * s, 0.072f - 0.072f * s,
        0.213f - 0.213f * s, 0.715f - 0.715f * s, 0.072f + 0.928f * s,
    )
    val rad = Math.toRadians(hueRotate.toDouble())
    val co = cos(rad).toFloat()
    val si = sin(rad).toFloat()
    val hueM = floatArrayOf(
        0.213f + co * 0.787f - si * 0.213f, 0.715f - co * 0.715f - si * 0.715f, 0.072f - co * 0.072f + si * 0.928f,
        0.213f - co * 0.213f + si * 0.143f, 0.715f + co * 0.285f + si * 0.140f, 0.072f - co * 0.072f - si * 0.283f,
        0.213f - co * 0.213f - si * 0.787f, 0.715f - co * 0.715f + si * 0.715f, 0.072f + co * 0.928f + si * 0.072f,
    )
    val m = times3(hueM, times3(saturateM, times3(sepiaM, brightnessM)))
    return floatArrayOf(
        m[0], m[1], m[2], 0f, 0f,
        m[3], m[4], m[5], 0f, 0f,
        m[6], m[7], m[8], 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}

/** 3 × 3 row-major product a · b. */
private fun times3(a: FloatArray, b: FloatArray) = FloatArray(9) { i ->
    val row = i / 3
    val col = i % 3
    a[row * 3] * b[col] + a[row * 3 + 1] * b[3 + col] + a[row * 3 + 2] * b[6 + col]
}
