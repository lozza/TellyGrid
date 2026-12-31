package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.ChannelCatalog
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.freeviewNumber
import io.github.lozza.tellygrid.playback.TunedChannel
import io.github.lozza.tellygrid.playback.aerialName
import io.github.lozza.tellygrid.playback.matchAerialChannels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AerialChannelsTest {
    private val ours = ChannelCatalog.channels.map {
        GuideChannel(
            it.id, it.number, it.displayName, "", 0,
            playback = PlaybackTarget.ProviderHandoff(it.provider, it.id, it.channelUri, terrestrialLcn = it.terrestrialLcn), programmes = emptyList(),
        )
    }

    private fun match(vararg tuned: Pair<Int, String>) =
        matchAerialChannels(ours, tuned.map { (number, name) -> TunedChannel(number.toLong(), number, name) }).mapValues { it.value.number }

    @Test
    fun `channels are found wherever a retune puts them`() {
        // As on the Philips in London at the end of December 2026.
        val found = match(
            3 to "ITV1", 103 to "ITV1 HD", 101 to "BBC ONE Lon HD", 611 to "BBC ONE Lon", 102 to "BBC TWO HD", 612 to "BBC TWO", 107 to "BBC THREE HD",
            18 to "More 4", 38 to "5 +1", 70 to "QUEST+1", 74 to "U&DaveJaVu", 203 to "CBBC HD", 829 to "CBBC", 811 to "Great! TV", 795 to "Great! TV",
            821 to "TalkingPictures TV", 818 to "QUEST", 823 to "TLC", 99 to "TLC+1", 231 to "BBC NEWS", 8 to "London TV",
        )
        assertEquals(
            mapOf(
                "itv1" to 103, "bbc-one" to 101, "bbc-two" to 102, "bbc-three" to 107, "more4" to 18, "five-plus-1" to 38, "quest-plus-1" to 70,
                "u-dave-ja-vu" to 74, "cbbc" to 203, "great-tv" to 795, "talking-pictures" to 821, "quest" to 818, "tlc" to 823, "tlc-plus-1" to 99, "bbc-news" to 231,
            ),
            found,
        )
    }

    @Test
    fun `the HD version is used when the TV has both`() {
        val older = match(1 to "BBC ONE Lon", 101 to "BBC ONE Lon HD", 5 to "5", 105 to "5 HD", 9 to "BBC FOUR", 106 to "BBC FOUR HD", 6 to "ITV2")
        assertEquals(mapOf("bbc-one" to 101, "five" to 105, "bbc-four" to 106, "itv2" to 6), older)
        // Newer TVs have it on the ordinary number too, and some areas leave HD out of the name.
        assertEquals(1, match(1 to "BBC ONE HD", 101 to "BBC ONE HD", 611 to "BBC ONE")["bbc-one"])
        assertEquals(101, match(1 to "BBC ONE", 101 to "BBC ONE")["bbc-one"])
    }

    @Test
    fun `a name we don't know is matched by its number`() {
        assertEquals(3, match(3 to "STV")["itv1"])
        // But not when the TV has something else we know on that number.
        assertNull(match(34 to "Legend")["great-tv"])
        assertEquals(1, match(1 to "")["bbc-one"])
    }

    @Test
    fun `none of our aerial channels share a name`() {
        val names = ours.filter { it.freeviewNumber != null }.map { aerialName(it.name) }
        assertEquals(names.size, names.toSet().size)
    }
}
