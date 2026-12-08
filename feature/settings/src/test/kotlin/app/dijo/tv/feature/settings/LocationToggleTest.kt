package app.dijo.tv.feature.settings

import app.dijo.tv.data.weather.LatLon
import app.dijo.tv.data.weather.LocationProblem
import app.dijo.tv.data.weather.WeatherLocationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The location switch: what happens after it is turned on, and what its second line says. */
class LocationToggleTest {
    private fun on(problem: LocationProblem? = null, device: LatLon? = null, locating: Boolean = false) =
        WeatherLocationState(useDevice = true, device = device, locating = locating, problem = problem)

    @Test fun `no permission asks for it`() {
        assertEquals(LocationFix.ASK_PERMISSION, fixAfterTurningOn(on(LocationProblem.NO_PERMISSION)))
    }

    @Test fun `location off on the TV opens its location page`() {
        assertEquals(LocationFix.OPEN_LOCATION_SETTINGS, fixAfterTurningOn(on(LocationProblem.LOCATION_OFF)))
    }

    @Test fun `found, or simply not found, needs nothing more`() {
        assertEquals(LocationFix.NONE, fixAfterTurningOn(on(device = LatLon(43.65, -79.38))))
        assertEquals(LocationFix.NONE, fixAfterTurningOn(on(LocationProblem.NO_FIX)))
    }

    @Test fun `an instant no means the prompt never showed`() {
        assertTrue(promptWasSkipped(granted = false, answeredAfterMs = 40))
        assertFalse(promptWasSkipped(granted = false, answeredAfterMs = 3_000))
        assertFalse(promptWasSkipped(granted = true, answeredAfterMs = 40))
    }

    @Test fun `the second line says what the weather uses or what is in the way`() {
        val place = "High Park"
        assertEquals("Off · weather for High Park", SettingsText.locationDetail(WeatherLocationState(), place))
        assertEquals("Finding this TV…", SettingsText.locationDetail(on(locating = true), place))
        assertEquals("Needs permission · weather for High Park", SettingsText.locationDetail(on(LocationProblem.NO_PERMISSION), place))
        assertEquals(
            "Location is off on this TV · weather for High Park",
            SettingsText.locationDetail(on(LocationProblem.LOCATION_OFF), place),
        )
        assertEquals("Couldn't find this TV · weather for High Park", SettingsText.locationDetail(on(LocationProblem.NO_FIX), place))
        assertEquals("On · near 43.65, -79.38", SettingsText.locationDetail(on(device = LatLon(43.65, -79.38)), place))
        assertEquals(
            "On · High Park, Toronto (approximate)",
            SettingsText.locationDetail(on(device = LatLon(43.65, -79.38)).copy(place = "High Park, Toronto"), place),
        )
    }

    @Test fun `a later failure with a known location still says on`() {
        assertEquals(
            "On · near 43.65, -79.38",
            SettingsText.locationDetail(on(LocationProblem.NO_FIX, device = LatLon(43.65, -79.38)), "High Park"),
        )
    }
}
