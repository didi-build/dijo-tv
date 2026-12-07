package app.dijo.tv.system.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HdmiInputsTest {
    private val sony = "com.sony.dtv.tvinput.external/.ExternalTvInputService"

    private val inputs = listOf(
        InputCandidate("$sony/HW2", "HDMI 1", isHdmi = true, parentId = null),
        InputCandidate("$sony/HW3", "HDMI 2", isHdmi = true, parentId = null),
        InputCandidate("$sony/HW4", "HDMI 3/ARC", isHdmi = true, parentId = null),
        InputCandidate("$sony/HDMI400008", "PlayStation 5", isHdmi = true, parentId = "$sony/HW4"),
        InputCandidate("com.sony.dtv.tvinput.tuner/.TunerService/HW0", "Live TV", isHdmi = false, parentId = null),
    )

    @Test fun `finds the port by its label, including ARC ports`() {
        assertEquals("$sony/HW2", HdmiInputs.find(1, inputs))
        assertEquals("$sony/HW4", HdmiInputs.find(3, inputs))
    }

    @Test fun `picks the port itself, never the device behind it`() {
        assertEquals("$sony/HW4", HdmiInputs.find(3, inputs.reversed()))
    }

    @Test fun `no label naming the port means no guess`() {
        assertNull(HdmiInputs.find(4, inputs))
        assertNull(HdmiInputs.find(1, listOf(InputCandidate("x/HW2", "Game console", isHdmi = true, parentId = null))))
        assertNull(HdmiInputs.find(1, listOf(InputCandidate("x/HW1", "HDMI 1", isHdmi = false, parentId = null))))
    }

    @Test fun `HDMI 1 does not match port 10 or the other way round`() {
        val ten = listOf(InputCandidate("x/HW10", "HDMI 10", isHdmi = true, parentId = null))
        assertNull(HdmiInputs.find(1, ten))
        assertEquals("x/HW10", HdmiInputs.find(10, ten))
    }
}
