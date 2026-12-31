package io.github.lozza.tellygrid.data

import android.content.Context
import android.net.Uri
import java.time.Duration
import java.time.Instant

/** One line from the TV's own listings. */
internal data class AerialEvent(val channel: Long, val title: String, val startsAt: Instant, val endsAt: Instant, val about: String = "")

/** Some channels are only in the now and next lists, so those fill any gaps in the week's. */
internal fun withNowAndNext(week: List<AerialEvent>, nowAndNext: List<AerialEvent>): List<AerialEvent> =
    week + nowAndNext.filter { extra -> week.none { it.startsAt < extra.endsAt && it.endsAt > extra.startsAt } }

/**
 * The listings a TV picks up through its aerial. Philips keeps about a week of them where other apps
 * can read them, though with descriptions for only what's on now and next. They fill in channels that
 * have nothing in the downloaded guide.
 */
class AerialListings(private val context: Context) {
    /** Programmes for each of our channel IDs, given the TV's ID for each one. Empty on a TV that doesn't share them. */
    fun load(wanted: Map<String, Long>, now: Instant): Map<String, List<Programme>> {
        if (wanted.isEmpty()) return emptyMap()
        val ids = wanted.values.toSet()
        val list = ids.joinToString(",")
        val from = halfHourOf(now).epochSecond
        val until = now.plus(HOW_FAR).epochSecond
        val week = read("scheduletable", "Schedule_", "Schedule_presetid IN ($list) AND Schedule_endtime > $from AND Schedule_starttime < $until")
        // Both, as the first can still have the programme that has just finished.
        val nowAndNext = listOf("nowtable", "nexttable").flatMap { read(it, "", "presetid IN ($list)") }
            .filter { it.channel in ids && it.endsAt.epochSecond > from }
        val about = nowAndNext.filter { it.about.isNotBlank() }.associate { (it.channel to it.startsAt) to it.about }
        val weekOf = week.groupBy { it.channel }
        val nowAndNextOf = nowAndNext.groupBy { it.channel }
        return wanted.mapNotNull { (channelId, id) ->
            schedule(channelId, withNowAndNext(weekOf[id].orEmpty(), nowAndNextOf[id].orEmpty())) { about[it.channel to it.startsAt].orEmpty() }
                .takeIf { it.isNotEmpty() }?.let { channelId to it.withGapsFilled(channelId, now) }
        }.toMap()
    }

    /** Columns are found by name, as some of these tables send back every column whatever is asked for. */
    private fun read(table: String, prefix: String, where: String): List<AerialEvent> = runCatching {
        val columns = listOf("presetid", "eventname", "starttime", "endtime").map { prefix + it }
        val asked = if (prefix.isEmpty()) columns + "shortinfo" else columns
        context.contentResolver.query(Uri.parse("content://org.droidtv.epgdvb/antenna/$table"), asked.toTypedArray(), where, null, null)?.use { rows ->
            val (channel, title, start, end) = columns.map(rows::getColumnIndexOrThrow)
            val about = rows.getColumnIndex("shortinfo")
            buildList {
                while (rows.moveToNext()) add(
                    AerialEvent(
                        rows.getLong(channel), rows.getString(title).orEmpty(),
                        Instant.ofEpochSecond(rows.getLong(start)), Instant.ofEpochSecond(rows.getLong(end)),
                        if (about < 0) "" else rows.getString(about).orEmpty(),
                    ),
                )
            }
        }
    }.getOrNull().orEmpty()

    private companion object {
        val HOW_FAR: Duration = Duration.ofDays(3)
    }
}

/** In order, without repeats or overlaps, which a broadcast schedule has plenty of after late changes. */
internal fun schedule(channelId: String, events: List<AerialEvent>, about: (AerialEvent) -> String = { "" }): List<Programme> {
    val inOrder = events.filter { it.title.isNotBlank() && it.endsAt > it.startsAt }.sortedBy { it.startsAt }.distinctBy { it.startsAt }
    return inOrder.mapIndexed { index, event ->
        val next = inOrder.getOrNull(index + 1)?.startsAt
        Programme(
            id = "aerial-$channelId-${event.startsAt.epochSecond}",
            title = event.title.removePrefix("New: ").trim(),
            synopsis = about(event).replace(TAGS, "").trim(),
            startsAt = event.startsAt,
            endsAt = if (next != null && next < event.endsAt) next else event.endsAt,
        )
    }
}

/** A stand-in wherever the next day has nothing listed, so there's always something to press OK on. */
internal fun List<Programme>.withGapsFilled(channelId: String, now: Instant): List<Programme> {
    val from = halfHourOf(now)
    val until = from.plus(Duration.ofDays(1))
    var reached = from
    return buildList {
        fun fillTo(next: Instant) {
            if (Duration.between(reached, next) >= Duration.ofMinutes(10)) add(
                listingsUnavailable("aerial-$channelId-${reached.epochSecond}", "", now).copy(synopsis = "", startsAt = reached, endsAt = next),
            )
        }
        this@withGapsFilled.forEach { programme ->
            fillTo(minOf(programme.startsAt, until))
            add(programme)
            reached = maxOf(reached, programme.endsAt)
        }
        fillTo(until)
    }
}

/** Such as "[S,AD]", for subtitles and audio description. */
private val TAGS = Regex("""\s*\[[A-Z,]+]""")

/** Fills in the channels that have no listings of their own. */
fun List<GuideChannel>.withAerialListings(listings: Map<String, List<Programme>>): List<GuideChannel> =
    if (listings.isEmpty()) this else map { channel ->
        val found = listings[channel.id]
        if (found == null || channel.programmes.any { it.isListed }) channel else channel.copy(programmes = found)
    }
