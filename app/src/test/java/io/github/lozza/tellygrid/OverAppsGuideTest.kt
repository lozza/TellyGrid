package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.playback.OverAppsGuide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OverAppsGuideTest {
    @Test
    fun `what's playing is only known while the app it was opened in is up`() {
        OverAppsGuide.opened("sky-atlantic")
        assertNull(OverAppsGuide.playingId())
        OverAppsGuide.appOnScreen("com.nowtv")
        assertEquals("sky-atlantic", OverAppsGuide.playingId())
        OverAppsGuide.appOnScreen("com.netflix.ninja")
        assertNull(OverAppsGuide.playingId())
        OverAppsGuide.appOnScreen("com.nowtv")
        assertEquals("sky-atlantic", OverAppsGuide.playingId())
    }
}
