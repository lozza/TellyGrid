package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.AerialEvent
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.listingsUnavailable
import io.github.lozza.tellygrid.data.schedule
import io.github.lozza.tellygrid.data.withAerialListings
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.withGapsFilled
import io.github.lozza.tellygrid.data.withNowAndNext
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class AerialListingsTest {
    private val start = Instant.parse("2026-12-31T12:00:00Z")
    private fun event(from: Long, to: Long, title: String) = AerialEvent(1, title, start.plusSeconds(from * 60), start.plusSeconds(to * 60))

    @Test
    fun `the schedule comes out in order without repeats or overlaps`() {
        val made = schedule("blaze", listOf(event(60, 120, "New: Second"), event(0, 75, "First"), event(0, 60, "First"), event(120, 120, "Nothing"), event(130, 140, " "))) { "About it. [S,AD]" }
        assertEquals(listOf("First", "Second"), made.map { it.title })
        assertEquals(listOf(start.plusSeconds(3600), start.plusSeconds(7200)), made.map { it.endsAt })
        assertEquals("About it.", made.first().synopsis)
    }

    @Test
    fun `now and next only fill gaps in the week`() {
        val week = listOf(event(60, 120, "Later"))
        val joined = withNowAndNext(week, listOf(event(0, 60, "Now"), event(55, 118, "Later, a bit early")))
        assertEquals(listOf("Now", "Later"), schedule("rewind", joined).map { it.title })
    }

    @Test
    fun `a channel with only now and next still has something at every time`() {
        val day = schedule("tptv", listOf(event(60, 120, "Next"))).withGapsFilled("tptv", start.plusSeconds(600))
        assertEquals(listOf(false, true, false), day.map { it.isListed })
        assertEquals(listOf(start, start.plusSeconds(3600), start.plusSeconds(7200)), day.map { it.startsAt })
        assertEquals(3, day.map { it.id }.distinct().size)
    }

    @Test
    fun `only channels without listings are filled in`() {
        val own = schedule("one", listOf(event(0, 60, "Its own")))
        fun channel(id: String, programmes: List<io.github.lozza.tellygrid.data.Programme>) =
            GuideChannel(id, 1, id, "", 0, playback = PlaybackTarget.Unavailable(""), programmes = programmes)
        val channels = listOf(channel("one", own), channel("two", listOf(listingsUnavailable("two", "", start))), channel("three", emptyList()))
        val filled = channels.withAerialListings(listOf("one", "two").associateWith { schedule(it, listOf(event(0, 60, "From the aerial"))) })
        assertEquals(listOf("Its own", "From the aerial", null), filled.map { it.programmes.firstOrNull()?.title })
    }
}
