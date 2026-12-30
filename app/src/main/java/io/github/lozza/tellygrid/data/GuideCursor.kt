package io.github.lozza.tellygrid.data

import java.time.Duration
import java.time.Instant

/** What is highlighted in the Guide, and the time its left-hand edge starts at. */
data class GuideCursor(
    val windowStart: Instant,
    val channelId: String? = null,
    /** Null on a channel with nothing listed for these hours. */
    val programmeId: String? = null,
    /** The highlight is on the channel's name, not on a programme. */
    val onChannelName: Boolean = false,
    /** The time Up and Down aim for, so moving through channels doesn't drift earlier or later. */
    val aim: Instant = windowStart,
)

/**
 * Where each press on the remote goes in the Guide. Kept apart from the screen so it can be
 * tested. The Guide never shows time that has gone: [now]'s half hour is as far left as it goes.
 */
class GuideMoves(
    private val channels: List<GuideChannel>,
    private val now: Instant,
    private val windowLength: Duration,
) {
    val earliest: Instant = halfHourOf(now)

    fun channelIndex(cursor: GuideCursor): Int =
        channels.indexOfFirst { it.id == cursor.channelId }.takeIf { it >= 0 } ?: 0

    fun channel(cursor: GuideCursor): GuideChannel? = channels.getOrNull(channelIndex(cursor))

    fun programme(cursor: GuideCursor): Programme? =
        channel(cursor)?.programmes?.firstOrNull { it.id == cursor.programmeId && it.isIn(cursor.windowStart) }

    /**
     * Makes the cursor match what is there now: after a refresh, a filter, or time moving on, the
     * channel or programme it was on may have gone.
     */
    fun settle(cursor: GuideCursor): GuideCursor {
        val start = maxOf(cursor.windowStart, earliest)
        val channel = channel(cursor) ?: return cursor.copy(windowStart = start)
        val current = channel.programmes.firstOrNull { it.id == cursor.programmeId && it.isIn(start) }
        if (current != null && start == cursor.windowStart && channel.id == cursor.channelId) return cursor
        val aim = if (cursor.aim.isBefore(start) || now.isBefore(start.plus(windowLength)) && !now.isBefore(start)) maxOf(now, start) else cursor.aim
        val programme = current ?: programmeNear(channel.programmes, aim, start, windowLength)
        return GuideCursor(start, channel.id, programme?.id, cursor.onChannelName, aim)
    }

    fun later(cursor: GuideCursor): GuideCursor {
        if (cursor.onChannelName) return cursor.copy(onChannelName = false)
        val channel = channel(cursor) ?: return cursor
        val step = stepLater(channel.programmes, programme(cursor), cursor.windowStart, windowLength) ?: return cursor
        return on(channel, step.programme, step.windowStart)
    }

    fun earlier(cursor: GuideCursor): GuideCursor {
        if (cursor.onChannelName) return cursor
        val channel = channel(cursor) ?: return cursor
        val step = stepEarlier(channel.programmes, programme(cursor), cursor.windowStart, earliest)
            ?: return cursor.copy(onChannelName = true)
        return on(channel, step.programme, step.windowStart)
    }

    /** Null when there is no channel that way, so the highlight can leave the grid. */
    fun vertical(cursor: GuideCursor, by: Int): GuideCursor? {
        val from = channelIndex(cursor)
        val target = (from + by).coerceIn(0, channels.lastIndex.coerceAtLeast(0))
        return if (target == from) null else toChannel(cursor, target)
    }

    fun toChannel(cursor: GuideCursor, index: Int): GuideCursor {
        val channel = channels.getOrNull(index) ?: return cursor
        val programme = programmeNear(channel.programmes, cursor.aim, cursor.windowStart, windowLength)
        return cursor.copy(channelId = channel.id, programmeId = programme?.id)
    }

    /** Opens the Guide at [start], or as near as the listings go, on the same channel. */
    fun toTime(cursor: GuideCursor, start: Instant): GuideCursor {
        val latest = channels.maxOfOrNull { channel -> channel.programmes.lastOrNull { it.isListed }?.startsAt ?: earliest } ?: earliest
        val opensAt = maxOf(earliest, minOf(halfHourOf(start), halfHourOf(latest)))
        // A little way in, so it doesn't pick something that is just about to finish.
        val aim = maxOf(now, opensAt.plusSeconds(15 * 60))
        val channel = channel(cursor) ?: return cursor.copy(windowStart = opensAt)
        return GuideCursor(opensAt, channel.id, programmeNear(channel.programmes, aim, opensAt, windowLength)?.id, aim = aim)
    }

    private fun on(channel: GuideChannel, programme: Programme?, windowStart: Instant): GuideCursor {
        val aim = when {
            programme == null -> windowStart
            programme.isOnAt(now) -> now
            else -> {
                val from = maxOf(programme.startsAt, windowStart)
                val to = minOf(programme.endsAt, windowStart.plus(windowLength))
                from.plus(Duration.between(from, to).dividedBy(2))
            }
        }
        return GuideCursor(windowStart, channel.id, programme?.id, aim = aim)
    }

    private fun Programme.isIn(windowStart: Instant): Boolean =
        endsAt > windowStart && startsAt < windowStart.plus(windowLength)
}
