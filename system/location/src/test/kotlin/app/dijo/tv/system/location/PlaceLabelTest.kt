package app.dijo.tv.system.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The area's name as Settings shows it: never more precise than a neighbourhood. */
class PlaceLabelTest {
    @Test fun `neighbourhood and city`() = assertEquals("High Park, Toronto", placeLabel("High Park", "Toronto", "Ontario"))

    @Test fun `city alone when there is no neighbourhood`() = assertEquals("Toronto", placeLabel(null, "Toronto", "Ontario"))

    @Test fun `no repeat when the neighbourhood is the city`() = assertEquals("Toronto", placeLabel("toronto", "Toronto", null))

    @Test fun `the province as a last resort`() = assertEquals("Ontario", placeLabel(" ", null, "Ontario"))

    @Test fun `nothing known`() = assertNull(placeLabel(null, null, null))
}
