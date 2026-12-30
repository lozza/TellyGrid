package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.appsToGet
import io.github.lozza.tellygrid.playback.InstalledTvApp
import io.github.lozza.tellygrid.playback.TvApps
import io.github.lozza.tellygrid.ui.isHomeStreamingApp
import io.github.lozza.tellygrid.ui.linkedProviderApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchingSetupTest {
    private val pluto = InstalledTvApp("tv.pluto.android", "Pluto TV")

    @Test
    fun `someone with only Pluto TV gets it on Home and isn't offered it again`() {
        val apps = TvApps(listOf(pluto), mapOf(ProviderId.PLUTO_TV to listOf(pluto)), loaded = true)
        val linked = linkedProviderApps(apps, emptyMap())
        assertEquals(mapOf(ProviderId.PLUTO_TV to pluto), linked)
        assertTrue(isHomeStreamingApp(pluto))
        val offered = appsToGet(linked.keys, setOf(pluto.packageName), setOf(pluto.label))
        assertFalse(offered.any { it.name == "Pluto TV" })
        assertTrue(offered.map { it.name }.containsAll(listOf("BBC iPlayer", "ITVX", "Channel 4", "5", "U", "NOW", "discovery+", "HBO Max", "Netflix")))
    }

    @Test
    fun `an app from the TV's maker isn't offered again under its other name`() {
        assertFalse(appsToGet(emptySet(), emptySet(), setOf("Netflix")).any { it.name == "Netflix" })
    }

    @Test
    fun `apps offered are ones TellyGrid knows how to open`() {
        val offered = appsToGet(emptySet(), emptySet(), emptySet())
        assertEquals(ProviderRegistry.all.map { it.id }.toSet(), offered.mapNotNull { it.provider }.toSet())
        offered.filter { it.provider != null }.forEach { app ->
            assertTrue(app.name, app.packageName in ProviderRegistry.all.first { it.id == app.provider }.packageCandidates)
        }
    }

    @Test
    fun `untested apps show if installed but aren't suggested`() {
        val plex = InstalledTvApp("com.plexapp.android", "Plex")
        assertTrue(isHomeStreamingApp(plex))
        assertFalse(appsToGet(emptySet(), emptySet(), emptySet()).any { it.packageName == plex.packageName })
    }
}
