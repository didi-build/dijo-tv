package app.dijo.tv.system.tv

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The name this TV shows in a phone's Cast menu. Google TV uses the device name (Settings › System
 * › About › Device name) as its Cast name; it is watched, so a rename shows on Home straight away.
 */
class DeviceCastName(context: Context) {
    private val resolver = context.applicationContext.contentResolver
    private val current = MutableStateFlow(read())
    val name: StateFlow<String?> = current.asStateFlow()

    init {
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.DEVICE_NAME),
            false,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    current.value = read()
                }
            },
        )
    }

    private fun read(): String? = castName(Settings.Global.getString(resolver, Settings.Global.DEVICE_NAME))
}

/** A usable Cast name, or null (unset or blank) so Home shows nothing rather than an empty line. */
fun castName(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }
