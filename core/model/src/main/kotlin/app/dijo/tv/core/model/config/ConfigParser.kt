package app.dijo.tv.core.model.config

import app.dijo.tv.core.model.FavoriteRef
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The outcome of reading a config file. An [Invalid] config never replaces the last good one. */
sealed interface ConfigResult {
    /** [notes] lists what was skipped or defaulted (unknown theme, unknown widget types). */
    data class Valid(val config: DijoConfig, val notes: List<String> = emptyList()) : ConfigResult
    data class Invalid(val errors: List<String>) : ConfigResult
}

/**
 * Parses and validates `config.json` (ARCHITECTURE.md 8.3). Anything structurally wrong rejects the
 * whole file; unknown values the app can live without are skipped and reported in [ConfigResult.Valid.notes].
 */
object ConfigParser {
    /** The schema versions this build understands. */
    val SUPPORTED_SCHEMA: IntRange = 1..1

    const val MIN_REFRESH_MINUTES = 10
    val HDMI_PORTS: IntRange = 1..8

    /** Widget types this build can draw. Empty in v1; the list is there so newer configs do not break it. */
    private val KNOWN_WIDGETS: Set<String> = emptySet()

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): ConfigResult {
        val wire = try {
            json.decodeFromString(ConfigWire.serializer(), text)
        } catch (e: SerializationException) {
            return ConfigResult.Invalid(listOf("Not a valid config file: ${e.message?.lineSequence()?.firstOrNull()}"))
        } catch (e: IllegalArgumentException) {
            return ConfigResult.Invalid(listOf("Not a valid config file: ${e.message?.lineSequence()?.firstOrNull()}"))
        }
        if (wire.schemaVersion !in SUPPORTED_SCHEMA) {
            return ConfigResult.Invalid(listOf("schemaVersion ${wire.schemaVersion} is not supported (this app reads $SUPPORTED_SCHEMA)"))
        }
        return validate(wire)
    }

    private fun validate(wire: ConfigWire): ConfigResult {
        val errors = mutableListOf<String>()
        val notes = mutableListOf<String>()
        fun check(ok: Boolean, message: () -> String) { if (!ok) errors += message() }

        check(wire.configVersion.isNotBlank()) { "configVersion is missing" }

        // Inputs
        wire.inputs.forEachIndexed { i, input ->
            check(input.label.isNotBlank()) { "inputs[$i].label is empty" }
            check(input.hdmiPort in HDMI_PORTS) { "inputs[$i].hdmiPort ${input.hdmiPort} is not between 1 and 8" }
        }
        wire.inputs.groupBy { it.hdmiPort }.filterValues { it.size > 1 }.keys.forEach { port ->
            errors += "inputs lists HDMI $port more than once"
        }
        val inputs = wire.inputs.map { FavoriteRef.Input(it.hdmiPort, it.label.trim()) }
        val inputByPort = inputs.associateBy { it.hdmiPort }

        // Favorites seed
        check(wire.favorites.favoritesVersion >= 1) { "favorites.favoritesVersion must be 1 or more" }
        val seed = wire.favorites.seed.mapIndexedNotNull { i, entry ->
            when {
                entry.app != null && entry.input != null -> null.also { errors += "favorites.seed[$i] has both app and input" }
                entry.app != null -> {
                    check(PACKAGE.matches(entry.app)) { "favorites.seed[$i].app \"${entry.app}\" is not a package name" }
                    FavoriteRef.App(entry.app)
                }
                entry.input != null -> {
                    check(entry.input in inputByPort) { "favorites.seed[$i].input HDMI ${entry.input} is not in inputs" }
                    inputByPort[entry.input] ?: FavoriteRef.Input(entry.input)
                }
                else -> null.also { errors += "favorites.seed[$i] needs app or input" }
            }
        }
        seed.groupBy { it.key }.filterValues { it.size > 1 }.keys.forEach { errors += "favorites.seed lists $it more than once" }

        // Weather
        val w = wire.weather
        check(w.provider == "open-meteo") { "weather.provider \"${w.provider}\" is not supported" }
        check(isHttps(w.url)) { "weather.url must be an https URL" }
        check(w.lat in -90.0..90.0) { "weather.lat ${w.lat} is out of range" }
        check(w.lon in -180.0..180.0) { "weather.lon ${w.lon} is out of range" }
        check(w.label.isNotBlank()) { "weather.label is empty" }
        check(w.refreshMinutes >= MIN_REFRESH_MINUTES) { "weather.refreshMinutes must be $MIN_REFRESH_MINUTES or more" }
        val units = TemperatureUnits.entries.firstOrNull { it.wire == w.units }
        check(units != null) { "weather.units \"${w.units}\" must be celsius or fahrenheit" }

        // Updates
        check(isHttps(wire.updates.manifestUrl)) { "updates.manifestUrl must be an https URL" }
        check(wire.updates.checkHours >= 1) { "updates.checkHours must be 1 or more" }

        // Skippable: unknown theme and widget types.
        val theme = Theme.entries.firstOrNull { it.wire == wire.theme.background } ?: Theme.NIGHT.also {
            notes += "theme.background \"${wire.theme.background}\" is unknown; using night"
        }
        wire.widgets.forEachIndexed { i, widget ->
            val type = widget["type"]?.toString()?.trim('"')
            if (type !in KNOWN_WIDGETS) notes += "widgets[$i] type \"$type\" is unknown; skipped"
        }

        if (errors.isNotEmpty()) return ConfigResult.Invalid(errors)
        return ConfigResult.Valid(
            DijoConfig(
                schemaVersion = wire.schemaVersion,
                configVersion = wire.configVersion.trim(),
                theme = theme,
                favorites = FavoritesSeed(wire.favorites.favoritesVersion, seed),
                inputs = inputs,
                weather = WeatherConfig(w.url, w.lat, w.lon, w.label.trim(), units!!, w.refreshMinutes),
                updates = UpdatesConfig(wire.updates.manifestUrl, wire.updates.checkHours),
            ),
            notes,
        )
    }

    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    private fun isHttps(url: String) = url.startsWith("https://") && url.length > "https://".length && ' ' !in url
}
