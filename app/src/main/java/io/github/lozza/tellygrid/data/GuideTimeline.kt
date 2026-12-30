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
fun guideStripDates(today: LocalDate, channels: List<GuideChannel>, zone: ZoneId): List<LocalDate> {
    val dayAfterTomorrow = today.plusDays(2)
    // The feed usually covers two days, and its last programmes run on past midnight.
    // Only offer the third day when its evening, where the day opens, has something on.
    val evening = timelineStartForGuideDate(dayAfterTomorrow, zone)
    val hasThirdDay = channels.any { channel -> channel.programmes.any { it.isListed && it.startsAt >= evening } }
    return listOfNotNull(today, today.plusDays(1), dayAfterTomorrow.takeIf { hasThirdDay })
}

/** True when a remembered guide position has completely passed and should jump back to now. */
fun isGuideWindowOver(windowStart: Instant, windowLength: Duration, now: Instant): Boolean =
    windowStart.plus(windowLength) <= now

private val EVENING: LocalTime = LocalTime.of(19, 0)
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

/** Where pressing Right on the last tile on screen goes: the new window start and the selected programme. */
data class GuideStep(val windowStart: Instant, val programme: Programme?)

/**
 * Moves on to the programme after [current], scrolling at least half an hour and far enough
 * to show the next programme's first half hour. The selection never goes back in time.
 */
fun stepLater(
    programmes: List<Programme>,
    current: Programme?,
    windowStart: Instant,
    windowLength: Duration,
): GuideStep {
    val halfHour = Duration.ofMinutes(30)
    val soonest = windowStart.plus(halfHour)
    val next = current?.let { from -> programmes.filter { it.startsAt >= from.endsAt }.minByOrNull { it.startsAt } }
        // Nothing listed after this: keep it selected for as long as it is on screen.
        ?: return GuideStep(soonest, current?.takeIf { it.endsAt > soonest })
    val nextHalfHour = Instant.ofEpochSecond(Math.floorDiv(next.startsAt.epochSecond, 1800L) * 1800L)
    return GuideStep(maxOf(soonest, nextHalfHour.plus(halfHour).minus(windowLength)), next)
}

/** Where a day opens in the Guide: 7pm, when most people watch, in local time. */
fun timelineStartForGuideDate(date: LocalDate, zone: ZoneId): Instant =
    date.atTime(EVENING).atZone(zone).toInstant()
