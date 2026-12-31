package io.github.lozza.tellygrid.data

import android.content.Context
import android.net.Uri
import java.time.Duration
import java.time.Instant

/** One line from the TV's own listings. */
internal data class AerialEvent(val channel: Long, val title: String, val startsAt: Instant, val endsAt: Instant)

/**
 * The listings a TV picks up through its aerial. Philips keeps about a week of them where other apps
 * can read them, though with descriptions for only what's on now and next. They fill in channels that
 * have nothing in the downloaded guide.
 */
class AerialListings(private val context: Context) {
    /** Programmes for each of our channel IDs, given the TV's ID for each one. Empty on a TV that doesn't share them. */
    fun load(wanted: Map<String, Long>, now: Instant): Map<String, List<Programme>> {
        if (wanted.isEmpty()) return emptyMap()
        val ids = wanted.values.joinToString(",")
        val from = halfHourOf(now).epochSecond
        val until = now.plus(HOW_FAR).epochSecond
        val events = read(
            "scheduletable", arrayOf("Schedule_presetid", "Schedule_eventname", "Schedule_starttime", "Schedule_endtime"),
            "Schedule_presetid IN ($ids) AND Schedule_endtime > $from AND Schedule_starttime < $until",
        ) { AerialEvent(getLong(0), getString(1).orEmpty(), Instant.ofEpochSecond(getLong(2)), Instant.ofEpochSecond(getLong(3))) }
        if (events.isEmpty()) return emptyMap()
        val about = listOf("nowtable", "nexttable").flatMap { table ->
            read(table, arrayOf("presetid", "starttime", "shortinfo"), "presetid IN ($ids)") { (getLong(0) to getLong(1)) to getString(2).orEmpty() }
        }.toMap()
        val byChannel = events.groupBy { it.channel }
        return wanted.mapNotNull { (channelId, id) ->
            byChannel[id]?.let { schedule(channelId, it) { event -> about[event.channel to event.startsAt.epochSecond].orEmpty() } }
                ?.takeIf { it.isNotEmpty() }?.let { channelId to it }
        }.toMap()
    }

    private fun <T> read(table: String, columns: Array<String>, where: String, row: android.database.Cursor.() -> T): List<T> = runCatching {
        context.contentResolver.query(Uri.parse("content://org.droidtv.epgdvb/antenna/$table"), columns, where, null, null)?.use { rows ->
            buildList { while (rows.moveToNext()) add(rows.row()) }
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

/** Such as "[S,AD]", for subtitles and audio description. */
private val TAGS = Regex("""\s*\[[A-Z,]+]""")

/** Fills in the channels that have no listings of their own. */
fun List<GuideChannel>.withAerialListings(listings: Map<String, List<Programme>>): List<GuideChannel> =
    if (listings.isEmpty()) this else map { channel ->
        val found = listings[channel.id]
        if (found == null || channel.programmes.any { it.isListed }) channel else channel.copy(programmes = found)
    }
