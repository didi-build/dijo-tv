package app.dijo.tv.system.tv

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap

/** An app that appears in Google TV's apps list, with its 16:9 banner when it has one. */
data class TvApp(
    val packageName: String,
    val label: String,
    val banner: Bitmap?,
    val icon: Bitmap?,
)

/** Installed TV apps and how to open them. An interface so screens are tested with fakes. */
interface TvApps {
    /** Every launchable TV app except dijo-tv itself, sorted by label. Slow: call off the main thread. */
    fun installed(): List<TvApp>

    /** The intent that opens [packageName], or null if it is not installed. */
    fun launchIntent(packageName: String): Intent?
}

class PackageManagerTvApps(private val context: Context) : TvApps {
    private val pm: PackageManager get() = context.packageManager

    override fun installed(): List<TvApp> {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        return pm.queryIntentActivities(query, 0)
            .map { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { info ->
                val banner = info.loadBanner(pm) ?: info.applicationInfo.loadBanner(pm)
                TvApp(
                    packageName = info.packageName,
                    label = info.loadLabel(pm).toString(),
                    banner = banner?.toBitmap(BANNER_W, BANNER_H),
                    icon = info.loadIcon(pm)?.toBitmap(ICON_SIZE, ICON_SIZE),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    override fun launchIntent(packageName: String): Intent? =
        (pm.getLeanbackLaunchIntentForPackage(packageName) ?: pm.getLaunchIntentForPackage(packageName))
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private companion object {
        // Android TV banners are 320 x 180 dp; keep them at 2x for a sharp 1080p tile.
        const val BANNER_W = 640
        const val BANNER_H = 360
        const val ICON_SIZE = 192
    }
}
