package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideCursor
import io.github.lozza.tellygrid.data.GuideMoves
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.canWatch
import io.github.lozza.tellygrid.data.channelIndexForNumber
import io.github.lozza.tellygrid.data.ProgrammeAction
import io.github.lozza.tellygrid.data.programmeActions
import io.github.lozza.tellygrid.ui.topRowFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class GuideCursorTest {
    private fun at(time: String) = Instant.parse("2026-12-29T$time:00Z")
    private fun show(id: String, from: String, to: String) =
        Programme(id = id, title = id, synopsis = "", startsAt = at(from), endsAt = at(to))
    private fun channel(id: String, number: Int, vararg shows: Programme) =
        GuideChannel(id, number, id, "", 0, playback = PlaybackTarget.Unavailable(""), programmes = shows.toList())

    private val one = channel(
        "one", 1,
        show("early", "19:40", "21:00"), show("ghosts", "21:00", "21:55"), show("news", "21:55", "22:40"), show("film", "22:40", "23:59"),
    )
    private val two = channel("two", 2, show("long", "18:00", "22:30"), show("late", "22:30", "23:30"))
    private val empty = channel("empty", 5)
    private val moves = GuideMoves(listOf(one, two, empty), now = at("20:10"), windowLength = Duration.ofHours(2))
    private val start = moves.settle(GuideCursor(at("20:00")))

    @Test
    fun `opens on what is on now`() {
        assertEquals("one" to "early", start.channelId to start.programmeId)
        assertEquals(at("20:00"), start.windowStart)
    }

    @Test
    fun `right keeps the page still until the next programme would be squeezed`() {
        val ghosts = moves.later(start)
        assertEquals("ghosts" to at("20:00"), ghosts.programmeId to ghosts.windowStart)
        // Only five minutes of the news are on screen, so it moves to the left with room after it.
        val news = moves.later(ghosts)
        assertEquals("news" to at("21:30"), news.programmeId to news.windowStart)
        val film = moves.later(news)
        assertEquals("film" to at("21:30"), film.programmeId to film.windowStart)
    }

    @Test
    fun `right stops at the end of the listings`() {
        val film = moves.later(moves.later(moves.later(start)))
        assertEquals(film, moves.later(film))
    }

    @Test
    fun `left goes back the same way, stops at now and then reaches the channel name`() {
        val film = moves.later(moves.later(moves.later(start)))
        val back = generateSequence(film) { moves.earlier(it) }.take(4).toList()
        assertEquals(listOf("film", "news", "ghosts", "early"), back.map { it.programmeId })
        assertEquals(at("20:00"), back.last().windowStart)
        val name = moves.earlier(back.last())
        assertTrue(name.onChannelName)
        assertEquals(name, moves.earlier(name))
        assertFalse(moves.later(name).onChannelName)
    }

    @Test
    fun `down and up keep to the same time`() {
        val ghosts = moves.later(start)
        val long = moves.vertical(ghosts, 1)!!
        assertEquals("long", long.programmeId)
        assertEquals("ghosts", moves.vertical(long, -1)!!.programmeId)
    }

    @Test
    fun `an empty channel can be passed and the edges are the end`() {
        val nothing = moves.vertical(moves.vertical(start, 1)!!, 1)!!
        assertEquals("empty" to null, nothing.channelId to nothing.programmeId)
        assertNull(moves.vertical(nothing, 1))
        assertNull(moves.vertical(start, -1))
        assertEquals("early", moves.vertical(nothing, -7)!!.programmeId)
    }

    @Test
    fun `the page moves on with the clock`() {
        val later = GuideMoves(listOf(one, two), now = at("21:05"), windowLength = Duration.ofHours(2))
        val settled = later.settle(start)
        assertEquals("ghosts" to at("21:00"), settled.programmeId to settled.windowStart)
    }

    @Test
    fun `a channel that has gone falls back to the first`() {
        val settled = moves.settle(GuideCursor(at("20:00"), "gone", "nothing"))
        assertEquals("one" to "early", settled.channelId to settled.programmeId)
    }

    @Test
    fun `jumping in time never goes before now or past the listings`() {
        assertEquals(at("20:00"), moves.toTime(start, at("09:00")).windowStart)
        assertEquals("news", moves.toTime(start, at("22:00")).programmeId)
        assertEquals(at("22:30"), moves.toTime(start, at("23:59").plusSeconds(90_000)).windowStart)
    }

    @Test
    fun `a typed number finds its channel or the next one up`() {
        val channels = listOf(one, two, empty)
        assertEquals(1, channelIndexForNumber(channels, 2))
        assertEquals(2, channelIndexForNumber(channels, 3))
        assertEquals(2, channelIndexForNumber(channels, 900))
        assertNull(channelIndexForNumber(emptyList(), 1))
    }

    @Test
    fun `only channels this TV can open are watchable`() {
        val iplayer = one.copy(playback = PlaybackTarget.ProviderHandoff(ProviderRegistry.bbc, "one"))
        assertFalse(iplayer.canWatch(emptySet(), emptySet()))
        assertTrue(iplayer.canWatch(setOf(ProviderId.BBC_IPLAYER), emptySet()))
        val aerial = iplayer.copy(playback = PlaybackTarget.ProviderHandoff(ProviderRegistry.bbc, "one", terrestrialLcn = 1))
        assertTrue(aerial.canWatch(emptySet(), setOf(aerial.id)))
        assertFalse(aerial.canWatch(emptySet(), setOf("another")))
    }

    @Test
    fun `the guide scrolls just enough to keep a channel in view past the highlight`() {
        // Four channels on screen out of ten, as over live TV.
        assertEquals(0, topRowFor(selected = 0, firstRow = 0, rows = 4, channels = 10))
        assertEquals(0, topRowFor(selected = 2, firstRow = 0, rows = 4, channels = 10))
        assertEquals(1, topRowFor(selected = 3, firstRow = 0, rows = 4, channels = 10))
        assertEquals(4, topRowFor(selected = 5, firstRow = 5, rows = 4, channels = 10))
        assertEquals(6, topRowFor(selected = 9, firstRow = 5, rows = 4, channels = 10))
        assertEquals(0, topRowFor(selected = 1, firstRow = 0, rows = 4, channels = 2))
    }

    @Test
    fun `coloured buttons only offer what works for that programme`() {
        val now = at("21:10")
        assertEquals(
            listOf(ProgrammeAction.ADD_TO_WATCHLIST, ProgrammeAction.MORE),
            programmeActions(show("ghosts", "21:00", "21:55"), now, onWatchlist = false, hasReminder = false),
        )
        assertEquals(
            listOf(ProgrammeAction.REMOVE_FROM_WATCHLIST, ProgrammeAction.REMIND, ProgrammeAction.MORE),
            programmeActions(show("news", "21:55", "22:40"), now, onWatchlist = true, hasReminder = false),
        )
        assertEquals(emptyList<ProgrammeAction>(), programmeActions(null, now, onWatchlist = false, hasReminder = false))
    }
}
