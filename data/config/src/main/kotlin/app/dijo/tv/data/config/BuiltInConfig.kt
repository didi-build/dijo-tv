package app.dijo.tv.data.config

import android.content.Context

/** tv-config/config.json as packaged in the APK (see this module's build file). */
fun builtInConfigText(context: Context): String =
    context.assets.open("config.json").bufferedReader().use { it.readText() }
