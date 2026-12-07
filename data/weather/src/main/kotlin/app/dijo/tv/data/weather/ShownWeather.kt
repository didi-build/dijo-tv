package app.dijo.tv.data.weather

import app.dijo.tv.core.model.WeatherCodes
import app.dijo.tv.core.model.WeatherNow
import app.dijo.tv.core.model.config.WeatherConfig
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

/** What the header shows. [staleFor] is the reading's age once it counts as stale ("3 h ago"), else null. */
data class ShownWeather(val weather: WeatherNow, val staleFor: Duration?)

/**
 * The offline rules for weather (ARCHITECTURE.md 7.3 and 9.2): fresh, then stale after twice the
 * refresh interval, then hidden after 12 h. Also hidden when the reading is for another location or
 * unit, or its code is unknown. Pure, so the rules are tested without waiting hours.
 */
fun shownWeather(reading: WeatherReading?, config: WeatherConfig, now: Instant): ShownWeather? {
    if (reading == null || !reading.matches(config)) return null
    // A clock set back after the fetch counts as fresh, not as negative age.
    val age = maxOf(Duration.ZERO, Duration.between(reading.fetchedAt, now))
    if (age > HIDE_AFTER) return null
    val look = WeatherCodes.lookOf(reading.current.code, reading.current.isDay) ?: return null
    val weather = WeatherNow(look.condition, reading.current.temperature.roundToInt(), look.label)
    return ShownWeather(weather, staleFor = age.takeIf { it >= config.refresh.multipliedBy(2) })
}

val HIDE_AFTER: Duration = Duration.ofHours(12)
