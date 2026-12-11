package app.dijo.tv.system.homecapture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One Home press opens dijo-tv once, whichever signal reports it first; pages dijo-tv opens stay open. */
class HomeTriggerTest {
    private val googleHome = "com.google.android.apps.tv.launcherx"
    private val dijo = "app.dijo.tv"
    private val sonySettings = "com.android.tv.settings"
    private val trigger = HomeTrigger(setOf(googleHome), dijo)
    private val settle = HomeTrigger.SETTLE_MS

    @Test fun `the Home key opens dijo-tv`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
    }

    @Test fun `Google TV's home window opens dijo-tv`() {
        assertEquals(HomeTrigger.Shown.OPEN, trigger.windowShown(googleHome, nowMs = 10_000))
    }

    @Test fun `other apps' windows are left alone`() {
        assertEquals(HomeTrigger.Shown.IGNORE, trigger.windowShown("com.netflix.ninja", nowMs = 10_000))
        assertEquals(HomeTrigger.Shown.IGNORE, trigger.windowShown(null, nowMs = 10_000))
    }

    @Test fun `the home window right after the Home key is the same press`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertEquals(HomeTrigger.Shown.IGNORE, trigger.windowShown(googleHome, nowMs = 10_300))
    }

    @Test fun `a later press opens dijo-tv again`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertTrue(trigger.homeKeyUp(nowMs = 12_000))
    }

    @Test fun `Google TV's home flashing behind the settings and each sub-menu is not a Home press`() {
        trigger.leftOnPurpose()
        assertEquals(HomeTrigger.Shown.WAIT, trigger.windowShown(googleHome, nowMs = 10_000))
        trigger.windowShown(sonySettings, nowMs = 10_200)
        assertFalse(trigger.homeStayed(nowMs = 10_000 + settle))
        // a sub-menu, minutes later
        assertEquals(HomeTrigger.Shown.WAIT, trigger.windowShown(googleHome, nowMs = 200_000))
        trigger.windowShown(sonySettings, nowMs = 200_300)
        assertFalse(trigger.homeStayed(nowMs = 200_000 + settle))
    }

    @Test fun `Google TV's home staying in front while away is a Home press`() {
        trigger.leftOnPurpose()
        assertEquals(HomeTrigger.Shown.WAIT, trigger.windowShown(googleHome, nowMs = 10_000))
        assertTrue(trigger.homeStayed(nowMs = 10_000 + settle))
        // and that ends the away: the next one opens at once
        assertEquals(HomeTrigger.Shown.OPEN, trigger.windowShown(googleHome, nowMs = 20_000))
    }

    @Test fun `the Home key works at once while away`() {
        trigger.leftOnPurpose()
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertEquals(HomeTrigger.Shown.OPEN, trigger.windowShown(googleHome, nowMs = 15_000))
    }

    @Test fun `dijo-tv back in front ends the away`() {
        trigger.leftOnPurpose()
        trigger.windowShown(dijo, nowMs = 10_000)
        assertEquals(HomeTrigger.Shown.OPEN, trigger.windowShown(googleHome, nowMs = 15_000))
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
