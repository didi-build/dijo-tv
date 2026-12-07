package app.dijo.tv.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import kotlin.random.Random

class ConnectivityTest {
    @Test fun `no network is offline whatever GitHub last said`() {
        assertEquals(Connectivity.OFFLINE, connectivityOf(networkUp = false, githubReachable = true))
        assertEquals(Connectivity.OFFLINE, connectivityOf(networkUp = false, githubReachable = false))
    }

    @Test fun `network up but GitHub failing is limited`() {
        assertEquals(Connectivity.LIMITED, connectivityOf(networkUp = true, githubReachable = false))
        assertEquals(Connectivity.ONLINE, connectivityOf(networkUp = true, githubReachable = true))
    }

    @Test fun `backoff follows the documented steps, then stays at 30 minutes`() {
        val noJitter = object : Random() {
            override fun nextBits(bitCount: Int) = 0
            override fun nextDouble(from: Double, until: Double) = 0.0
        }
        val minutes = (1..7).map { Backoff.delayAfter(it, noJitter).toMillis() / 60_000.0 }
        assertEquals(listOf(0.5, 1.0, 2.0, 5.0, 15.0, 30.0, 30.0), minutes)
    }

    @Test fun `jitter stays within 10 percent`() {
        val random = Random(42)
        repeat(200) {
            val d = Backoff.delayAfter(4, random)
            assertTrue(d >= Duration.ofSeconds(270) && d <= Duration.ofSeconds(330))
        }
    }
}
