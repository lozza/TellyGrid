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

/** Where a Left or Right press goes: the window's start and the selected programme. */
data class GuideStep(val windowStart: Instant, val programme: Programme?)

private val HALF_HOUR: Duration = Duration.ofMinutes(30)

/** The half hour [time] falls in. Every UK time zone offset is a whole hour, so UTC will do. */
fun halfHourOf(time: Instant): Instant = Instant.ofEpochSecond(Math.floorDiv(time.epochSecond, 1800L) * 1800L)

/**
 * Right: the programme after [current]. The window only moves when that one would be squeezed
 * against the right-hand edge, and then it goes to the left, with what follows in view.
 * Null at the end of the listings, so there is no scrolling off into nothing.
 */
fun stepLater(programmes: List<Programme>, current: Programme?, windowStart: Instant, windowLength: Duration): GuideStep? {
    val from = current?.endsAt ?: windowStart
    val next = programmes.firstOrNull { it.startsAt >= from } ?: return null
    val windowEnd = windowStart.plus(windowLength)
    val readable = next.endsAt <= windowEnd && next.startsAt < windowEnd || next.startsAt.plus(HALF_HOUR) <= windowEnd
    return GuideStep(if (readable) windowStart else maxOf(windowStart, halfHourOf(next.startsAt)), next)
}

/**
 * Left: the programme before [current], going back no further than [earliest] (now). Null when
 * there is nothing earlier, which is when Left moves on to the channel's name.
 */
fun stepEarlier(programmes: List<Programme>, current: Programme?, windowStart: Instant, earliest: Instant): GuideStep? {
    val before = current?.startsAt ?: windowStart
    val previous = programmes.lastOrNull { it.startsAt < before && it.endsAt > earliest }
        // Nothing before it, but it began off screen: bring its start into view.
        ?: return current?.takeIf { it.startsAt < windowStart && windowStart > earliest }
            ?.let { GuideStep(maxOf(earliest, halfHourOf(it.startsAt)), it) }
    return GuideStep(if (previous.startsAt >= windowStart) windowStart else minOf(windowStart, maxOf(earliest, halfHourOf(previous.startsAt))), previous)
}

/** What to select on another channel when moving up or down: whatever is on at [at], or the nearest. */
fun programmeNear(programmes: List<Programme>, at: Instant, windowStart: Instant, windowLength: Duration): Programme? {
    val windowEnd = windowStart.plus(windowLength)
    val visible = programmes.filter { it.endsAt > windowStart && it.startsAt < windowEnd }
    return visible.firstOrNull { it.startsAt <= at && at < it.endsAt }
        ?: visible.minByOrNull { Duration.between(at, it.startsAt).abs() }
}

/** The channel for a number typed on the remote, or the next one up if there isn't one. */
fun channelIndexForNumber(channels: List<GuideChannel>, number: Int): Int? {
    channels.indexOfFirst { it.number == number }.takeIf { it >= 0 }?.let { return it }
    return channels.withIndex().filter { it.value.number > number }.minByOrNull { it.value.number }?.index
        ?: channels.lastIndex.takeIf { it >= 0 }
}

/**
 * Whether this TV can open the channel: through the aerial, if [tunedNumbers] has it, or in an app.
 * Published channels come from an installed app, so they always can.
 */
fun GuideChannel.canWatch(installedProviders: Set<ProviderId>, tunedNumbers: Set<Int>): Boolean = when (val target = playback) {
    is PlaybackTarget.ProviderHandoff -> target.terrestrialLcn in tunedNumbers || target.provider.id in installedProviders
    is PlaybackTarget.PublishedChannel -> true
    is PlaybackTarget.Unavailable -> false
}

/** Where a day opens in the Guide: 7pm, when most people watch, in local time. */
fun timelineStartForGuideDate(date: LocalDate, zone: ZoneId): Instant =
    date.atTime(EVENING).atZone(zone).toInstant()
