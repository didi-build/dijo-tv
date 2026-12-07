package app.dijo.tv.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Press or hold, as a remote sends them: with key repeats, without them, and interrupted. */
class HoldGestureTest {
    private val events = mutableListOf<String>()
    private val gesture = HoldGesture(onClick = { events += "click" }, onHold = { events += "hold" })

    @Test fun `a short press clicks on release`() {
        assertTrue(gesture.keyDown(0, false))
        gesture.keyUp()
        assertEquals(listOf("click"), events)
    }

    @Test fun `a remote that repeats the key while held holds on the first repeat, once`() {
        gesture.keyDown(0, false)
        gesture.keyDown(1, false)
        gesture.keyDown(2, true)
        gesture.keyDown(3, false)
        gesture.keyUp()
        assertEquals(listOf("hold"), events)
    }

    @Test fun `a remote that sends no repeats holds when the long-press time passes`() {
        gesture.keyDown(0, false)
        gesture.holdTimeReached()
        gesture.keyUp()
        assertEquals(listOf("hold"), events)
    }

    @Test fun `the timer after a repeat-hold does not hold again`() {
        gesture.keyDown(0, false)
        gesture.keyDown(1, false)
        gesture.holdTimeReached()
        gesture.keyUp()
        assertEquals(listOf("hold"), events)
    }

    @Test fun `a late timer after release does nothing`() {
        gesture.keyDown(0, false)
        gesture.keyUp()
        gesture.holdTimeReached()
        assertEquals(listOf("click"), events)
    }

    @Test fun `a press that started on another control does nothing here`() {
        assertFalse(gesture.keyDown(4, false))
        gesture.keyUp()
        assertEquals(emptyList<String>(), events)
    }

    @Test fun `losing focus mid-press fires nothing`() {
        gesture.keyDown(0, false)
        gesture.cancel()
        gesture.keyUp()
        gesture.holdTimeReached()
        assertEquals(emptyList<String>(), events)
    }

    @Test fun `each press is decided on its own`() {
        gesture.keyDown(0, false); gesture.keyDown(1, false); gesture.keyUp()
        gesture.keyDown(0, false); gesture.keyUp()
        assertEquals(listOf("hold", "click"), events)
    }

    private val plain = HoldGesture(onClick = { events += "click" }, onHold = null)

    @Test fun `a plain button ignores repeats from a hold that began elsewhere`() {
        plain.keyDown(5, false)
        plain.keyDown(6, true)
        plain.keyUp()
        assertEquals(emptyList<String>(), events)
    }

    @Test fun `a plain button clicks on release even after a long press`() {
        assertFalse(plain.keyDown(0, false))
        plain.keyDown(1, false)
        plain.keyDown(2, true)
        plain.holdTimeReached()
        plain.keyUp()
        assertEquals(listOf("click"), events)
    }
}
