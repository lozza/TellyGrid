package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.GuideStep
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.data.listingsUnavailable
import io.github.lozza.tellygrid.data.opensDetailsAt
import io.github.lozza.tellygrid.data.stepLater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class GuideNavigationTest {
    private val window = Duration.ofHours(2)

    private fun at(time: String) = Instant.parse("2026-12-29T$time:00Z")
    private fun show(id: String, from: String, to: String) =
        Programme(id = id, title = id, synopsis = "", startsAt = at(from), endsAt = at(to))

    private val early = show("early", "20:00", "21:00")
    private val ghosts = show("ghosts", "21:00", "21:55")
    private val news = show("news", "21:55", "22:40")
    private val film = show("film", "22:40", "23:59")
    private val evening = listOf(early, ghosts, news, film)

    @Test
    fun `right from the last tile selects the next programme and never an earlier one`() {
        assertEquals(GuideStep(at("20:30"), news), stepLater(evening, ghosts, at("20:00"), window))
        assertEquals(GuideStep(at("21:00"), film), stepLater(evening, news, at("20:30"), window))
    }

    @Test
    fun `right skips past a programme longer than the window`() {
        val long = show("long", "10:00", "15:10")
        val next = show("next", "15:10", "16:00")
        // The next programme's first half hour is the last one on screen.
        assertEquals(GuideStep(at("13:30"), next), stepLater(listOf(long, next), long, at("10:00"), window))
    }

    @Test
    fun `right at the end of the listings keeps the last programme while it is on screen`() {
        assertEquals(GuideStep(at("22:30"), film), stepLater(evening, film, at("22:00"), window))
        assertEquals(GuideStep(at("23:59").plusSeconds(60), null), stepLater(evening, film, at("23:30"), window))
    }

    @Test
    fun `only a later programme without its own link opens its details first`() {
        assertTrue(news.opensDetailsAt(at("21:30")))
        assertFalse(news.opensDetailsAt(at("21:55")))
        assertFalse(news.copy(contentUri = "https://example.com/episode").opensDetailsAt(at("21:30")))
    }

    @Test
    fun `a programme is on from its start until just before its end`() {
        assertFalse(news.isOnAt(at("21:54")))
        assertTrue(news.isOnAt(at("21:55")))
        assertFalse(news.isOnAt(at("22:40")))
    }

    @Test
    fun `a channel without listings can be opened but is not shown as a programme`() {
        val placeholder = listingsUnavailable("bbc-one", "BBC iPlayer", at("21:00"))
        assertFalse(placeholder.isListed)
        assertFalse(placeholder.opensDetailsAt(at("21:00")))
        assertTrue(news.isListed)
    }
}
