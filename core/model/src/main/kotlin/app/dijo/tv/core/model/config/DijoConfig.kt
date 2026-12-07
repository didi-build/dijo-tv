package app.dijo.tv.core.model.config

import app.dijo.tv.core.model.FavoriteRef

/**
 * The configuration from `tv-config/config.json`, validated (ARCHITECTURE.md section 8).
 * The config decides *what* (inputs, location, starting favorites); the app decides *how*.
 */
data class DijoConfig(
    val schemaVersion: Int,
    /** Free-form label for the edit ("2026-12-20.1"), shown in About and help. */
    val configVersion: String,
    val theme: Theme,
    val favorites: FavoritesSeed,
    /** The HDMI inputs, with Kojo's names; All apps lists them in this order. */
    val inputs: List<FavoriteRef.Input>,
    val weather: WeatherConfig,
    val updates: UpdatesConfig,
)

/** Background styles the app knows. A value it does not know falls back to [NIGHT]. */
enum class Theme(val wire: String) { NIGHT("night") }

/**
 * The starting favorites. Applied on first run, and again only when [version] goes up
 * (a deliberate reset, done only with Kojo's OK).
 */
data class FavoritesSeed(val version: Int, val refs: List<FavoriteRef>)

data class WeatherConfig(
    val url: String,
    val latitude: Double,
    val longitude: Double,
    /** Neighbourhood-level name, never an address. */
    val label: String,
    val units: TemperatureUnits,
    val refreshMinutes: Int,
)

enum class TemperatureUnits(val wire: String) { CELSIUS("celsius"), FAHRENHEIT("fahrenheit") }

data class UpdatesConfig(val manifestUrl: String, val checkHours: Int)
