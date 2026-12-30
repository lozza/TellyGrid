package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.GuideCache
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.parseXmlTvTime
import io.github.lozza.tellygrid.data.withRecentSearch
import io.github.lozza.tellygrid.data.tidyTitle
import io.github.lozza.tellygrid.data.withoutBroadcastTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant

class GuideFeedTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `feed times are read with their time zone`() {
        assertEquals(Instant.parse("2026-12-30T17:50:00Z"), parseXmlTvTime("20261230175000 +0000"))
        assertEquals(Instant.parse("2026-07-01T16:50:09Z"), parseXmlTvTime("20260701175009 +0100"))
        assertEquals(Instant.parse("2026-07-01T21:20:00Z"), parseXmlTvTime("20260701175000-0330"))
    }

    @Test
    fun `technical tags are dropped from the end of a description`() {
        assertEquals("The news.", withoutBroadcastTags("The news. [S,AD] [HD]"))
        assertEquals("Film [1999]", withoutBroadcastTags("Film [1999]"))
        assertEquals("", withoutBroadcastTags("[S]"))
        assertEquals("Plain", withoutBroadcastTags("Plain"))
    }

    @Test
    fun `gaps between programmes read like a sentence`() {
        assertEquals("Programmes start at 7.00pm", tidyTitle("..programmes start at 7.00pm"))
        assertEquals("...And Justice for All", tidyTitle("...And Justice for All"))
    }

    @Test
    fun `broken feed times are left out`() {
        listOf("", "2026", "20261230175000", "20261330175000 +0000", "2026123017500x +0000", "20261230175000 +01").forEach {
            assertNull(it, parseXmlTvTime(it))
        }
    }

    @Test
    fun `saved listings come back exactly, but only for the feed they were made from`() {
        val feed = folder.newFile("guide.xml").apply { writeText("one") }
        val cache = GuideCache(folder.root.resolve("guide.bin"))
        val listings = mapOf(
            "BBC" to listOf(
                Programme("a", "Café", "Rôle", Instant.ofEpochSecond(10), Instant.ofEpochSecond(20), "https://x/y.jpg", "S1 E2", null),
                Programme("b", "Next", "", Instant.ofEpochSecond(20), Instant.ofEpochSecond(30)),
            ),
            "Empty" to emptyList(),
        )
        assertNull(cache.read(feed))
        cache.write(feed, listings)
        assertEquals(listings, cache.read(feed))
        feed.writeText("three")
        assertNull(cache.read(feed))
    }

    @Test
    fun `damaged saved listings are ignored`() {
        val feed = folder.newFile("guide.xml").apply { writeText("one") }
        val file = folder.newFile("guide.bin").apply { writeText("not listings") }
        assertNull(GuideCache(file).read(feed))
    }

    @Test
    fun `recent searches are newest first without repeats`() {
        assertEquals(listOf("news", "Doctor Who"), withRecentSearch(listOf("Doctor Who", "News"), " news "))
        assertEquals(8, withRecentSearch((1..8).map { "show $it" }, "new").size)
        assertEquals(listOf("a"), withRecentSearch(listOf("a"), "  "))
    }
}
