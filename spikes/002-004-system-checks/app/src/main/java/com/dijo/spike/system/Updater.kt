package com.dijo.spike.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock

/**
 * Spike 003. Installs the next version of this same app from the APK bundled in assets
 * (v1 carries v2, v2 carries v3), through PackageInstaller, the same API the real updater uses.
 * Logs whether Android asked for confirmation, so we learn if later updates can skip the dialog.
 */
object Updater {
    fun hasNext(context: Context): Boolean = runCatching { context.assets.open("next.apk").close() }.isSuccess

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun installNext(context: Context) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            context.assets.open("next.apk").use { input ->
                session.openWrite("next.apk", 0, -1).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            context.getSharedPreferences("update", Context.MODE_PRIVATE).edit()
                .putLong("startedUptime", SystemClock.uptimeMillis())
                .putLong("startedWall", System.currentTimeMillis())
                .putBoolean("promptShown", false)
                .apply()
            val pending = PendingIntent.getBroadcast(
                context, sessionId, Intent(context, InstallResultReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(pending.intentSender)
        }
        SpikeLog.add(context, "update", "install of next version started (from v${BuildConfig.SPIKE_VERSION}, installer of record: ${installerOfRecord(context)})")
    }

    fun installerOfRecord(context: Context): String = runCatching {
        if (Build.VERSION.SDK_INT >= 30) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName ?: "unknown"
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName) ?: "unknown"
        }
    }.getOrDefault("unknown")
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                context.getSharedPreferences("update", Context.MODE_PRIVATE).edit().putBoolean("promptShown", true).apply()
                SpikeLog.add(context, "update", "Android asked for confirmation (dialog shown)")
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { context.startActivity(it) }
            }
            PackageInstaller.STATUS_SUCCESS -> SpikeLog.add(context, "update", "install reported success")
            else -> SpikeLog.add(context, "update", "install failed: status $status $message")
        }
    }
}

/** Runs in the NEW version right after an update: records the result and reopens the screen. */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("update", Context.MODE_PRIVATE)
        val seconds = (System.currentTimeMillis() - prefs.getLong("startedWall", System.currentTimeMillis())) / 1000
        val prompt = if (prefs.getBoolean("promptShown", false)) "WITH confirmation dialog" else "WITHOUT any dialog"
        SpikeLog.add(context, "update", "now running v${BuildConfig.SPIKE_VERSION}: updated $prompt in ${seconds}s; installer of record: ${Updater.installerOfRecord(context)}")
        runCatching {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onSuccess {
            SpikeLog.add(context, "update", "reopened the screen after update")
        }.onFailure {
            SpikeLog.add(context, "update", "could not reopen the screen after update: ${it.javaClass.simpleName}")
        }
    }
}
