package app.dijo.tv.feature.home.dev

import app.dijo.tv.core.model.HomeTheme
import app.dijo.tv.system.homecapture.HomeCaptureLog
import app.dijo.tv.system.tv.PictureAccess
import app.dijo.tv.system.media.NowPlaying
import app.dijo.tv.system.media.PlayState
import app.dijo.tv.system.media.SPOTIFY
import app.dijo.tv.system.media.Session
import app.dijo.tv.system.tv.PreviewProbe
import app.dijo.tv.system.tv.Shared
import app.dijo.tv.feature.home.lofi.LofiReport
import app.dijo.tv.feature.home.music.MusicStatus
import app.dijo.tv.feature.home.lofi.PhaseMix
import java.time.Duration
import java.util.Locale
import kotlin.math.roundToInt

/** The Developer mode panel's wording. Pure, so it is tested without drawing. */
object DevText {
    /** A row with nothing to show yet, or one that only applies to the other theme. */
    const val NONE = "–"

    fun fps(frames: FrameSummary?) = frames?.let { "${it.fps} fps" } ?: NONE

    fun slowest(frames: FrameSummary?) = frames?.let { "${it.slowestMs} ms" } ?: NONE

    fun dropped(frames: FrameSummary?) = frames?.let { "${it.dropped} in the last 10 s" } ?: NONE

    /** "3.2 app · 6.8 GPU / 16.7 ms": average ms of work per frame, against the screen's frame time. */
    fun work(work: WorkSummary?, budgetMs: Float) = work?.let { "${it.appMs} app \u00B7 ${it.gpuMs} GPU / ${"%.1f".format(Locale.ROOT, budgetMs)} ms" } ?: NONE

    /**
     * "0.3 s, live 2.4 s · 14 min ago": from Home first asking for the room to the saved picture of it
     * ([pictureMs], null on a first run: "Live 2.4 s · …") and to the live room, and how long ago that start was.
     */
    fun start(pictureMs: Long?, liveMs: Long?, atMillis: Long, nowMillis: Long): String {
        if (liveMs == null) return NONE
        val live = "${seconds(liveMs)} s \u00B7 ${ago(nowMillis - atMillis)}"
        return if (pictureMs != null) "${seconds(pictureMs)} s, live $live" else "Live $live"
    }

    private fun seconds(ms: Long) = "%.1f".format(Locale.ROOT, ms / 1000.0)

    fun memory(bytes: Long?) = bytes?.let { "${mb(it)} MB" } ?: NONE

    /** "48 MB · 3 min ago": the app's memory a moment after Home was last left, or "–" before it has been. */
    fun away(bytes: Long?, atMillis: Long, nowMillis: Long) = bytes?.let { "${mb(it)} MB \u00B7 ${ago(nowMillis - atMillis)}" } ?: NONE

    /** "92 MB (images 38 · caches 33)": the app's total, then what the Lo-fi room holds of it. */
    fun memory(bytes: Long, room: LofiReport) = "${mb(bytes)} MB (images ${mb(room.imageBytes)} \u00B7 caches ${mb(room.cacheBytes)})"

    /** "96 ms · 2 min ago": the last Lo-fi frame's draw time (decoding included) and how long ago. */
    fun redraw(room: LofiReport, nowMillis: Long): String {
        return "${room.redrawMs} ms \u00B7 ${ago(nowMillis - room.atMillis)}"
    }

    private fun ago(millis: Long): String {
        val ago = maxOf(0L, millis) / 1000
        return when {
            ago < 60 -> "$ago s ago"
            ago < 3600 -> "${ago / 60} min ago"
            else -> "${ago / 3600} h ago"
        }
    }

    /**
     * "Dusk 70% · Night 30%": the times of day in the light, the biggest share first. The biggest
     * takes what rounding leaves, so the shares always add up to 100%.
     */
    fun light(mix: PhaseMix): String {
        val shares = listOf("Dawn" to mix.dawn, "Day" to mix.day, "Dusk" to mix.dusk, "Night" to mix.night)
            .sortedByDescending { it.second }
        val rest = shares.drop(1).map { (name, share) -> name to (share * 100).roundToInt() }
        val first = shares.first().first to 100 - rest.sumOf { it.second }
        return (listOf(first) + rest).filter { it.second > 0 }.joinToString(" \u00B7 ") { (name, percent) -> "$name $percent%" }
    }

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

    fun music(status: MusicStatus) = when (status) {
        MusicStatus.PLAYING -> "Playing"
        MusicStatus.SWITCHED_OFF -> "Off (music button)"
        MusicStatus.NO_MUSIC -> "None for this theme"
        MusicStatus.AWAY -> "Stopped: Home not in front"
        MusicStatus.OTHER_SOUND -> "Waiting: other sound playing"
    }

    /** "key · 12 s ago" or "home screen · 3 min ago": how the last Home press that opened dijo-tv was caught. */
    fun homeButton(catch: HomeCaptureLog.Catch?, nowMillis: Long) = catch?.let {
        "${if (it.via == HomeCaptureLog.Via.KEY) "key" else "home screen"} \u00B7 ${ago(nowMillis - it.atMillis)}"
    } ?: NONE

    /**
     * "settings › home·skip › dijo": the last windows Home capture saw, oldest first. "home" is Google
     * TV's home: "·skip" when ignored because dijo-tv had opened a page, "·open" when it opened dijo-tv.
     */
    fun windows(seen: List<HomeCaptureLog.Seen>, ownPackage: String): String =
        seen.takeLast(3).joinToString(" \u203A ") { s ->
            val name = when {
                s.packageName == ownPackage -> "dijo"
                s.packageName in HOMES -> "home"
                s.packageName.contains("settings") -> "settings"
                else -> s.packageName.substringAfterLast('.').take(10)
            }
            name + when (s.outcome) {
                HomeCaptureLog.Outcome.IGNORED_AWAY -> "\u00B7skip"
                HomeCaptureLog.Outcome.OPENED -> "\u00B7open"
                else -> ""
            }
        }.ifEmpty { NONE }

    /** The Previews row: how the probe went (asking, not allowed, failed) or how many favorites share. */
    fun previews(probe: PreviewProbe?): String = when (probe) {
        null -> "checking\u2026"
        PreviewProbe.NotAllowed -> "not allowed"
        is PreviewProbe.Failed -> "failed \u00B7 ${probe.reason}"
        is PreviewProbe.Read -> if (probe.apps.isEmpty()) "no favorite apps" else "${probe.apps.values.count { !it.isEmpty }} of ${probe.apps.size} apps share"
    }

    /**
     * The Playing row: whether dijo-tv may see other apps' playback, and if so the session that matters
     * most (playing first, Spotify first): "Spotify · playing · art · +1 · Song – Artist", the track last
     * since the panel cuts long rows.
     */
    fun playing(now: NowPlaying?): String = when (now) {
        null -> "checking\u2026"
        NowPlaying.NotAllowed -> "not allowed"
        is NowPlaying.Failed -> "failed \u00B7 ${now.reason}"
        is NowPlaying.Read -> {
            val first = now.sessions.sortedWith(
                compareBy<Session> { it.state != PlayState.PLAYING }.thenBy { !it.packageName.startsWith(SPOTIFY) },
            ).firstOrNull()
            if (first == null) {
                "nothing playing"
            } else {
                val app = if (first.packageName.startsWith(SPOTIFY)) "Spotify" else first.packageName.substringAfterLast('.')
                val track = listOfNotNull(first.title, first.artist).joinToString(" \u2013 ").ifEmpty { "no title" }
                val more = if (now.sessions.size > 1) " \u00B7 +${now.sessions.size - 1}" else ""
                "$app \u00B7 ${first.state.name.lowercase()} \u00B7 ${if (first.hasArt) "art" else "no art"}$more \u00B7 $track"
            }
        }
    }

    /** One row per favorite app under Previews: its name and what it shares; none until read. */
    fun previewApps(probe: PreviewProbe?, labels: Map<String, String>): List<Pair<String, String>> =
        (probe as? PreviewProbe.Read)?.apps?.map { (pkg, shared) ->
            (labels[pkg] ?: pkg.substringAfterLast('.')) to shared(shared)
        }.orEmpty()

    // "12 prev · 3 next · web pic · 2 clip": preview rows, Continue watching items, whether the first
    // picture is a web address (or a file dijo-tv could open, or not), and how many have a clip.
    private fun shared(s: Shared): String = if (s.isEmpty) {
        "nothing shared"
    } else {
        listOfNotNull(
            "${s.previews} prev",
            "${s.watchNext} next".takeIf { s.watchNext > 0 },
            when (s.picture) {
                PictureAccess.WEB -> "web pic"
                PictureAccess.OPENS -> "pic ok"
                PictureAccess.BLOCKED -> "pic blocked"
                PictureAccess.NONE -> "no pic"
            },
            "${s.withVideo} clip".takeIf { s.withVideo > 0 },
        ).joinToString(" \u00B7 ")
    }

    private val HOMES = setOf("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher")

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

    private fun mb(bytes: Long) = (bytes + MB / 2) / MB

    private const val MB = 1024L * 1024L
}

/** The panel's rows from what was measured. [room] is the Lo-fi room's last frame, null on Default: its rows show a dash. */
fun devPanelState(
    readout: DevReadout,
    room: LofiReport?,
    weather: String,
    location: String,
    app: String,
    music: MusicStatus,
    start: String = DevText.NONE,
    away: String = DevText.NONE,
    homeButton: String = DevText.NONE,
    windows: String = DevText.NONE,
    previews: String = DevText.NONE,
    previewApps: List<Pair<String, String>> = emptyList(),
    playing: String = DevText.NONE,
) = DevPanelState(
    fps = DevText.fps(readout.frames),
    smooth = readout.frames?.smooth ?: true,
    slowest = DevText.slowest(readout.frames),
    dropped = DevText.dropped(readout.frames),
    work = DevText.work(readout.work, readout.budgetMs),
    redraw = room?.let { DevText.redraw(it, readout.atMillis) } ?: DevText.NONE,
    start = start,
    memory = room?.let { DevText.memory(readout.memoryBytes, it) } ?: DevText.memory(readout.memoryBytes),
    away = away,
    light = room?.let { DevText.light(it.mix) } ?: DevText.NONE,
    music = DevText.music(music),
    homeButton = homeButton,
    windows = windows,
    previews = previews,
    previewApps = previewApps,
    playing = playing,
    weather = weather,
    location = location,
    app = app,
)
