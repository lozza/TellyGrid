package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.data.listingsUnavailable
import io.github.lozza.tellygrid.data.opensDetailsAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GuideNavigationTest {
    private fun at(time: String) = Instant.parse("2026-12-29T$time:00Z")
    private fun show(id: String, from: String, to: String) =
        Programme(id = id, title = id, synopsis = "", startsAt = at(from), endsAt = at(to))

    private val news = show("news", "21:55", "22:40")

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
