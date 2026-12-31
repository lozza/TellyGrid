package io.github.lozza.tellygrid

import io.github.lozza.tellygrid.data.guideStripDates
import io.github.lozza.tellygrid.data.isGuideRefreshDue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class GuideRefreshTest {
    private val minute = 60_000L
    private val loadedAt = Instant.parse("2026-12-26T09:00:00Z").toEpochMilli()

    @Test
    fun `date strip starts on today however old the listings are`() {
        val today = LocalDate.parse("2026-12-28")
        assertEquals(listOf(today, today.plusDays(1)), guideStripDates(today, emptyList(), ZoneId.of("Europe/London")))
    }

    @Test
    fun `listings are fetched at startup and again once two hours old`() {
        assertTrue(isGuideRefreshDue(null, false, loadedAt))
        assertFalse(isGuideRefreshDue(loadedAt, true, loadedAt + 119 * minute))
        assertTrue(isGuideRefreshDue(loadedAt, true, loadedAt + 120 * minute))
        // Left running for two days, as a TV launcher is.
        assertTrue(isGuideRefreshDue(loadedAt, true, loadedAt + 48 * 60 * minute))
    }

    @Test
    fun `a failed fetch is retried after two minutes`() {
        assertFalse(isGuideRefreshDue(loadedAt, false, loadedAt + minute))
        assertTrue(isGuideRefreshDue(loadedAt, false, loadedAt + 2 * minute))
    }

    @Test
    fun `listings are fetched again when the clock is corrected backwards`() {
        assertTrue(isGuideRefreshDue(loadedAt, true, loadedAt - minute))
    }
}
