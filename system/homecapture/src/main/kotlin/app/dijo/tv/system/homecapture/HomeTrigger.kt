package app.dijo.tv.system.homecapture

/**
 * Decides when a Home press should bring dijo-tv forward. Two signals can report the same press:
 * the Home key itself (when the TV lets the service see it) and Google TV's home window appearing
 * (the backstop). Whichever comes first wins; the other, within [dedupeMs], is ignored.
 *
 * While a screen dijo-tv opened on purpose is up (the TV's settings: from [leftOnPurpose] until
 * dijo-tv, [ownPackage], is back in front), Google TV's home window is ignored: on this TV it shows
 * behind the settings panel as it opens, after the panel, and again behind its sub-menus, so it
 * cannot tell a Home press from a page opening (Dec 11). The Home key still works then.
 */
class HomeTrigger(
    private val homePackages: Set<String>,
    private val ownPackage: String,
    private val dedupeMs: Long = DEDUPE_MS,
) {
    private var lastLaunch: Long? = null
    private var away = false

    /** Home key released. Returns true when dijo-tv should open. */
    fun homeKeyUp(nowMs: Long): Boolean {
        away = false
        return launchOnce(nowMs)
    }

    /** A window of [packageName] came to the front: what it leads to. */
    fun windowShown(packageName: String?, nowMs: Long): HomeCaptureLog.Outcome {
        if (packageName == ownPackage) away = false
        return when {
            packageName == null || packageName !in homePackages -> HomeCaptureLog.Outcome.OTHER
            away -> HomeCaptureLog.Outcome.IGNORED_AWAY
            launchOnce(nowMs) -> HomeCaptureLog.Outcome.OPENED
            else -> HomeCaptureLog.Outcome.SAME_PRESS
        }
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
