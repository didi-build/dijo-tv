package com.dijo.spike.system

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager

/** Spike 004: can a third-party app list the TV's HDMI inputs and switch to one? */
data class InputEntry(val id: String, val label: String, val detail: String)

object Inputs {
    fun list(context: Context): Result<List<InputEntry>> = runCatching {
        val tim = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            ?: error("TvInputManager not available")
        tim.tvInputList.map { info ->
            val type = when (info.type) {
                TvInputInfo.TYPE_HDMI -> "HDMI"
                TvInputInfo.TYPE_TUNER -> "TUNER"
                TvInputInfo.TYPE_COMPOSITE -> "COMPOSITE"
                TvInputInfo.TYPE_COMPONENT -> "COMPONENT"
                TvInputInfo.TYPE_OTHER -> "OTHER"
                else -> "type ${info.type}"
            }
            val label = info.loadLabel(context)?.toString() ?: "?"
            val custom = runCatching { info.loadCustomLabel(context)?.toString() }.getOrNull()
            InputEntry(
                id = info.id,
                label = if (custom.isNullOrBlank()) label else "$label ($custom)",
                detail = "$type · passthrough=${info.isPassthroughInput} · parent=${info.parentId ?: "-"} · id=${info.id}",
            )
        }
    }

    fun switchTo(context: Context, entry: InputEntry) {
        val intent = Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(entry.id))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onSuccess { SpikeLog.add(context, "inputs", "switch requested: ${entry.label}") }
            .onFailure { SpikeLog.add(context, "inputs", "switch FAILED for ${entry.label}: ${it.javaClass.simpleName} ${it.message}") }
    }
}
