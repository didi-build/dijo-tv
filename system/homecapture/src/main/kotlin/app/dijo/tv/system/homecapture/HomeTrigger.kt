package app.dijo.tv.system.homecapture

/**
 * Decides when a Home press should bring dijo-tv forward. Two signals can report the same press:
 * the Home key itself (when the TV lets the service see it) and Google TV's home window appearing
 * (the backstop). Whichever comes first wins; the other, within [dedupeMs], is ignored.
 *
 * While a screen dijo-tv opened on purpose is up (the TV's settings, from [leftOnPurpose] until
 * dijo-tv, [ownPackage], is back in front), Google TV's home flashes behind each page as it opens:
 * that is not a Home press. Then the home window counts only if it stays in front for [settleMs]
 * with no other window after it: the caller asks [homeStayed] that long after [windowShown] said
 * [Shown.WAIT]. Otherwise dijo-tv would cover the page just opened (Dec 11: TV settings, and then
 * each of its sub-menus). The Home key itself still works at once.
 */
class HomeTrigger(
    private val homePackages: Set<String>,
    private val ownPackage: String,
    private val dedupeMs: Long = DEDUPE_MS,
    private val settleMs: Long = SETTLE_MS,
) {
    /** What a window coming to the front means. */
    enum class Shown { IGNORE, OPEN, WAIT }

    private var lastLaunch: Long? = null
    private var away = false
    private var lastWindow: String? = null
    private var lastWindowAt = 0L

    /** Home key released. Returns true when dijo-tv should open. */
    fun homeKeyUp(nowMs: Long): Boolean {
        away = false
        return launchOnce(nowMs)
    }

    /** A window of [packageName] came to the front. */
    fun windowShown(packageName: String?, nowMs: Long): Shown {
        lastWindow = packageName
        lastWindowAt = nowMs
        if (packageName == ownPackage) away = false
        if (packageName == null || packageName !in homePackages) return Shown.IGNORE
        if (away) return Shown.WAIT
        return if (launchOnce(nowMs)) Shown.OPEN else Shown.IGNORE
    }

    /** [settleMs] after a [Shown.WAIT]: true when Google TV's home is still in front, so dijo-tv should open. */
    fun homeStayed(nowMs: Long): Boolean {
        val stayed = away && lastWindow in homePackages && nowMs - lastWindowAt >= settleMs
        if (!stayed) return false
        away = false
        return launchOnce(nowMs)
    }

    /** dijo-tv is opening another screen on purpose (the TV's settings): see the class comment. */
    fun leftOnPurpose() {
        away = true
    }

    private fun launchOnce(nowMs: Long): Boolean {
        val last = lastLaunch
        if (last != null && nowMs - last < dedupeMs) return false
        lastLaunch = nowMs
        return true
    }

    companion object {
        const val DEDUPE_MS = 1_000L
        const val SETTLE_MS = 1_200L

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
