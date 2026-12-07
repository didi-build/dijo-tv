package app.dijo.tv.system.homecapture

/**
 * Decides when a Home press should bring dijo-tv forward. Two signals can report the same press:
 * the Home key itself (when the TV lets the service see it) and Google TV's home window appearing
 * (the backstop). Whichever comes first wins; the other, within [dedupeMs], is ignored.
 */
class HomeTrigger(private val homePackages: Set<String>, private val dedupeMs: Long = DEDUPE_MS) {
    private var lastLaunch: Long? = null

    /** Home key released. Returns true when dijo-tv should open. */
    fun homeKeyUp(nowMs: Long): Boolean = launchOnce(nowMs)

    /** A window came to the front. Returns true when it is Google TV's home and dijo-tv should open. */
    fun windowShown(packageName: String?, nowMs: Long): Boolean =
        packageName != null && packageName in homePackages && launchOnce(nowMs)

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
