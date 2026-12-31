package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.playback.hasNoName
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvAppNamesTest {
    @Test fun leavesOutSystemPartsWithoutAName() {
        assertTrue(hasNoName("org.droidtv.devicesetup", "org.droidtv.devicesetup"))
        assertTrue(hasNoName("org.droidtv.devicesetup.MainActivity", "org.droidtv.devicesetup"))
        assertTrue(hasNoName(" ", "org.droidtv.devicesetup"))
    }

    @Test fun keepsAppsWithAName() {
        assertFalse(hasNoName("BBC iPlayer", "uk.co.bbc.iplayer"))
        assertFalse(hasNoName("ITVX", "air.ITVMobilePlayer"))
    }
}
