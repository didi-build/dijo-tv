package app.dijo.tv.feature.home.lofi

import android.os.Process
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/**
 * Where the live room's heavy work runs (decoding its images, drawing its frames): one thread, at a
 * low priority, so it takes the CPU only when the UI and render threads leave it free. That work used
 * to run on the shared pools at normal priority, next to the frames of Home opening, and Home dropped
 * frames in its first seconds (Dec 11). The picture covering the room hides the extra time it takes.
 */
internal object RoomWork {
    val dispatcher: CoroutineDispatcher = Executors.newSingleThreadExecutor { task ->
        Thread({
            Process.setThreadPriority(PRIORITY)
            task.run()
        }, "lofi-room").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    /**
     * Just short of Android's background priority: at background priority the thread would also be
     * moved to the slow cores, and the room would take seconds longer to wake up.
     */
    private const val PRIORITY = Process.THREAD_PRIORITY_BACKGROUND + Process.THREAD_PRIORITY_MORE_FAVORABLE
}
