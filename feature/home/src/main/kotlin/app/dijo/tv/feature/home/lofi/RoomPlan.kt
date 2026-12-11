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
    /** Each cluster of swaying pieces, drawn over the room in its box. */
    val sway: List<Cluster> = emptyList(),
) {
    /** Every image this plan draws. */
    val layers: Set<String>
        get() = (back.flatMap { it.layers } + body + front.flatMap { it.layers } + lamplit + light).mapTo(HashSet()) { it.layer } + swayLayers

    /** The images only the swaying clusters draw (their room behind, pieces and slices). */
    val swayLayers: Set<String>
        get() = sway.flatMap { c -> c.under.flatMap { it.layers } + c.steps.flatMap { s -> (s.piece + s.after).flatMap { it.layers } } }
            .filter { it.layer.startsWith("under_") || it.layer.startsWith("sway_") || it.layer.startsWith("seg_") }
            .mapTo(HashSet()) { it.layer }

    /**
     * A cluster of swaying pieces, as `pack.py --verify` puts its box back together: the room behind
     * them ([under], with the pots' shadows), then each piece and what is drawn after it, in order.
     */
    data class Cluster(val name: String, val under: List<PhaseGroup>, val steps: List<Step>)

    /** One swaying piece's images ([piece]) and the room's layers drawn after it, up to the next piece ([after]). */
    data class Step(val name: String, val piece: List<PhaseGroup>, val after: List<PhaseGroup>)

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
            val contact = maxOf(direct, CONTACT_SHADOW_FLOOR)
            val sway = manifest.sway.clusters.map { cluster ->
                // Where the room is cut at the dog's body, the shadows under him go in the cut, as in the room.
                val cut = cluster.pieces.any { has("seg_${it}_front_dawn") }
                Cluster(
                    cluster.name,
                    under = groups.map { (i, alpha) ->
                        val ph = PHASES[i]
                        PhaseGroup(alpha, draws("under_${cluster.name}_$ph" to 1f, "potshade_$ph" to direct, "sunshade_$ph" to if (cut) 0f else contact))
                    },
                    steps = cluster.pieces.mapIndexed { k, name ->
                        val last = k == cluster.pieces.lastIndex
                        Step(
                            name,
                            piece = groups.map { (i, alpha) -> PhaseGroup(alpha, draws("sway_${name}_${PHASES[i]}" to 1f)) },
                            after = groups.map { (i, alpha) ->
                                val ph = PHASES[i]
                                val front = has("seg_${name}_front_$ph")
                                PhaseGroup(alpha, draws(
                                    "seg_${name}_$ph" to 1f,
                                    "sunshade_$ph" to if (front) contact else 0f,
                                    "seg_${name}_front_$ph" to 1f,
                                    "tint_$ph" to if (last) direct else 0f,
                                ))
                            }.filter { it.layers.isNotEmpty() },
                        )
                    },
                )
            }
            return RoomPlan(back, body, front, lamplit, light, grade, sway)
        }

        /** Below this a layer is not drawn at all. */
        private const val MIN_ALPHA = 0.002f

        /** Soft contact shadows under the beanbag and dog never fade below this (wx_vals). */
        private const val CONTACT_SHADOW_FLOOR = 0.35f
    }
}
