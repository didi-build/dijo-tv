package app.dijo.tv.feature.home.dev

import app.dijo.tv.core.model.HomeTheme
import java.time.Duration

/** The Developer mode panel's wording. Pure, so it is tested without drawing. */
object DevText {
    /** A row with nothing to show yet, or one that only applies to the other theme. */
    const val NONE = "–"

    fun fps(frames: FrameSummary?) = frames?.let { "${it.fps} fps" } ?: NONE

    fun slowest(frames: FrameSummary?) = frames?.let { "${it.slowestMs} ms" } ?: NONE

    fun dropped(frames: FrameSummary?) = frames?.let { "${it.dropped} in the last 10 s" } ?: NONE

    fun memory(bytes: Long?) = bytes?.let { "${(it + MB / 2) / MB} MB" } ?: NONE

    /**
     * "Light snow · 12 min old". [shown] is the header's label, null when the reading is too old or
     * for another place ("Hidden · 13 h old"); [age] is null when there has never been a reading.
     */
    fun weather(shown: String?, age: Duration?): String = when {
        age == null -> "No reading yet"
        else -> "${shown ?: "Hidden"} · ${age(age)} old"
    }

    /** "TV · High Park, Toronto" or "Config · Toronto": the place's name, never its coordinates. */
    fun location(fromTv: Boolean, place: String) = "${if (fromTv) "TV" else "Config"} · $place"

    fun app(version: String, theme: HomeTheme?) = "$version · " + when (theme) {
        HomeTheme.LOFI -> "Lo-fi theme"
        HomeTheme.DEFAULT -> "Default theme"
        null -> "theme loading"
    }

    private fun age(age: Duration): String = when {
        age < Duration.ofHours(1) -> "${age.toMinutes()} min"
        age < Duration.ofDays(2) -> "${age.toHours()} h"
        else -> "${age.toDays()} days"
    }

    private const val MB = 1024L * 1024L
}

/** The panel's rows from what was measured; the Lo-fi rows ([DevText.NONE]) come with the next piece. */
fun devPanelState(readout: DevReadout, weather: String, location: String, app: String) = DevPanelState(
    fps = DevText.fps(readout.frames),
    smooth = readout.frames?.smooth ?: true,
    slowest = DevText.slowest(readout.frames),
    dropped = DevText.dropped(readout.frames),
    redraw = DevText.NONE,
    memory = DevText.memory(readout.memoryBytes),
    light = DevText.NONE,
    weather = weather,
    location = location,
    app = app,
)
