package app.dijo.tv.feature.home.lofi

/**
 * Which room images to draw, and how strongly, for one [LofiScene]: the drawing code only follows it.
 * Mirrors how `design/lofi/export/pack.py --verify` puts the room back together, with the weather's
 * changes on top (the images were exported for clear skies).
 *
 * Two neighbouring times of day cross-fade: the earlier one is drawn fully, the later one over it
 * at its share of the mix. Each is a group, so its layers fade together.
 */
data class RoomPlan(
    /** Behind the dog: the room, then the shadows window light casts. */
    val back: List<PhaseGroup>,
    /** The dog's body, drawn live so he can breathe. One per group in [back], same alphas. */
    val body: List<LayerDraw>,
    /** In front of the dog, and the beanbag's shaded side by day. */
    val front: List<PhaseGroup>,
    /** The arm lamp's warm light on the beanbag and dog, overlay-blended. */
    val lamplit: List<LayerDraw>,
    /** Window light, lamp glows and daylight wash, screen-blended over everything. */
    val light: List<LayerDraw>,
    /** The weather's grade on the room: darker and greyer under heavy skies. */
    val grade: Grade,
) {
    /** Every image this plan draws. */
    val layers: Set<String>
        get() = (back.flatMap { it.layers } + body + front.flatMap { it.layers } + lamplit + light).mapTo(HashSet()) { it.layer }

    data class LayerDraw(val layer: String, val alpha: Float)

    data class PhaseGroup(val alpha: Float, val layers: List<LayerDraw>)

    /** Multipliers on top of the exported room's own colours; 1 and 1 under clear skies. */
    data class Grade(val brightness: Float, val saturation: Float)

    companion object {
        private val PHASES = listOf("dawn", "day", "dusk", "night")

        fun of(scene: LofiScene, manifest: LofiManifest): RoomPlan {
            val w = with(scene.mix) { listOf(dawn, day, dusk, night) }
            val wx = scene.weather
            val direct = wx.direct
            fun has(name: String) = name in manifest.layers
            fun draws(vararg pairs: Pair<String, Float>) =
                pairs.filter { (name, alpha) -> has(name) && alpha > MIN_ALPHA }.map { (name, alpha) -> LayerDraw(name, alpha) }

            // Groups in cross-fade order: the earlier phase of the pair at full strength, the later at its weight.
            val on = PHASES.indices.filter { w[it] > MIN_ALPHA }
            val order = if (on.size == 2 && on == listOf(0, 3)) listOf(3, 0) else on // night → dawn wraps round
            val groups = order.mapIndexed { n, i -> i to (if (n == 0) 1f else w[i]) }

            val back = groups.map { (i, alpha) ->
                val ph = PHASES[i]
                PhaseGroup(alpha, draws("back_$ph" to 1f, "potshade_$ph" to direct, "sunshade_$ph" to maxOf(direct, CONTACT_SHADOW_FLOOR)))
            }
            val body = groups.flatMap { (i, alpha) -> draws("body_${PHASES[i]}" to alpha) }
            val front = groups.map { (i, alpha) ->
                val ph = PHASES[i]
                PhaseGroup(alpha, draws("front_$ph" to 1f, "tint_$ph" to direct))
            }
            val lamplit = PHASES.indices.flatMap { i -> draws("lamplit_${PHASES[i]}" to w[i]) }

            // Light adds up rather than cross-fading. Night's window light was exported at full moonlight.
            val light = PHASES.indices.flatMap { i ->
                val strength = if (i == 3) wx.sunvis * scene.moon.floorLight else direct
                draws("sunlight_${PHASES[i]}" to w[i] * strength)
            } + draws("lamps" to scene.opacity("tod-lamps"), "wash" to scene.opacity("tod-wash"))

            val clear = LofiScene(manifest, scene.mix, LofiWeather.CLEAR, scene.moon).filter("tod-room")
            val graded = scene.filter("tod-room")
            val grade = Grade(graded.brightness / clear.brightness, graded.saturate / clear.saturate)
            return RoomPlan(back, body, front, lamplit, light, grade)
        }

        /** Below this a layer is not drawn at all. */
        private const val MIN_ALPHA = 0.002f

        /** Soft contact shadows under the beanbag and dog never fade below this (wx_vals). */
        private const val CONTACT_SHADOW_FLOOR = 0.35f
    }
}
