package io.github.lozza.tellygrid.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

// Guide date and refresh rules, kept independent of Compose so they are testable.

/**
 * The date strip always starts on today, even when the listings held in memory
 * don't cover it. Starting on the first listed day instead hid TODAY once the
 * listings went out of date, leaving no way back to the current time.
 */
fun guideStripDates(today: LocalDate): List<LocalDate> = List(3) { today.plusDays(it.toLong()) }

/** True when a remembered guide position has completely passed and should jump back to now. */
fun isGuideWindowOver(windowStart: Instant, windowLength: Duration, now: Instant): Boolean =
    windowStart.plus(windowLength) <= now

private const val GUIDE_REFRESH_INTERVAL_MILLIS = 2 * 60 * 60 * 1000L
private const val GUIDE_RETRY_INTERVAL_MILLIS = 2 * 60 * 1000L

/**
 * Whether the listings should be fetched again. A launcher can stay running for
 * weeks, so loading only at startup outlives the two-day feed. Uses wall-clock
 * time so hours spent in standby count, and retries soon after a failure because
 * the network is often not back yet when the TV wakes.
 */
fun isGuideRefreshDue(lastAttemptMillis: Long?, lastAttemptSucceeded: Boolean, nowMillis: Long): Boolean {
    if (lastAttemptMillis == null) return true
    val elapsed = nowMillis - lastAttemptMillis
    // A negative gap means the TV corrected its clock after booting.
    return elapsed < 0 ||
        elapsed >= if (lastAttemptSucceeded) GUIDE_REFRESH_INTERVAL_MILLIS else GUIDE_RETRY_INTERVAL_MILLIS
}

/** The start of a local guide day, including the correct Europe/London DST offset. */
fun timelineStartForGuideDate(date: LocalDate, zone: ZoneId): Instant =
    date.atTime(LocalTime.MIDNIGHT).atZone(zone).toInstant()
