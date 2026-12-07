package app.dijo.tv.data.update

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.random.Random

/** The check schedule on virtual time: on start, every 12 h, offline, failures. */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateSyncTest {
    private val hour = 3_600_000L
    private val minute = 60_000L

    private val noJitter = object : Random() {
        override fun nextBits(bitCount: Int) = 0
        override fun nextDouble(from: Double, until: Double) = 0.0
    }

    private class FakeChecker(private val clock: () -> Instant, override var lastChecked: Instant?) : UpdateChecker {
        var calls = 0
        var ok = true
        override suspend fun check(): Boolean {
            calls++
            if (ok) lastChecked = clock()
            return ok
        }
    }

    private fun TestScope.setup(networkUp: Boolean = true, checkedHoursAgo: Long? = null): Triple<FakeChecker, MutableStateFlow<Boolean>, UpdateSync> {
        val clock = { Instant.ofEpochMilli(testScheduler.currentTime) }
        val checker = FakeChecker(clock, checkedHoursAgo?.let { Instant.ofEpochMilli(testScheduler.currentTime - it * hour) })
        val network = MutableStateFlow(networkUp)
        return Triple(checker, network, UpdateSync(checker, MutableStateFlow(Duration.ofHours(12)), network, clock, noJitter))
    }

    @Test fun `never checked, checks at once, then every 12 hours`() = runTest {
        val (checker, _, sync) = setup()
        val job = launch { sync.run() }
        runCurrent()
        assertEquals(1, checker.calls)
        advanceTimeBy(12 * hour - 1); runCurrent()
        assertEquals(1, checker.calls)
        advanceTimeBy(1); runCurrent()
        assertEquals(2, checker.calls)
        job.cancel()
    }

    @Test fun `checked 10 hours ago, waits the remaining 2`() = runTest {
        val (checker, _, sync) = setup(checkedHoursAgo = 10)
        val job = launch { sync.run() }
        advanceTimeBy(2 * hour - 1); runCurrent()
        assertEquals(0, checker.calls)
        advanceTimeBy(1); runCurrent()
        assertEquals(1, checker.calls)
        job.cancel()
    }

    @Test fun `nothing is checked while offline`() = runTest {
        val (checker, network, sync) = setup(networkUp = false)
        val job = launch { sync.run() }
        advanceTimeBy(48 * hour); runCurrent()
        assertEquals(0, checker.calls)
        network.value = true
        runCurrent()
        assertEquals(1, checker.calls)
        job.cancel()
    }

    @Test fun `failures retry with backoff, then the 12 hour schedule resumes`() = runTest {
        val (checker, _, sync) = setup()
        checker.ok = false
        val job = launch { sync.run() }
        runCurrent()
        assertEquals(1, checker.calls)
        advanceTimeBy(30_000); runCurrent()
        assertEquals(2, checker.calls)
        checker.ok = true
        advanceTimeBy(1 * minute); runCurrent()
        assertEquals(3, checker.calls)
        advanceTimeBy(12 * hour); runCurrent()
        assertEquals(4, checker.calls)
        job.cancel()
    }
}
