package io.github.lozza.tellygrid.data

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** How Home is laid out, picked when setting up and under Settings, Home screen. Names are saved. */
enum class HomeStyle(val channelsFirst: Boolean, val label: String, val about: String) {
    CHANNELS_SIDE_MENU(true, "Menu on the left", "A big picture, and what's on now"),
    CHANNELS_TOP_MENU(true, "Menu along the top", "The same, with more room for the picture"),
    CHANNELS_AND_APPS(true, "Channels and apps", "Your channels and apps, all on one screen"),
    APPS_SIDE_MENU(false, "Menu on the left", "What's on in the picture, with your apps under it"),
    APPS_TOP_MENU(false, "Menu along the top", "The same, with more room for the picture"),
    APPS_BASICS(false, "Just the basics", "The time, your apps and nothing else"),
    ;

    val menuOnTheSide: Boolean get() = this == CHANNELS_SIDE_MENU || this == APPS_SIDE_MENU
}

/** Something on a channel, for one of Home's rows. */
data class Airing(val channel: GuideChannel, val programme: Programme)

/** Shopping, closedown and the like: on the channel, but nothing anyone would pick from Home. */
internal fun Programme.isFiller(): Boolean =
    !isListed || title.startsWith(".") || title.startsWith("programmes start", ignoreCase = true) || title.contains("shopping", ignoreCase = true) ||
        Duration.between(startsAt, endsAt) > Duration.ofHours(6)

/** Favourite channels first, then the rest in number order. */
fun channelsForHome(channels: List<GuideChannel>, favouriteChannelIds: Set<String>): List<GuideChannel> =
    channels.sortedWith(compareBy({ it.id !in favouriteChannelIds }, { it.number }))

fun onNow(channels: List<GuideChannel>, now: Instant, limit: Int = 30): List<Airing> =
    channels.asSequence().mapNotNull { channel ->
        channel.programmes.firstOrNull { it.isOnAt(now) && !it.isFiller() }?.let { Airing(channel, it) }
    }.take(limit).toList()

/** What this evening is called, given the time: nothing once it's too late for there to be more. */
fun tonightTitle(now: Instant, zone: ZoneId): String? {
    val time = now.atZone(zone).toLocalTime()
    return when {
        time < LocalTime.of(5, 0) -> null
        time < LocalTime.of(18, 0) -> "Tonight"
        else -> "Later tonight"
    }
}

/** The next proper programme this evening on each of the main channels, in the order they start. */
fun laterTonight(channels: List<GuideChannel>, now: Instant, zone: ZoneId, limit: Int = 15): List<Airing> {
    if (tonightTitle(now, zone) == null) return emptyList()
    val today = now.atZone(zone).toLocalDate()
    val from = maxOf(now.plusSeconds(1), today.atTime(19, 0).atZone(zone).toInstant())
    val until = today.plusDays(1).atTime(1, 0).atZone(zone).toInstant()
    val seen = mutableSetOf<String>()
    return channels.asSequence().mapNotNull { channel ->
        channel.programmes.firstOrNull {
            it.startsAt >= from && it.startsAt < until && !it.isFiller() &&
                Duration.between(it.startsAt, it.endsAt) >= Duration.ofMinutes(25)
        }?.let { Airing(channel, it) }
        // The same thing an hour later, or on the HD channel too, isn't another choice.
    }.filter { seen.add(it.programme.title.lowercase()) }.take(limit).toList().sortedBy { it.programme.startsAt }
}

private val YEAR_MADE = Regex("""[(\[](19|20)\d\d[)\]]|, (19|20)\d\d\.""")

/** Listings don't say what is a film, but they give the year for one, and film channels show little else. */
fun Programme.looksLikeAFilm(category: GuideCategory): Boolean {
    val minutes = Duration.between(startsAt, endsAt).toMinutes()
    return when {
        isFiller() || minutes < 70 -> false
        category == GuideCategory.MOVIES -> true
        else -> minutes >= 80 && episodeLabel.isNullOrBlank() && YEAR_MADE.containsMatchIn(synopsis)
    }
}

fun filmsOnNow(channels: List<GuideChannel>, now: Instant, limit: Int = 15): List<Airing> =
    onNow(channels, now, Int.MAX_VALUE).filter { it.programme.looksLikeAFilm(it.channel.category) }
        .distinctBy { it.programme.title.lowercase() }.take(limit)

fun Programme.progressAt(now: Instant): Float {
    val length = Duration.between(startsAt, endsAt).toMillis().coerceAtLeast(1)
    return (Duration.between(startsAt, now).toMillis() / length.toFloat()).coerceIn(0f, 1f)
}
