package app.dijo.tv.system.homecapture

/**
 * Decides when a Home press should bring dijo-tv forward. Two signals can report the same press:
 * the Home key itself (when the TV lets the service see it) and Google TV's home window appearing
 * (the backstop). Whichever comes first wins; the other, within [dedupeMs], is ignored.
 *
 * When dijo-tv itself opens another screen (the TV's settings), Google TV's home can come forward
 * behind it for a moment; that is not a Home press, so for [leaveGraceMs] after [leftOnPurpose] the
 * home window is ignored. Otherwise dijo-tv would cover the screen it just opened (Dec 11: TV
 * settings could not be opened at all). The Home key itself still works.
 */
class HomeTrigger(
    private val homePackages: Set<String>,
    private val dedupeMs: Long = DEDUPE_MS,
    private val leaveGraceMs: Long = LEAVE_GRACE_MS,
) {
    private var lastLaunch: Long? = null
    private var awayUntil: Long? = null

    /** Home key released. Returns true when dijo-tv should open. */
    fun homeKeyUp(nowMs: Long): Boolean {
        awayUntil = null
        return launchOnce(nowMs)
    }

    /** A window came to the front. Returns true when it is Google TV's home and dijo-tv should open. */
    fun windowShown(packageName: String?, nowMs: Long): Boolean {
        if (packageName == null || packageName !in homePackages) return false
        val away = awayUntil
        if (away != null && nowMs < away) return false
        return launchOnce(nowMs)
    }

    /** dijo-tv is opening another screen on purpose (the TV's settings): see the class comment. */
    fun leftOnPurpose(nowMs: Long) {
        awayUntil = nowMs + leaveGraceMs
    }

    private fun launchOnce(nowMs: Long): Boolean {
        val last = lastLaunch
        if (last != null && nowMs - last < dedupeMs) return false
        lastLaunch = nowMs
        return true
    }

    companion object {
        const val DEDUPE_MS = 1_000L
        const val LEAVE_GRACE_MS = 3_000L

        /** Google TV's home screen and the older Android TV one, in case the system lookup misses them. */
        val KNOWN_HOMES = setOf("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher")
    }
}

/**
 * Whether [component] (as "package/class") is in Android's enabled accessibility services setting,
 * a ":"-separated list in which a class may also be written relative (".Service").
 */
fun isServiceEnabled(setting: String?, packageName: String, className: String): Boolean =
    setting.orEmpty().split(':').any { entry ->
        val parts = entry.trim().split('/')
        if (parts.size != 2 || parts[0] != packageName) return@any false
        val cls = parts[1]
        cls == className || (cls.startsWith('.') && packageName + cls == className)
    }
