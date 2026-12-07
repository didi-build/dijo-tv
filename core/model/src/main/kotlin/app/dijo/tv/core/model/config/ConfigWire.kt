package app.dijo.tv.core.model.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * The JSON as written in the file. Kept separate from [DijoConfig] so the wire format can be lenient
 * (optional fields, unknown keys) while the app only ever sees a validated config.
 */

@Serializable
internal data class ConfigWire(
    val schemaVersion: Int,
    val configVersion: String = "",
    val theme: ThemeWire = ThemeWire(),
    val favorites: FavoritesWire,
    val inputs: List<InputWire> = emptyList(),
    val weather: WeatherWire,
    /** Reserved for later widget types; unknown types are skipped (section 7). */
    val widgets: List<JsonObject> = emptyList(),
    val updates: UpdatesWire,
)

@Serializable internal data class ThemeWire(val background: String = "night")

@Serializable internal data class FavoritesWire(val favoritesVersion: Int = 1, val seed: List<SeedWire> = emptyList())

/** One seed entry: exactly one of `{ "app": "<package>" }` or `{ "input": <port> }`. */
@Serializable internal data class SeedWire(val app: String? = null, val input: Int? = null)

@Serializable internal data class InputWire(val label: String, val hdmiPort: Int)

@Serializable
internal data class WeatherWire(
    val provider: String = "open-meteo",
    val url: String,
    val lat: Double,
    val lon: Double,
    val label: String,
    val units: String = "celsius",
    val refreshMinutes: Int = 30,
)

@Serializable internal data class UpdatesWire(val manifestUrl: String, val checkHours: Int = 12)
