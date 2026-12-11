package app.dijo.tv.system.homecapture

import app.dijo.tv.system.homecapture.HomeCaptureLog.Outcome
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

    @Test fun `the Home key opens dijo-tv`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
    }

    @Test fun `Google TV's home window opens dijo-tv`() {
        assertEquals(Outcome.OPENED, trigger.windowShown(googleHome, nowMs = 10_000))
    }

    @Test fun `other apps' windows are left alone`() {
        assertEquals(Outcome.OTHER, trigger.windowShown("com.netflix.ninja", nowMs = 10_000))
        assertEquals(Outcome.OTHER, trigger.windowShown(null, nowMs = 10_000))
    }

    @Test fun `the home window right after the Home key is the same press`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertEquals(Outcome.SAME_PRESS, trigger.windowShown(googleHome, nowMs = 10_300))
    }

    @Test fun `a later press opens dijo-tv again`() {
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertTrue(trigger.homeKeyUp(nowMs = 12_000))
    }

    @Test fun `Google TV's home behind the settings, before or after them, and behind sub-menus is ignored`() {
        trigger.leftOnPurpose()
        assertEquals(Outcome.IGNORED_AWAY, trigger.windowShown(googleHome, nowMs = 10_000))
        trigger.windowShown(sonySettings, nowMs = 10_200)
        assertEquals(Outcome.IGNORED_AWAY, trigger.windowShown(googleHome, nowMs = 10_400))
        assertEquals(Outcome.IGNORED_AWAY, trigger.windowShown(googleHome, nowMs = 200_000))
    }

    @Test fun `the Home key works at once while away, and ends it`() {
        trigger.leftOnPurpose()
        assertTrue(trigger.homeKeyUp(nowMs = 10_000))
        assertEquals(Outcome.OPENED, trigger.windowShown(googleHome, nowMs = 15_000))
    }

    @Test fun `dijo-tv back in front ends the away`() {
        trigger.leftOnPurpose()
        trigger.windowShown(dijo, nowMs = 10_000)
        assertEquals(Outcome.OPENED, trigger.windowShown(googleHome, nowMs = 15_000))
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
