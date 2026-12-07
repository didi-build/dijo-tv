package app.dijo.tv.system.homecapture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One Home press opens dijo-tv once, whichever signal reports it first. */
class HomeTriggerTest {
    private val googleHome = "com.google.android.apps.tv.launcherx"
    private val trigger = HomeTrigger(setOf(googleHome))

    @Test fun `the Home key opens dijo-tv`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
    }

    @Test fun `Google TV's home window opens dijo-tv`() {
        assertTrue(trigger.windowShown(googleHome, nowMs = 10_000))
    }

    @Test fun `other apps' windows are left alone`() {
        assertFalse(trigger.windowShown("com.netflix.ninja", nowMs = 10_000))
        assertFalse(trigger.windowShown(null, nowMs = 10_000))
    }

    @Test fun `the home window right after the Home key is the same press`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertFalse(trigger.windowShown(googleHome, nowMs = 10_300))
    }

    @Test fun `a later press opens dijo-tv again`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertTrue(trigger.homeKeyUp(nowMs = 12_000))
    }
}

/** Reading Android's enabled accessibility services setting. */
class IsServiceEnabledTest {
    private val pkg = "app.dijo.tv"
    private val cls = "app.dijo.tv.system.homecapture.HomeCaptureService"

    @Test fun `found among other services`() {
        assertTrue(isServiceEnabled("com.other/.Talk:$pkg/$cls", pkg, cls))
    }

    @Test fun `found when written relative to the package`() {
        assertTrue(isServiceEnabled("app.dijo.tv.system/.homecapture.X:$pkg/.system.homecapture.HomeCaptureService", pkg, cls))
    }

    @Test fun `off when missing, empty or unset`() {
        assertFalse(isServiceEnabled("com.other/.Talk", pkg, cls))
        assertFalse(isServiceEnabled("", pkg, cls))
        assertFalse(isServiceEnabled(null, pkg, cls))
    }

    @Test fun `another app's service with the same class name does not count`() {
        assertFalse(isServiceEnabled("app.dijo.tv.debug/$cls", pkg, cls))
    }
}
