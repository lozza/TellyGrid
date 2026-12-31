package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.GuideCategory
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.channelsForHome
import io.github.lozza.tellygrid.data.filmsOnNow
import io.github.lozza.tellygrid.data.laterTonight
import io.github.lozza.tellygrid.data.looksLikeAFilm
import io.github.lozza.tellygrid.data.onNow
import io.github.lozza.tellygrid.data.searchGuide
import io.github.lozza.tellygrid.data.tonightTitle
import io.github.lozza.tellygrid.data.withoutBroadcastTags
import io.github.lozza.tellygrid.playback.InstalledTvApp
import io.github.lozza.tellygrid.playback.TvApps
import io.github.lozza.tellygrid.ui.homeAppsFor
import io.github.lozza.tellygrid.ui.watchingApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class HomeRowsTest {
    private val zone = ZoneId.of("Europe/London")
    private fun at(time: String, day: Int = 31): Instant = Instant.parse("2026-12-%02dT%s:00Z".format(day, time))
    private fun show(title: String, from: Instant, to: Instant, about: String = "") = Programme("$title-$from", title, about, from, to)
    private fun channel(number: Int, vararg shows: Programme, category: GuideCategory = GuideCategory.ENTERTAINMENT) = GuideChannel(
        id = "c$number", number = number, name = "Channel $number", providerLabel = "Freeview", category = category, accentArgb = 0,
        playback = PlaybackTarget.Unavailable("test"), programmes = shows.toList(),
    )

    @Test
    fun `on now skips channels that are closed or selling things`() {
        val now = at("11:00")
        val channels = listOf(
            channel(1, show("Peter Rabbit", at("09:55"), at("11:20"))),
            channel(9, show("Programmes start at 7.00pm", at("05:30"), at("11:30"))),
            channel(20, show("Teleshopping", at("10:00"), at("12:00"))),
            channel(21, show("Lunch", at("12:00"), at("13:00"))),
        )
        assertEquals(listOf("Peter Rabbit"), onNow(channels, now).map { it.programme.title })
    }

    @Test
    fun `favourite channels come first on Home`() {
        assertEquals(listOf(4, 1, 2), channelsForHome(listOf(channel(2), channel(1), channel(4)), setOf("c4")).map { it.number })
    }

    @Test
    fun `tonight starts at seven, skips short bits and doesn't repeat a show`() {
        val late = show("Hootenanny", at("23:30"), Instant.parse("2027-01-01T01:30:00Z"))
        val channels = listOf(
            channel(1, show("The One Show", at("18:30"), at("19:30")), show("Weather", at("19:30"), at("19:35")), show("EastEnders", at("20:00"), at("20:30"))),
            channel(2, late), channel(3, show("Emmerdale", at("19:00"), at("20:00"))), channel(33, show("Emmerdale", at("20:00"), at("21:00"))),
        )
        assertEquals(listOf("Emmerdale", "EastEnders", "Hootenanny"), laterTonight(channels, at("11:00"), zone).map { it.programme.title })
        assertEquals("Tonight", tonightTitle(at("11:00"), zone))
        assertEquals("Later tonight", tonightTitle(at("20:00"), zone))
        assertNull(tonightTitle(at("02:00"), zone))
    }

    @Test
    fun `films are spotted by their year however the channel writes it`() {
        fun film(about: String, to: String = "12:45") = show("A", at("10:35"), at(to), about).looksLikeAFilm(GuideCategory.ENTERTAINMENT)
        assertTrue(film("A letter from Miss Kenton. [1993]"))
        assertTrue(film("Starring Daniel Radcliffe, 2004. Hogwarts is on high alert."))
        assertTrue(film("Comedy with Reg Varney. (1971)"))
        assertFalse(film("Quiz."))
        assertFalse(film("Highlights from (2004)", to = "11:05"))
        val news = channel(1, show("News", at("10:00"), at("12:00")))
        val films = channel(14, show("River of No Return", at("11:00"), at("12:50")), category = GuideCategory.MOVIES)
        assertEquals(listOf("River of No Return"), filmsOnNow(listOf(news, films), at("11:10")).map { it.programme.title })
    }

    @Test
    fun `search puts shows called that before channels called that`() {
        val channels = listOf(
            channel(1, show("Peter Rabbit", at("09:55"), at("11:20"))).copy(name = "BBC One"),
            channel(9, show("Programmes start at 7.00pm", at("05:30"), at("11:30"))).copy(name = "BBC Four"),
            channel(231, show("BBC News", at("10:00"), at("12:00"))).copy(name = "News"),
        )
        assertEquals(listOf("BBC News", "Peter Rabbit"), searchGuide(channels, "bbc", at("11:00")).single().results.map { it.programme.title })
    }

    @Test
    fun `stray spaces before apostrophes go`() {
        assertEquals("Stoke, and they're ready", withoutBroadcastTags("Stoke, and they 're ready [S] [HD]"))
        assertEquals("Ready for 'Allo 'Allo", withoutBroadcastTags("Ready for 'Allo 'Allo"))
    }

    @Test
    fun `apps that came with the TV are listed but don't fill up Home`() {
        val rakuten = InstalledTvApp("tv.wuaki.apptv", "Rakuten TV")
        val fishing = InstalledTvApp("org.droidtv.nettvapp5512", "Fishing TV")
        val apps = listOf(rakuten, fishing, InstalledTvApp("com.example.clock", "Clock"))
        assertEquals(listOf(fishing, rakuten), watchingApps(TvApps(apps, emptyMap(), loaded = true), emptyMap()))
        assertEquals(listOf(rakuten), homeAppsFor(apps, emptyList()))
    }
}
