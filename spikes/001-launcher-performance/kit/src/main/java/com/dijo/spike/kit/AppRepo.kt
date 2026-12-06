package com.dijo.spike.kit

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.drawable.toBitmap

data class TvApp(val pkg: String, val label: String)

/**
 * Lists the TV's launchable apps and renders each one as a 16:9 card bitmap.
 * Shared by both prototypes so the work behind the screen is identical.
 */
class AppRepo(private val context: Context) {
    private val pm: PackageManager = context.packageManager

    private fun resolveAll(): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
    }

    fun list(): List<TvApp> = resolveAll()
        .map { TvApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .filter { it.pkg != context.packageName && !it.pkg.startsWith("com.dijo.spike") }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }

    /** A 320x180 card: the app's TV banner if it has one, else its icon on a dark tile. */
    fun card(pkg: String): Bitmap {
        val ri = resolveAll().firstOrNull { it.activityInfo.packageName == pkg }
        val out = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val banner = ri?.activityInfo?.loadBanner(pm) ?: ri?.activityInfo?.applicationInfo?.loadBanner(pm)
        if (banner != null) {
            canvas.drawBitmap(banner.toBitmap(CARD_W, CARD_H), 0f, 0f, null)
        } else {
            canvas.drawColor(Color.rgb(38, 42, 56))
            val icon = (ri?.loadIcon(pm) ?: pm.defaultActivityIcon).toBitmap(ICON, ICON)
            canvas.drawBitmap(icon, (CARD_W - ICON) / 2f, (CARD_H - ICON) / 2f, null)
        }
        return out
    }

    fun launchIntent(pkg: String): Intent? =
        pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)

    companion object {
        const val CARD_W = 320
        const val CARD_H = 180
        private const val ICON = 112
    }
}
