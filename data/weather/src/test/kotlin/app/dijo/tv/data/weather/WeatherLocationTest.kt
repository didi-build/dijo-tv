package app.dijo.tv.data.weather

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The "Use this TV's location" switch, its lookups, and which location the weather uses. */
class WeatherLocationTest {
    @get:Rule val tmp = TemporaryFolder()

    private class MemoryStore(var saved: StoredLocation = StoredLocation()) : WeatherLocationStore {
        override fun read() = saved
        override fun write(location: StoredLocation) { saved = location }
    }

    private val exact = LatLon(43.651234, -79.383456)
    private var answer: LocationLookup = LocationLookup.Found(exact, "Bay Street Corridor, Toronto")
    private val store = MemoryStore()
    private val location = WeatherLocation(store) { answer }

    @Test fun `turning it on finds the TV and keeps only about 1 km of precision`() = runTest {
        location.setUseDevice(true)
        assertEquals(LatLon(43.65, -79.38), location.state.value.device)
        assertEquals(StoredLocation(true, LatLon(43.65, -79.38), "Bay Street Corridor, Toronto"), store.saved)
    }

    @Test fun `while on and found, the weather is for the TV's location`() = runTest {
        location.setUseDevice(true)
        val weather = effectiveWeather(HighPark, location.state.value)
        assertEquals(43.65, weather.latitude, 0.0)
        assertEquals(-79.38, weather.longitude, 0.0)
        assertEquals("Bay Street Corridor, Toronto", weather.label)
    }

    @Test fun `without a place name the weather is labelled near this TV`() = runTest {
        answer = LocationLookup.Found(exact)
        location.setUseDevice(true)
        assertEquals(NEAR_THIS_TV, effectiveWeather(HighPark, location.state.value).label)
    }

    @Test fun `off, the weather is the config's, even with a location remembered`() = runTest {
        location.setUseDevice(true)
        location.setUseDevice(false)
        assertSame(HighPark, effectiveWeather(HighPark, location.state.value))
    }

    @Test fun `on but not found yet, the weather stays the config's and the problem is shown`() = runTest {
        answer = LocationLookup.Failed(LocationProblem.NO_PERMISSION)
        location.setUseDevice(true)
        assertSame(HighPark, effectiveWeather(HighPark, location.state.value))
        assertEquals(LocationProblem.NO_PERMISSION, location.state.value.problem)
        assertTrue(location.state.value.useDevice)
    }

    @Test fun `a failed lookup later keeps the last location found`() = runTest {
        location.setUseDevice(true)
        answer = LocationLookup.Failed(LocationProblem.NO_FIX)
        location.locate()
        assertEquals(LatLon(43.65, -79.38), location.state.value.device)
        assertEquals(LocationProblem.NO_FIX, location.state.value.problem)
    }

    @Test fun `fixing the problem and looking again clears it`() = runTest {
        answer = LocationLookup.Failed(LocationProblem.LOCATION_OFF)
        location.setUseDevice(true)
        answer = LocationLookup.Found(exact)
        location.locate()
        assertNull(location.state.value.problem)
        assertFalse(location.state.value.locating)
    }

    @Test fun `looking up while off does nothing`() = runTest {
        location.locate()
        assertNull(location.state.value.device)
    }

    @Test fun `the switch and location survive a restart, rounded on disk`() = runTest {
        val files = FileWeatherLocationStore(tmp.root)
        WeatherLocation(files) { LocationLookup.Found(exact, "Bay Street Corridor, Toronto") }.setUseDevice(true)
        val restarted = WeatherLocation(FileWeatherLocationStore(tmp.root)) { error("not looked up") }
        assertEquals(
            WeatherLocationState(useDevice = true, device = LatLon(43.65, -79.38), place = "Bay Street Corridor, Toronto"),
            restarted.state.value,
        )
        assertFalse(tmp.root.resolve("location.json").readText().contains("43.6512"))
    }

    @Test fun `an unreadable file starts with the switch off`() {
        tmp.root.resolve("location.json").writeText("not json")
        assertEquals(StoredLocation(), FileWeatherLocationStore(tmp.root).read())
    }
}
