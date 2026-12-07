package app.dijo.tv.feature.home

import app.dijo.tv.core.model.WeatherNow
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Text for the home header. Pure, so it is tested without a TV. */
object HeaderText {
    fun clock(now: LocalDateTime, use24Hour: Boolean, locale: Locale = Locale.getDefault()): String =
        now.format(DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm", locale))

    fun date(now: LocalDateTime, locale: Locale = Locale.getDefault()): String =
        now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", locale))

    /** "-3° Light snow", plus " · 3 h ago" when the value is stale. Uses a real minus sign. */
    fun weather(weather: WeatherNow, staleLabel: String?): String {
        val temp = if (weather.temperature < 0) "\u2212${-weather.temperature}°" else "${weather.temperature}°"
        val base = "$temp ${weather.label}"
        return if (staleLabel != null) "$base · $staleLabel" else base
    }

    /** How old stale weather is: "45 min ago" under an hour, else whole hours, "3 h ago". */
    fun staleLabel(age: Duration): String =
        if (age < Duration.ofHours(1)) "${age.toMinutes()} min ago" else "${age.toHours()} h ago"

    /** "Saturday, December 6 · -3° Light snow", or just the date when there is no weather yet. */
    fun dateLine(now: LocalDateTime, weather: WeatherNow?, staleLabel: String?, locale: Locale = Locale.getDefault()): String {
        val d = date(now, locale)
        return if (weather == null) d else "$d · ${weather(weather, staleLabel)}"
    }
}
