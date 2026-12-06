package com.dijo.spike.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SpikeScreen(this) }
    }

    override fun onResume() {
        super.onResume()
        val trigger = PendingTrigger.uptimeMs
        if (trigger > 0) {
            val source = PendingTrigger.source
            PendingTrigger.uptimeMs = 0
            Choreographer.getInstance().postFrameCallback {
                window.decorView.post {
                    val ms = SystemClock.uptimeMillis() - trigger
                    SpikeLog.add(this, "home", "Home -> our screen drawn in $ms ms via $source; ${SpikeLog.processAgeText()}")
                }
            }
        }
    }
}

private val VersionColors = mapOf(1 to Color(0xFF3A7BD5), 2 to Color(0xFFF7971E), 3 to Color(0xFF2EAA5C))

private fun a11yEnabled(c: Context): Boolean {
    val flat = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    return flat.split(':').any { it.startsWith(c.packageName + "/") }
}

private fun homeAliasEnabled(c: Context): Boolean =
    c.packageManager.getComponentEnabledSetting(ComponentName(c, "${c.packageName}.HomeAlias")) ==
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED

private fun setHomeAlias(c: Context, on: Boolean) {
    c.packageManager.setComponentEnabledSetting(
        ComponentName(c, "${c.packageName}.HomeAlias"),
        if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )
    SpikeLog.add(c, "home", "method C (declared as Home app) turned ${if (on) "ON" else "OFF"}")
}

private fun open(c: Context, vararg intents: Intent) {
    for (i in intents) {
        if (runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
    SpikeLog.add(c, "events", "could not open any settings screen")
}

@Composable
private fun SpikeScreen(c: Context) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    @Suppress("UNUSED_EXPRESSION") tick // re-read state every second

    val version = BuildConfig.SPIKE_VERSION
    Box(Modifier.fillMaxSize().background(Color(0xFF12141C))) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 40.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().background(VersionColors[version] ?: Color.Gray).padding(14.dp)) {
                    Text("Spike 2-4 · VERSION v$version", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }

            // ---------- Spike 002: Home capture ----------
            item { Title("002 · Home button capture") }
            item {
                Info("Accessibility service: ${if (a11yEnabled(c)) "ON" else "OFF (turn on: Settings → Accessibility → Spike 2-4 Home capture)"}")
                Info("Capture: ${if (CaptureSettings.enabled(c)) "ON" else "OFF"} · method: ${CaptureSettings.mode(c)} · method C (Home app): ${if (homeAliasEnabled(c)) "ON" else "OFF"}")
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { open(c, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), Intent(Settings.ACTION_SETTINGS)) }) { Text("Accessibility settings") }
                    Button(onClick = {
                        CaptureSettings.setEnabled(c, !CaptureSettings.enabled(c))
                        SpikeLog.add(c, "home", "capture turned ${if (CaptureSettings.enabled(c)) "ON" else "OFF"}")
                    }) { Text(if (CaptureSettings.enabled(c)) "Capture: turn OFF" else "Capture: turn ON") }
                    listOf(CaptureSettings.MODE_WINDOW, CaptureSettings.MODE_KEY, CaptureSettings.MODE_BOTH).forEach { m ->
                        Button(onClick = { CaptureSettings.setMode(c, m); SpikeLog.add(c, "home", "method set to $m") }) {
                            Text(if (CaptureSettings.mode(c) == m) "• Method $m" else "Method $m")
                        }
                    }
                    Button(onClick = { setHomeAlias(c, !homeAliasEnabled(c)) }) { Text(if (homeAliasEnabled(c)) "Method C: OFF" else "Method C: ON") }
                }
            }
            item { Log(SpikeLog.lines(c, "home").take(8) + SpikeLog.lines(c, "events").take(6)) }

            // ---------- Spike 003: self-update ----------
            item { Title("003 · Self-update") }
            item {
                Info("Install permission: ${if (Updater.canInstall(c)) "GRANTED" else "NOT granted"} · installer of record: ${Updater.installerOfRecord(c)} · next version bundled: ${if (Updater.hasNext(c)) "v${version + 1}" else "none (last version)"}")
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        open(
                            c,
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")),
                            Intent(Settings.ACTION_SECURITY_SETTINGS),
                            Intent(Settings.ACTION_SETTINGS),
                        )
                    }) { Text("Allow installs") }
                    if (Updater.hasNext(c)) {
                        Button(onClick = {
                            runCatching { Updater.installNext(c) }
                                .onFailure { SpikeLog.add(c, "update", "could not start install: ${it.javaClass.simpleName} ${it.message}") }
                        }) { Text("Install v${version + 1}") }
                    }
                    Button(onClick = { SpikeLog.clear(c) }) { Text("Clear all logs") }
                }
            }
            item { Log(SpikeLog.lines(c, "update").take(8)) }

            // ---------- Spike 004: HDMI inputs ----------
            item { Title("004 · HDMI inputs") }
            val inputs = Inputs.list(c)
            inputs.onFailure { e -> item { Info("Could not list inputs: ${e.javaClass.simpleName} ${e.message}") } }
            inputs.onSuccess { list ->
                if (list.isEmpty()) item { Info("No inputs returned by the TV.") }
                list.forEach { entry ->
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { Inputs.switchTo(c, entry) }) { Text("Switch: ${entry.label}") }
                            Column { Info(entry.detail) }
                        }
                    }
                }
            }
            item { Log(SpikeLog.lines(c, "inputs").take(6)) }
        }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))

@Composable
private fun Info(text: String) = Text(text, color = Color(0xFFCFD3DC), fontSize = 13.sp)

@Composable
private fun Log(lines: List<String>) {
    Column(Modifier.fillMaxWidth().background(Color(0xFF1C1F2A)).padding(10.dp)) {
        if (lines.isEmpty()) Text("(no entries yet)", color = Color(0xFF8A90A0), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        lines.forEach { Text(it, color = Color(0xFFB8C0D0), fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
    }
}
