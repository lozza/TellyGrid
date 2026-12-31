package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.ChannelCatalog
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.TvRegion
import io.github.lozza.tellygrid.data.channelIndexForNumber
import io.github.lozza.tellygrid.data.freeviewNumber
import io.github.lozza.tellygrid.data.tunerChannelsFrom
import io.github.lozza.tellygrid.ui.HomeFocus
import io.github.lozza.tellygrid.ui.noSignalDelayMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvRegionTest {
    private val channels = ChannelCatalog.channels.map {
        GuideChannel(
            id = it.id,
            number = it.number,
            name = it.displayName,
            providerLabel = it.providerLabel,
            accentArgb = it.accentArgb,
            playback = PlaybackTarget.ProviderHandoff(it.provider, it.id, it.channelUri, terrestrialLcn = it.terrestrialLcn),
            programmes = emptyList(),
        )
    }

    private fun List<GuideChannel>.named(id: String) = first { it.id == id }

    @Test
    fun `Freeview numbers are unique in every region`() {
        TvRegion.entries.forEach { region ->
            val numbers = region.applyTo(channels).mapNotNull { it.freeviewNumber }
            assertEquals(region.label, numbers.size, numbers.toSet().size)
        }
    }

    @Test
    fun `nothing else is on a number Freeview uses`() {
        assertEquals(channels.size, channels.map { it.number }.toSet().size)
        assertTrue(channels.filter { it.freeviewNumber == null }.none { it.number in 1..299 })
    }

    @Test
    fun `the paid channels come straight after Freeview, then Pluto TV`() {
        val order = TvRegion.ENGLAND_NI.applyTo(channels)
        val lastFreeview = order.indexOfLast { it.freeviewNumber != null }
        assertTrue(order.take(lastFreeview).all { it.freeviewNumber != null })
        assertEquals("sky-one", order[lastFreeview + 1].id)
        assertTrue(order.last().id.startsWith("pluto-"))
    }

    @Test
    fun `an HD number finds its channel`() {
        fun typed(number: Int, region: TvRegion = TvRegion.ENGLAND_NI) = region.applyTo(channels).let { it[channelIndexForNumber(it, number)!!].id }
        assertEquals(
            listOf("bbc-one", "bbc-two", "itv1", "channel-4", "five", "bbc-four", "bbc-three", "cbbc", "cbeebies"),
            listOf(101, 102, 103, 104, 105, 106, 107, 203, 204).map { typed(it) },
        )
        assertEquals("channel-4", typed(110, TvRegion.WALES))
        assertEquals("bbc-four", typed(108, TvRegion.SCOTLAND))
        assertEquals("sky-one", typed(301))
    }

    @Test
    fun `5Drama and 5ACTION use their numbers since October 2026`() {
        assertEquals(33, channels.named("5select").freeviewNumber)
        assertEquals("5Drama", channels.named("5select").name)
        assertEquals(46, channels.named("5action").freeviewNumber)
    }

    @Test
    fun `Wales and Scotland move the channels their own services replace`() {
        val wales = TvRegion.WALES.applyTo(channels)
        assertEquals(7, wales.named("channel-4").freeviewNumber)
        assertEquals(7, wales.named("channel-4").number)
        assertTrue(wales.none { it.freeviewNumber == 4 })
        val scotland = TvRegion.SCOTLAND.applyTo(channels)
        assertEquals(24, scotland.named("bbc-four").freeviewNumber)
        assertTrue(scotland.none { it.freeviewNumber == 9 })
        assertEquals(4, scotland.named("channel-4").freeviewNumber)
    }

    @Test
    fun `channel up and down step through Freeview and wrap round`() {
        val four = channels.named("channel-4")
        assertEquals("five", tunerChannelsFrom(channels, four, 1).first().id)
        assertEquals("itv1", tunerChannelsFrom(channels, four, -1).first().id)
        assertEquals("gb-news", tunerChannelsFrom(channels, channels.named("bbc-one"), -1).first().id)
        assertTrue(tunerChannelsFrom(channels, four, 1).all { it.freeviewNumber != null })
    }

    @Test
    fun `no signal is only shown when the tuner reports a lasting problem`() {
        assertNull(noSignalDelayMillis(null))
        assertNull(noSignalDelayMillis(android.media.tv.TvInputManager.VIDEO_UNAVAILABLE_REASON_AUDIO_ONLY))
        assertEquals(15_000L, noSignalDelayMillis(android.media.tv.TvInputManager.VIDEO_UNAVAILABLE_REASON_WEAK_SIGNAL))
        assertEquals(15_000L, noSignalDelayMillis(android.media.tv.TvInputManager.VIDEO_UNAVAILABLE_REASON_TUNING))
    }

    @Test
    fun `Home ignores passing focus until the old spot is highlighted again`() {
        val focus = HomeFocus().apply { focused("ON NOW:3"); beginRestore() }
        focus.focused(HomeFocus.FIRST)
        assertEquals("ON NOW:3", focus.key)
        focus.focused("ON NOW:3")
        assertFalse(focus.restoring)
        focus.focused("banner")
        assertEquals("banner", focus.key)
    }
}
