package app.dijo.tv.feature.home

import android.os.Debug

/** The app's Java heap in use plus its native heap, where Android keeps bitmaps: what Developer mode calls memory. */
internal fun appMemoryBytes(): Long = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() } + Debug.getNativeHeapAllocatedSize()
