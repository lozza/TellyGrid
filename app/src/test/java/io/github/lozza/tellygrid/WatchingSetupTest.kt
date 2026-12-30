package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.freeAppsToGet
import io.github.lozza.tellygrid.playback.InstalledTvApp
import io.github.lozza.tellygrid.playback.TvApps
import io.github.lozza.tellygrid.ui.isHomeStreamingApp
import io.github.lozza.tellygrid.ui.linkedProviderApps
import org.junit.Assert.assertEquals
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
        val offered = freeAppsToGet(linked.keys, setOf(pluto.packageName)).map { it.provider }
        assertEquals(listOf(ProviderId.BBC_IPLAYER, ProviderId.ITVX, ProviderId.CHANNEL_4, ProviderId.FIVE), offered)
    }

    @Test
    fun `free apps offered are ones TellyGrid knows how to open`() {
        freeAppsToGet(emptySet(), emptySet()).forEach { app ->
            assertTrue(app.name, app.packageName in ProviderRegistry.all.first { it.id == app.provider }.packageCandidates)
        }
    }
}
