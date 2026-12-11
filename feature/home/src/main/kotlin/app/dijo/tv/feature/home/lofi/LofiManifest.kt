package app.dijo.tv.feature.home.lofi

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * `assets/lofi/manifest.json`, written by `design/lofi/export/build.sh`: the room's layers and where
 * they sit, the time-of-day keyframes, and each weather look's settings. Sizes are canvas pixels
 * (1280 × 720). Keyframes hold one value per phase: dawn, day, dusk, night.
 */
data class LofiManifest(
    val layers: Map<String, Layer>,
    /** The cloud image every drifting cloud is drawn from. */
    val cloudSprite: Sprite,
    val keyframes: Map<String, Keyframe>,
    val weathers: Map<String, WeatherSettings>,
    /** Overcast sheet colours per tone family, one per phase, as "#RRGGBB". */
    val tones: Map<String, List<String>>,
    val panes: List<Pane>,
    val stars: List<Star>,
    val clouds: List<Cloud>,
    /** The pieces that sway (curtains, plants) and how the room is split around them; none in older exports. */
    val sway: Sway = Sway(),
) {
    fun weather(look: LofiWeather): WeatherSettings =
        weathers[look.key] ?: error("manifest has no weather look \"${look.key}\"")

    @Serializable
    data class Layer(val file: String, val blend: Blend, val x: Float, val y: Float, val w: Float, val h: Float)

    @Serializable
    enum class Blend {
        @kotlinx.serialization.SerialName("normal") NORMAL,
        @kotlinx.serialization.SerialName("overlay") OVERLAY,
        @kotlinx.serialization.SerialName("screen") SCREEN,
    }

    /**
     * An image drawn many times at different places: its pixels cover [w] × [h] canvas px from
     * ([x0], [y0]) around the drawing point, at [scale] (the size the cloud of scale 1 is drawn).
     */
    @Serializable
    data class Sprite(val file: String, val scale: Float, val x0: Float, val y0: Float, val w: Float, val h: Float)

    /** One glass pane of the window, where sky, clouds and weather show. */
    @Serializable
    data class Pane(val x0: Float, val x1: Float, val y0: Float, val y1: Float)

    /** A twinkling star: [period] and [delay] in seconds. */
    @Serializable
    data class Star(val x: Float, val y: Float, val r: Float, val opacity: Float, val period: Float, val delay: Float)

    /**
     * The swaying pieces ([pieces]) and the clusters they are drawn in: pieces whose swing overlaps share a
     * cluster, whose box holds the room's layers drawn before, between and after them (`export.js`).
     */
    @Serializable
    data class Sway(val pieces: List<SwayPiece> = emptyList(), val clusters: List<SwayCluster> = emptyList())

    /** One piece: it turns [degrees] either way about [origin] (canvas px), there and back in 2 × [period] s, within [box]. */
    @Serializable
    data class SwayPiece(val name: String, val origin: List<Float>, val period: Float, val degrees: Float, val box: List<Float>)

    /** A cluster's [box] (canvas px: left, top, right, bottom) and its [pieces], in drawing order. */
    @Serializable
    data class SwayCluster(val name: String, val box: List<Float>, val pieces: List<String>)

    /** A cloud drawn from the shared sprite; [speed] in canvas px per second before the weather's wind. */
    @Serializable
    data class Cloud(val cx: Float, val cy: Float, val scale: Float, val speed: Float)

    companion object {
        fun parse(text: String): LofiManifest {
            val root = json.parseToJsonElement(text).jsonObject
            val version = root["version"]?.jsonPrimitive?.content
            require(version == "1") { "unsupported Lo-fi manifest version $version" }
            val layers = root.getValue("layers").jsonObject
            return LofiManifest(
                layers = json.decodeFromJsonElement(JsonObject(layers - CLOUD)),
                cloudSprite = json.decodeFromJsonElement(layers[CLOUD] ?: error("manifest has no cloud sprite")),
                keyframes = root.getValue("keyframes").jsonObject.mapValues { (name, k) -> Keyframe.parse(name, k.jsonObject) },
                weathers = json.decodeFromJsonElement(root.getValue("weathers")),
                tones = json.decodeFromJsonElement(root.getValue("tones")),
                panes = json.decodeFromJsonElement(root.getValue("panes")),
                stars = json.decodeFromJsonElement(root.getValue("stars")),
                clouds = json.decodeFromJsonElement(root.getValue("clouds")),
                sway = root["sway"]?.let { json.decodeFromJsonElement<Sway>(it) } ?: Sway(),
            )
        }

        private const val CLOUD = "cloud"
        private val json = Json { ignoreUnknownKeys = true }
    }
}

/** A time-of-day keyframe: one value per phase (dawn, day, dusk, night). */
sealed interface Keyframe {
    data class Opacity(val values: List<Float>) : Keyframe
    data class Offset(val values: List<Point>) : Keyframe
    data class Filter(val values: List<CssFilter>) : Keyframe

    companion object {
        fun parse(name: String, k: JsonObject): Keyframe {
            val values = k.getValue("values").jsonArray
            require(values.size == 4) { "keyframe $name needs 4 values" }
            return when (val prop = k.getValue("prop").jsonPrimitive.content) {
                "opacity" -> Opacity(values.map { it.jsonPrimitive.float })
                "transform" -> Offset(values.map { Point.parseTranslate(it.jsonPrimitive.content) })
                "filter" -> Filter(values.map { CssFilter.parse(it.jsonPrimitive.content) })
                else -> error("keyframe $name has unsupported property $prop")
            }
        }
    }
}

data class Point(val x: Float, val y: Float) {
    companion object {
        private val TRANSLATE = Regex("""translate\(\s*(-?[\d.]+)px\s*,\s*(-?[\d.]+)px\s*\)""")

        fun parseTranslate(css: String): Point {
            val m = TRANSLATE.matchEntire(css.trim()) ?: error("not a translate(): $css")
            return Point(m.groupValues[1].toFloat(), m.groupValues[2].toFloat())
        }
    }
}

/** The CSS filter chain the design uses, in its order: brightness, sepia, saturate, hue-rotate. */
data class CssFilter(val brightness: Float = 1f, val sepia: Float = 0f, val saturate: Float = 1f, val hueRotate: Float = 0f) {
    companion object {
        private val FN = Regex("""([a-z-]+)\(\s*(-?[\d.]+)(deg)?\s*\)""")

        fun parse(css: String): CssFilter {
            var f = CssFilter()
            for (m in FN.findAll(css)) {
                val v = m.groupValues[2].toFloat()
                f = when (m.groupValues[1]) {
                    "brightness" -> f.copy(brightness = v)
                    "sepia" -> f.copy(sepia = v)
                    "saturate" -> f.copy(saturate = v)
                    "hue-rotate" -> f.copy(hueRotate = v)
                    else -> error("unsupported filter ${m.groupValues[1]} in $css")
                }
            }
            return f
        }
    }
}

/**
 * One weather look's settings (`design/lofi/wx_block.py`, WEATHERS). The particle lists keep the
 * design's tuples as numbers; the drawing code (step 3) names their fields.
 */
@Serializable
data class WeatherSettings(
    val name: String,
    /** The weather codes this look covers, as the canvas board says them ("codes 61, 63, 80, 81"). */
    val codes: String,
    /** Overcast sheet over the sky, 0 to 1. */
    val cover: Float,
    /** Sheet colour family: a key of [LofiManifest.tones]. */
    val tone: String,
    /** How much of the crisp sun, moon and stars shows through. */
    val sunvis: Float,
    /** Strength of sun and moon light patches on the floor, and the shadows they cast. */
    val direct: Float,
    /** Daylight wash in the room. */
    val wash: Float,
    /** 0 to 1: darkens and desaturates the room, clouds and roofs. */
    val gloom: Float,
    /** Lamp brightness per phase. */
    val lamps: List<Float>,
    /** Soft glow of sun and moon seen through cloud, fog or snow. */
    val thru: Float = 0f,
    /** Cloud drift speed multiplier. */
    val wind: Float = 1f,
    val clouds: Boolean = false,
    val fog: Boolean = false,
    val bolt: Boolean = false,
    val rain: List<List<Float>> = emptyList(),
    val snow: List<List<Float>> = emptyList(),
    val pellets: List<List<Float>> = emptyList(),
    val drops: Int = 0,
    val trickles: Int = 0,
    /** Degrees the rain or snow leans; unset means the design's default (rain 10, snow 0). */
    val slant: Float? = null,
    val snowcap: Float = 0f,
    val mound: Float = 0f,
    /** The look's own shapes, recorded from the design source by the export. */
    val layout: WeatherLayout = WeatherLayout(),
)

/** One weather look's shapes, exactly as the design drew them (canvas px, seconds). */
@Serializable
data class WeatherLayout(
    /** Darker and lighter masses drifting in the overcast sheet. */
    val masses: List<Mass> = emptyList(),
    val rain: List<RainSheet> = emptyList(),
    val snow: List<FlakeSheet> = emptyList(),
    val pellets: List<FlakeSheet> = emptyList(),
    /** Snow piled on the outside sill, one SVG path per pane column. */
    val mound: List<String> = emptyList(),
    /** Drops beading on the glass: x, y, radius. */
    val drops: List<List<Float>> = emptyList(),
    /** Drops running down the glass. */
    val trickles: List<Trickle> = emptyList(),
    /** Clouds this look adds to the clear sky's. */
    val clouds: List<LofiManifest.Cloud> = emptyList(),
) {
    @Serializable
    data class Mass(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val dark: Boolean, val speed: Float)

    /** One sheet of rain streaks: [points] are x, y; the sheet falls one tile (440 px) every [seconds]. */
    @Serializable
    data class RainSheet(val length: Float, val width: Float, val alpha: Float, val seconds: Float, val points: List<List<Float>>)

    /** One sheet of flakes or pellets: [points] are x, y, radius; it also sways ±[sway] px every [swaySeconds]. */
    @Serializable
    data class FlakeSheet(val alpha: Float, val seconds: Float, val sway: Float, val swaySeconds: Float, val points: List<List<Float>>)

    @Serializable
    data class Trickle(val x: Float, val y: Float, val seconds: Float, val delay: Float)
}
